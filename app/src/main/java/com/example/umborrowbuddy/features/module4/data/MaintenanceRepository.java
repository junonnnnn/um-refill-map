package com.example.umborrowbuddy.features.module4.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.umborrowbuddy.features.module4.model.MaintenancePriority;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;
import com.example.umborrowbuddy.features.module4.model.TimelineEntry;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
public class MaintenanceRepository {

    public static final String COLLECTION_REPORTS = "maintenance_reports";
    private static final Map<String, MaintenanceReport> SESSION_SAMPLE_CACHE = new LinkedHashMap<>();

    public interface LoadCallback {
        void onLoaded(@NonNull List<MaintenanceReport> reports, boolean isSampleData);
        void onError(@NonNull String message);
    }

    public interface DetailCallback {
        void onLoaded(@NonNull MaintenanceReport report);
        void onError(@NonNull String message);
    }

    public interface UpdateCallback {
        void onUpdated(@NonNull MaintenanceReport updatedReport, boolean savedToFirestore);
        void onError(@NonNull String message);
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
                    if (reports.isEmpty()) {
                        callback.onLoaded(getOrInitSampleReports(), true);
                    } else {
                        callback.onLoaded(reports, false);
                    }
                })
                .addOnFailureListener(e -> {
                    // Fall back to sample preview when live Firestore rules for maintenance_reports aren't deployed yet.
                    callback.onLoaded(getOrInitSampleReports(), true);
                });
    }

    public void loadReportById(@NonNull String reportId, @NonNull DetailCallback callback) {
        if (reportId.startsWith("sample-")) {
            for (MaintenanceReport sample : getOrInitSampleReports()) {
                if (sample.getId().equals(reportId)) {
                    callback.onLoaded(sample);
                    return;
                }
            }
            callback.onError("Sample report not found.");
            return;
        }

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

    public void addProgressUpdate(
            @NonNull MaintenanceReport current,
            @Nullable String note,
            @Nullable String photoUri,
            @Nullable String updatedBy,
            @NonNull UpdateCallback callback) {
        persistStatusUpdate(current, MaintenanceStatus.IN_PROGRESS, note, photoUri, updatedBy, callback);
    }

    public void markResolved(
            @NonNull MaintenanceReport current,
            @Nullable String note,
            @Nullable String afterRepairPhotoUri,
            @Nullable String updatedBy,
            @NonNull UpdateCallback callback) {
        persistStatusUpdate(current, MaintenanceStatus.RESOLVED, note, afterRepairPhotoUri, updatedBy, callback);
    }

    private void persistStatusUpdate(
            @NonNull MaintenanceReport current,
            @NonNull MaintenanceStatus targetStatus,
            @Nullable String note,
            @Nullable String photoUri,
            @Nullable String updatedBy,
            @NonNull UpdateCallback callback) {
        MaintenanceReport updated;
        try {
            updated = applyStatusUpdate(current, targetStatus, note, photoUri, updatedBy, new Date());
        } catch (IllegalStateException ex) {
            callback.onError(ex.getMessage() != null ? ex.getMessage() : "Cannot update report.");
            return;
        }

        if (current.getId().startsWith("sample-")) {
            SESSION_SAMPLE_CACHE.put(updated.getId(), updated);
            callback.onUpdated(updated, false);
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", updated.getStatus().name());
        updates.put("timeline", serializeTimeline(updated.getTimeline()));

        firestore.collection(COLLECTION_REPORTS)
                .document(current.getId())
                .update(updates)
                .addOnSuccessListener(unused -> callback.onUpdated(updated, true))
                .addOnFailureListener(e -> {
                    // Fallback gracefully if Firestore rules aren't opened for staff writes yet.
                    callback.onUpdated(updated, false);
                });
    }
    @NonNull
    public static MaintenanceReport applyStatusUpdate(
            @NonNull MaintenanceReport current,
            @NonNull MaintenanceStatus targetStatus,
            @Nullable String note,
            @Nullable String photoUri,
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
                updatedTimeline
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
            map.put("updatedBy", entry.getUpdatedBy());
            map.put("timestamp", entry.getTimestamp());
            serialized.add(map);
        }
        return serialized;
    }

    @NonNull
    private static synchronized List<MaintenanceReport> getOrInitSampleReports() {
        if (SESSION_SAMPLE_CACHE.isEmpty()) {
            for (MaintenanceReport report : createSampleReports()) {
                SESSION_SAMPLE_CACHE.put(report.getId(), report);
            }
        }
        return new ArrayList<>(SESSION_SAMPLE_CACHE.values());
    }

    @NonNull
    public static List<MaintenanceReport> createSampleReports() {
        long now = System.currentTimeMillis();
        long hour = 3_600_000L;

        return Arrays.asList(
                new MaintenanceReport(
                        "sample-1",
                        "fsktm-block-a-l1",
                        "FSKTM Block A (Level 1)",
                        "Leaking",
                        "Water pooling on the floor near the main staircase dispenser.",
                        MaintenancePriority.URGENT,
                        MaintenanceStatus.OPEN,
                        "sample-reporter-1",
                        new Date(now - 6 * hour),
                        Arrays.asList(new TimelineEntry(
                                MaintenanceStatus.OPEN,
                                "Reported by student via QR scan",
                                null,
                                null,
                                new Date(now - 6 * hour)))
                ),
                new MaintenanceReport(
                        "sample-2",
                        "central-library-l2",
                        "UM Central Library (Level 2)",
                        "Not Working",
                        "No water dispensing from cold tap; power indicator is off.",
                        MaintenancePriority.HIGH,
                        MaintenanceStatus.IN_PROGRESS,
                        "sample-reporter-2",
                        new Date(now - 18 * hour),
                        Arrays.asList(
                                new TimelineEntry(
                                        MaintenanceStatus.OPEN,
                                        "Report received",
                                        null,
                                        null,
                                        new Date(now - 18 * hour)),
                                new TimelineEntry(
                                        MaintenanceStatus.IN_PROGRESS,
                                        "Technician assigned; inspecting power supply",
                                        null,
                                        "Staff",
                                        new Date(now - 4 * hour)))
                ),
                new MaintenanceReport(
                        "sample-3",
                        "kk12-block-b",
                        "KK12 Block B Foyer",
                        "Dirty",
                        "Visible algae/residue around nozzle; needs sanitization.",
                        MaintenancePriority.MEDIUM,
                        MaintenanceStatus.OPEN,
                        "sample-reporter-3",
                        new Date(now - 28 * hour),
                        Arrays.asList(new TimelineEntry(
                                MaintenanceStatus.OPEN,
                                "Report received",
                                null,
                                null,
                                new Date(now - 28 * hour)))
                ),
                new MaintenanceReport(
                        "sample-4",
                        "engine-canteen",
                        "Faculty of Engineering Canteen",
                        "No Hot Water",
                        "Hot water tap only dispenses lukewarm water.",
                        MaintenancePriority.LOW,
                        MaintenanceStatus.RESOLVED,
                        "sample-reporter-4",
                        new Date(now - 48 * hour),
                        Arrays.asList(
                                new TimelineEntry(
                                        MaintenanceStatus.OPEN,
                                        "Report received",
                                        null,
                                        null,
                                        new Date(now - 48 * hour)),
                                new TimelineEntry(
                                        MaintenanceStatus.RESOLVED,
                                        "Heating element reset and tested OK",
                                        null,
                                        "Staff",
                                        new Date(now - 12 * hour)))
                )
        );
    }
}
