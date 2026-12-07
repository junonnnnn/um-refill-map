package com.example.umborrowbuddy.features.module3.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.umborrowbuddy.features.module3.model.IssueReportDraft;
import com.example.umborrowbuddy.features.module3.model.ReportPhoto;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.WriteBatch;

/**
 * Module 3 Firestore access: confirms a station exists and writes new reports.
 * Reads {@code refill_stations/{stationId}}; creates {@code maintenance_reports/{reportId}}
 * with a Firestore-generated ID, and optionally {@code maintenance_report_photos/{reportId}}.
 * It never updates or deletes existing reports or photos.
 */
public class IssueReportRepository {
    public static final String COLLECTION_STATIONS = "refill_stations";
    public static final String COLLECTION_REPORTS = "maintenance_reports";

    public interface StationCallback {
        void onFound(@NonNull String stationId, @NonNull String stationName);
        void onNotFound();
        void onFailure();
    }

    public interface SubmitCallback {
        void onSubmitted(@NonNull String reportId);
        /** @param permissionDenied true when Firestore rules rejected the write */
        void onFailure(boolean permissionDenied);
    }

    private final FirebaseFirestore firestore;

    public IssueReportRepository() {
        this(FirebaseFirestore.getInstance());
    }

    public IssueReportRepository(@NonNull FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    public void lookUpStation(@NonNull String stationId, @NonNull StationCallback callback) {
        firestore.collection(COLLECTION_STATIONS)
                .document(stationId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onNotFound();
                        return;
                    }
                    callback.onFound(snapshot.getId(),
                            IssueReportDraft.stationNameOrId(snapshot.get("name"), snapshot.getId()));
                })
                .addOnFailureListener(error -> callback.onFailure());
    }

    /**
     * Writes the report, plus its photo document when {@code photoJpeg} is not null.
     * Both go in one batch, so a report never claims a photo that failed to save.
     */
    public void submit(@NonNull IssueReportDraft draft, @Nullable byte[] photoJpeg,
                       @NonNull SubmitCallback callback) {
        DocumentReference report = firestore.collection(COLLECTION_REPORTS).document();
        boolean hasPhoto = photoJpeg != null;
        WriteBatch batch = firestore.batch();
        batch.set(report, draft.toFirestoreMap(FieldValue.serverTimestamp(), hasPhoto));
        if (hasPhoto) {
            batch.set(firestore.collection(ReportPhoto.COLLECTION).document(report.getId()),
                    ReportPhoto.toFirestoreMap(Blob.fromBytes(photoJpeg), draft.getReporterUid(),
                            FieldValue.serverTimestamp()));
        }
        batch.commit()
                .addOnSuccessListener(unused -> callback.onSubmitted(report.getId()))
                .addOnFailureListener(error -> callback.onFailure(
                        error instanceof FirebaseFirestoreException
                                && ((FirebaseFirestoreException) error).getCode()
                                == FirebaseFirestoreException.Code.PERMISSION_DENIED));
    }
}
