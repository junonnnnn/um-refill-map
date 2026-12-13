package com.example.umborrowbuddy.features.module6.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.umborrowbuddy.features.module6.model.CheckInStatus;
import com.example.umborrowbuddy.features.module6.model.CommunityReport;
import com.example.umborrowbuddy.features.module6.model.ReportConfirmation;
import com.example.umborrowbuddy.features.module6.model.StationCheckIn;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.AggregateQuerySnapshot;
import com.google.firebase.firestore.AggregateSource;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Module 6 reads and writes. Writes go only to Module 6's own collections
 * ({@code station_checkins}, {@code report_confirmations}); stations and reports are read-only
 * here. Reads come from the server so counts and states are never answered from a stale cache.
 */
public final class CommunityRepository {

    static final String STATIONS = "refill_stations";
    static final String REPORTS = "maintenance_reports";

    public interface Callback<T> {
        void onSuccess(@NonNull T result);
        /** @param denied true when Firestore rules refused the request */
        void onFailure(boolean denied);
    }

    /** Name and place of a station, for the screen header. */
    public static final class StationInfo {
        @NonNull public final String name;
        @NonNull public final String building;
        @NonNull public final String floor;

        StationInfo(@NonNull String name, @NonNull String building, @NonNull String floor) {
            this.name = name;
            this.building = building;
            this.floor = floor;
        }
    }

    /** An open report with its confirmation count and whether this user confirmed it. */
    public static final class ReportWithConfirmations {
        @NonNull public final CommunityReport report;
        public final long count;
        public final boolean confirmedByMe;

        ReportWithConfirmations(@NonNull CommunityReport report, long count, boolean confirmedByMe) {
            this.report = report;
            this.count = count;
            this.confirmedByMe = confirmedByMe;
        }
    }

    /** The user's own totals; counted on the server, never listed. */
    public static final class Contributions {
        public final long reports;
        public final long confirmations;
        public final long checkIns;

        Contributions(long reports, long confirmations, long checkIns) {
            this.reports = reports;
            this.confirmations = confirmations;
            this.checkIns = checkIns;
        }
    }

    private final FirebaseFirestore firestore;

    public CommunityRepository() {
        this(FirebaseFirestore.getInstance());
    }

    CommunityRepository(@NonNull FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    // ------------------------------------------------------------------ station

    /** Succeeds with null when the station does not exist. */
    public void loadStation(@NonNull String stationId, @NonNull Callback<StationInfoResult> callback) {
        firestore.collection(STATIONS).document(stationId).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onSuccess(new StationInfoResult(null));
                        return;
                    }
                    String name = text(snapshot, "name");
                    callback.onSuccess(new StationInfoResult(new StationInfo(
                            name.isEmpty() ? stationId : name,
                            text(snapshot, "building"), text(snapshot, "floor"))));
                })
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    /** Wraps a station that may be missing, since callbacks take non-null results. */
    public static final class StationInfoResult {
        @Nullable public final StationInfo station;

        StationInfoResult(@Nullable StationInfo station) {
            this.station = station;
        }
    }

    // ------------------------------------------------------------------ check-ins

    /** Every stored check-in for the station (one per user); the caller summarises them. */
    public void loadCheckIns(@NonNull String stationId,
                             @NonNull Callback<List<StationCheckIn>> callback) {
        firestore.collection(StationCheckIn.COLLECTION)
                .whereEqualTo("stationId", stationId)
                .get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    List<StationCheckIn> checkIns = new ArrayList<>();
                    for (QueryDocumentSnapshot document : snapshot) {
                        StationCheckIn checkIn = StationCheckIn.fromMap(document.getData());
                        if (checkIn != null) checkIns.add(checkIn);
                    }
                    callback.onSuccess(checkIns);
                })
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    public void saveCheckIn(@NonNull String stationId, @NonNull String uid,
                            @NonNull CheckInStatus status, @NonNull Callback<Boolean> callback) {
        firestore.collection(StationCheckIn.COLLECTION)
                .document(StationCheckIn.documentId(stationId, uid))
                .set(StationCheckIn.toFirestoreMap(stationId, uid, status, FieldValue.serverTimestamp()))
                .addOnSuccessListener(unused -> callback.onSuccess(true))
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    public void removeCheckIn(@NonNull String stationId, @NonNull String uid,
                              @NonNull Callback<Boolean> callback) {
        firestore.collection(StationCheckIn.COLLECTION)
                .document(StationCheckIn.documentId(stationId, uid))
                .delete()
                .addOnSuccessListener(unused -> callback.onSuccess(true))
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    // ------------------------------------------------------------------ confirmations

    /**
     * Open reports for the station, newest first, each with its confirmation count and whether
     * {@code uid} confirmed it. Uses the same single-field station query as Module 2.
     */
    public void loadOpenReports(@NonNull String stationId, @NonNull String uid,
                                @NonNull Callback<List<ReportWithConfirmations>> callback) {
        firestore.collection(REPORTS).whereEqualTo("stationId", stationId).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    List<CommunityReport> open = new ArrayList<>();
                    for (QueryDocumentSnapshot document : snapshot) {
                        CommunityReport report = CommunityReport.fromMap(document.getId(), document.getData());
                        if (report != null && report.isOpen()) open.add(report);
                    }
                    open.sort(Comparator.comparing((CommunityReport r) -> r.createdAt,
                            Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(r -> r.id));
                    attachConfirmations(open, uid, callback);
                })
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    private void attachConfirmations(@NonNull List<CommunityReport> reports, @NonNull String uid,
                                     @NonNull Callback<List<ReportWithConfirmations>> callback) {
        List<Task<?>> tasks = new ArrayList<>();
        List<Task<AggregateQuerySnapshot>> counts = new ArrayList<>();
        List<Task<DocumentSnapshot>> mine = new ArrayList<>();
        for (CommunityReport report : reports) {
            Task<AggregateQuerySnapshot> count = countConfirmationsTask(report.id);
            Task<DocumentSnapshot> own = firestore.collection(ReportConfirmation.COLLECTION)
                    .document(ReportConfirmation.documentId(report.id, uid)).get(Source.SERVER);
            counts.add(count);
            mine.add(own);
            tasks.add(count);
            tasks.add(own);
        }
        Tasks.whenAll(tasks)
                .addOnSuccessListener(unused -> {
                    List<ReportWithConfirmations> result = new ArrayList<>();
                    for (int i = 0; i < reports.size(); i++) {
                        result.add(new ReportWithConfirmations(reports.get(i),
                                counts.get(i).getResult().getCount(),
                                mine.get(i).getResult().exists()));
                    }
                    callback.onSuccess(result);
                })
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    /** Count only; used by Module 4's report details for staff. */
    public void countConfirmations(@NonNull String reportId, @NonNull Callback<Long> callback) {
        countConfirmationsTask(reportId)
                .addOnSuccessListener(snapshot -> callback.onSuccess(snapshot.getCount()))
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    @NonNull
    private Task<AggregateQuerySnapshot> countConfirmationsTask(@NonNull String reportId) {
        return firestore.collection(ReportConfirmation.COLLECTION)
                .whereEqualTo("reportId", reportId)
                .count()
                .get(AggregateSource.SERVER);
    }

    public void confirm(@NonNull CommunityReport report, @NonNull String uid,
                        @NonNull Callback<Boolean> callback) {
        firestore.collection(ReportConfirmation.COLLECTION)
                .document(ReportConfirmation.documentId(report.id, uid))
                .set(ReportConfirmation.toFirestoreMap(report.id, report.stationId, uid,
                        FieldValue.serverTimestamp()))
                .addOnSuccessListener(unused -> callback.onSuccess(true))
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    public void retract(@NonNull CommunityReport report, @NonNull String uid,
                        @NonNull Callback<Boolean> callback) {
        firestore.collection(ReportConfirmation.COLLECTION)
                .document(ReportConfirmation.documentId(report.id, uid))
                .delete()
                .addOnSuccessListener(unused -> callback.onSuccess(true))
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    // ------------------------------------------------------------------ contributions

    public void loadContributions(@NonNull String uid, @NonNull Callback<Contributions> callback) {
        Task<AggregateQuerySnapshot> reports = firestore.collection(REPORTS)
                .whereEqualTo("reporterUid", uid).count().get(AggregateSource.SERVER);
        Task<AggregateQuerySnapshot> confirmations = firestore.collection(ReportConfirmation.COLLECTION)
                .whereEqualTo("uid", uid).count().get(AggregateSource.SERVER);
        Task<AggregateQuerySnapshot> checkIns = firestore.collection(StationCheckIn.COLLECTION)
                .whereEqualTo("uid", uid).count().get(AggregateSource.SERVER);
        Tasks.whenAll(reports, confirmations, checkIns)
                .addOnSuccessListener(unused -> callback.onSuccess(new Contributions(
                        reports.getResult().getCount(),
                        confirmations.getResult().getCount(),
                        checkIns.getResult().getCount())))
                .addOnFailureListener(e -> callback.onFailure(isDenied(e)));
    }

    // ------------------------------------------------------------------ helpers

    @NonNull
    private static String text(@NonNull DocumentSnapshot snapshot, @NonNull String field) {
        Object value = snapshot.get(field);
        return value instanceof String ? ((String) value).trim() : "";
    }

    /** Tasks.whenAll wraps the first failure, so look through causes too. */
    private static boolean isDenied(@Nullable Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) t).getCode()
                    == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return true;
            }
        }
        return false;
    }
}
