package com.example.umborrowbuddy.features.module4.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.umborrowbuddy.features.module3.model.ReportPhoto;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;
import com.example.umborrowbuddy.features.module4.model.TimelineEntry;
import com.example.umborrowbuddy.features.module4.model.UpdatePhoto;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads and updates maintenance reports in Firestore {@code maintenance_reports}.
 */
public class MaintenanceRepository {

    public static final String COLLECTION_REPORTS = "maintenance_reports";

    public interface LoadCallback {
        void onLoaded(@NonNull List<MaintenanceReport> reports);
        void onError(@NonNull String message);
    }

    public interface DetailCallback {
        void onLoaded(@NonNull MaintenanceReport report);
        void onError(@NonNull String message);
    }

    public interface UpdateCallback {
        void onUpdated(@NonNull MaintenanceReport updatedReport);
        void onError(@NonNull String message);
    }

    public interface PhotoCallback {
        /** @param jpeg the stored compressed JPEG (reporter's or staff photo) */
        void onLoaded(@NonNull byte[] jpeg);
        /** The photo document is missing, empty, or could not be read. */
        void onUnavailable();
    }

    private final FirebaseFirestore firestore;

    public MaintenanceRepository() {
        this(FirebaseFirestore.getInstance());
    }

    public MaintenanceRepository(@NonNull FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    public void loadReports(@NonNull LoadCallback callback) {
        firestore.collection(COLLECTION_REPORTS)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<MaintenanceReport> reports = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        reports.add(MaintenanceReport.fromMap(doc.getId(), doc.getData()));
                    }
                    callback.onLoaded(reports);
                })
                .addOnFailureListener(e -> callback.onError(
                        e.getMessage() != null ? e.getMessage() : "Unable to load maintenance reports."));
    }

    public void loadReportById(@NonNull String reportId, @NonNull DetailCallback callback) {
        firestore.collection(COLLECTION_REPORTS)
                .document(reportId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists() || snapshot.getData() == null) {
                        callback.onError("Report not found.");
                        return;
                    }
                    callback.onLoaded(MaintenanceReport.fromMap(snapshot.getId(), snapshot.getData()));
                })
                .addOnFailureListener(e -> callback.onError(
                        e.getMessage() != null ? e.getMessage() : "Unable to load report details."));
    }

    /**
     * Loads the reporter's photo from {@code maintenance_report_photos/{reportId}}, written by
     * Module 3 ({@link ReportPhoto}). Only call it for reports where
     * {@link MaintenanceReport#hasPhoto()} is true; list screens never load photos.
     */
    public void loadReportPhoto(@NonNull String reportId, @NonNull PhotoCallback callback) {
        firestore.collection(ReportPhoto.COLLECTION)
                .document(reportId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    Blob image = snapshot.exists() ? snapshot.getBlob("image") : null;
                    byte[] jpeg = image == null ? null : image.toBytes();
                    if (jpeg == null || jpeg.length == 0) {
                        callback.onUnavailable();
                    } else {
                        callback.onLoaded(jpeg);
                    }
                })
                .addOnFailureListener(e -> callback.onUnavailable());
    }

    public void loadUpdatePhoto(@NonNull String photoId, @NonNull PhotoCallback callback) {
        firestore.collection(UpdatePhoto.COLLECTION)
                .document(photoId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    Blob image = snapshot.exists() ? snapshot.getBlob("image") : null;
                    byte[] jpeg = image == null ? null : image.toBytes();
                    if (jpeg == null || jpeg.length == 0) {
                        callback.onUnavailable();
                    } else {
                        callback.onLoaded(jpeg);
                    }
                })
                .addOnFailureListener(e -> callback.onUnavailable());
    }
    public void addProgressUpdate(
            @NonNull MaintenanceReport current,
            @Nullable String note,
            @Nullable byte[] photoJpeg,
            @Nullable String updatedBy,
            @NonNull String uploaderUid,
            @NonNull UpdateCallback callback) {
        persistStatusUpdate(current, MaintenanceStatus.IN_PROGRESS, note, photoJpeg, updatedBy,
                uploaderUid, callback);
    }
    public void markResolved(
            @NonNull MaintenanceReport current,
            @Nullable String note,
            @Nullable byte[] afterRepairPhotoJpeg,
            @Nullable String updatedBy,
            @NonNull String uploaderUid,
            @NonNull UpdateCallback callback) {
        persistStatusUpdate(current, MaintenanceStatus.RESOLVED, note, afterRepairPhotoJpeg, updatedBy,
                uploaderUid, callback);
    }

    private void persistStatusUpdate(
            @NonNull MaintenanceReport current,
            @NonNull MaintenanceStatus targetStatus,
            @Nullable String note,
            @Nullable byte[] photoJpeg,
            @Nullable String updatedBy,
            @NonNull String uploaderUid,
            @NonNull UpdateCallback callback) {
        boolean hasPhoto = photoJpeg != null && photoJpeg.length > 0;
        DocumentReference photoRef = hasPhoto
                ? firestore.collection(UpdatePhoto.COLLECTION).document()
                : null;

        MaintenanceReport updated;
        try {
            updated = applyStatusUpdate(current, targetStatus, note, null,
                    photoRef == null ? null : photoRef.getId(), updatedBy, new Date());
        } catch (IllegalStateException ex) {
            callback.onError(ex.getMessage() != null ? ex.getMessage() : "Cannot update report.");
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", updated.getStatus().name());
        updates.put("timeline", serializeTimeline(updated.getTimeline()));

        WriteBatch batch = firestore.batch();
        batch.update(firestore.collection(COLLECTION_REPORTS).document(current.getId()), updates);
        if (photoRef != null) {
            batch.set(photoRef, UpdatePhoto.toFirestoreMap(Blob.fromBytes(photoJpeg),
                    current.getId(), uploaderUid, FieldValue.serverTimestamp()));
        }
        batch.commit()
                .addOnSuccessListener(unused -> callback.onUpdated(updated))
                .addOnFailureListener(e -> callback.onError(
                        e.getMessage() != null ? e.getMessage() : "Unable to update report status."));
    }

    @NonNull
    public static MaintenanceReport applyStatusUpdate(
            @NonNull MaintenanceReport current,
            @NonNull MaintenanceStatus targetStatus,
            @Nullable String note,
            @Nullable String photoUri,
            @Nullable String updatedBy,
            @NonNull Date timestamp) {
        return applyStatusUpdate(current, targetStatus, note, photoUri, null, updatedBy, timestamp);
    }

    /**
     * Pure transition helper that supports multiple {@code IN_PROGRESS} updates
     * or transitioning to {@code RESOLVED}, appending a new {@link TimelineEntry}.
     */
    @NonNull
    public static MaintenanceReport applyStatusUpdate(
            @NonNull MaintenanceReport current,
            @NonNull MaintenanceStatus targetStatus,
            @Nullable String note,
            @Nullable String photoUri,
            @Nullable String photoId,
            @Nullable String updatedBy,
            @NonNull Date timestamp) {
        if (!current.getStatus().isQueueOpen()) {
            throw new IllegalStateException("Report is already resolved.");
        }
        if (targetStatus != MaintenanceStatus.IN_PROGRESS && targetStatus != MaintenanceStatus.RESOLVED) {
            throw new IllegalStateException("Staff updates must target In progress or Resolved.");
        }

        String cleanNote = note == null ? "" : note.trim();
        if (cleanNote.isEmpty()) {
            cleanNote = "No remarks provided.";
        }

        List<TimelineEntry> updatedTimeline = new ArrayList<>(current.getTimeline());
        updatedTimeline.add(new TimelineEntry(
                targetStatus,
                cleanNote,
                photoUri,
                photoId,
                updatedBy == null || updatedBy.trim().isEmpty() ? "Staff" : updatedBy.trim(),
                timestamp
        ));

        return new MaintenanceReport(
                current.getId(),
                current.getStationId(),
                current.getStationName(),
                current.getCategory(),
                current.getDescription(),
                current.getPriority(),
                targetStatus,
                current.getReporterUid(),
                current.getCreatedAt(),
                updatedTimeline,
                current.hasPhoto()
        );
    }

    @NonNull
    private static List<Map<String, Object>> serializeTimeline(@NonNull List<TimelineEntry> entries) {
        List<Map<String, Object>> serialized = new ArrayList<>();
        for (TimelineEntry entry : entries) {
            Map<String, Object> map = new HashMap<>();
            map.put("status", entry.getStatus().name());
            map.put("note", entry.getNote());
            map.put("photoUrl", entry.getPhotoUrl());
            // Only entries with a stored photo carry photoId, so earlier entries are rewritten
            // exactly as they were stored (firestore.rules compares them).
            if (entry.hasStoredPhoto()) {
                map.put("photoId", entry.getPhotoId());
            }
            map.put("updatedBy", entry.getUpdatedBy());
            map.put("timestamp", entry.getTimestamp());
            serialized.add(map);
        }
        return serialized;
    }
}
