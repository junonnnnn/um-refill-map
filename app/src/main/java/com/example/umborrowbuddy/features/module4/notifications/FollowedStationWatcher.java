package com.example.umborrowbuddy.features.module4.notifications;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.example.umborrowbuddy.features.module1.auth.AuthGuard;
import com.example.umborrowbuddy.features.module4.data.MaintenanceRepository;
import com.example.umborrowbuddy.features.module4.data.StationFollowStore;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.TimelineEntry;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FollowedStationWatcher {

    private static final int MAX_IN_VALUES = 30;

    @Nullable
    private static FollowedStationWatcher instance;

    private final Context appContext;
    private final FirebaseFirestore firestore;
    private final List<ListenerRegistration> registrations = new ArrayList<>();
    private final Map<String, Integer> seenTimelineSizes = new HashMap<>();

    private FollowedStationWatcher(@NonNull Context context) {
        appContext = context.getApplicationContext();
        firestore = FirebaseFirestore.getInstance();
        FirebaseAuth.getInstance().addAuthStateListener(auth -> refresh());
    }

    public static void start(@NonNull Context context) {
        if (instance == null) {
            instance = new FollowedStationWatcher(context);
        }
    }

    public static void onFollowsChanged(@NonNull Context context) {
        start(context);
        instance.refresh();
    }

    private void refresh() {
        for (ListenerRegistration registration : registrations) {
            registration.remove();
        }
        registrations.clear();
        seenTimelineSizes.clear();

        if (AuthGuard.checkAuthState() != AuthGuard.AuthState.AUTHENTICATED_AND_VERIFIED) {
            return;
        }
        List<String> stations = new ArrayList<>(StationFollowStore.followedStations(appContext));
        for (int start = 0; start < stations.size(); start += MAX_IN_VALUES) {
            List<String> chunk = stations.subList(start, Math.min(start + MAX_IN_VALUES, stations.size()));
            registrations.add(firestore.collection(MaintenanceRepository.COLLECTION_REPORTS)
                    .whereIn("stationId", new ArrayList<>(chunk))
                    .addSnapshotListener((snapshot, error) -> {
                        if (error != null || snapshot == null) {
                            return;
                        }
                        for (DocumentChange change : snapshot.getDocumentChanges()) {
                            onReportChanged(change);
                        }
                    }));
        }
    }

    private void onReportChanged(@NonNull DocumentChange change) {
        QueryDocumentSnapshot document = change.getDocument();
        if (change.getType() == DocumentChange.Type.REMOVED) {
            seenTimelineSizes.remove(document.getId());
            return;
        }
        MaintenanceReport report = MaintenanceReport.fromMap(document.getId(), document.getData());
        Integer previousSize = seenTimelineSizes.get(report.getId());
        seenTimelineSizes.put(report.getId(), storedTimelineSize(document.getData()));

        boolean ownWrite = document.getMetadata().hasPendingWrites();
        TimelineEntry entry = ownWrite ? null
                : newEntryToAnnounce(previousSize, storedTimelineSize(document.getData()), report);
        if (entry != null) {
            NotificationHelper.showStatusUpdateNotification(appContext, report, entry.getNote());
        }
    }

    private static int storedTimelineSize(@NonNull Map<String, Object> data) {
        Object timeline = data.get("timeline");
        return timeline instanceof List<?> ? ((List<?>) timeline).size() : 0;
    }

    @VisibleForTesting
    @Nullable
    static TimelineEntry newEntryToAnnounce(@Nullable Integer previousStoredSize, int storedSize,
                                            @NonNull MaintenanceReport report) {
        if (previousStoredSize == null || storedSize <= previousStoredSize
                || report.getTimeline().isEmpty()) {
            return null;
        }
        return report.getTimeline().get(report.getTimeline().size() - 1);
    }
}
