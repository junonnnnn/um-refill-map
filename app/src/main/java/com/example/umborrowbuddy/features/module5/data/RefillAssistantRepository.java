package com.example.umborrowbuddy.features.module5.data;

import androidx.annotation.NonNull;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Reads the public station fields needed to ground assistant answers in current data.
 *
 * <p>Read-only: Module 5 performs no station or report writes. Reads come from the server so
 * station status is never answered from a stale cache.</p>
 */
public final class RefillAssistantRepository {

    public interface Callback {
        void onLoaded(@NonNull String stationContext,
                      @NonNull List<RefillAssistantStationRecords.StationOption> stations);
        void onFailure();
    }

    private final FirebaseFirestore firestore;

    public RefillAssistantRepository() {
        this(FirebaseFirestore.getInstance());
    }

    RefillAssistantRepository(@NonNull FirebaseFirestore firestore) {
        this.firestore = firestore;
    }

    public void loadCurrentStationContext(@NonNull Callback callback) {
        firestore.collection("refill_stations")
                .get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    List<RefillAssistantStationRecords.Record> records = records(snapshot);
                    callback.onLoaded(RefillAssistantStationRecords.formatContext(records),
                            RefillAssistantStationRecords.stationOptions(records));
                })
                .addOnFailureListener(error -> callback.onFailure());
    }

    @NonNull
    private static List<RefillAssistantStationRecords.Record> records(
            @NonNull QuerySnapshot snapshot) {
        List<RefillAssistantStationRecords.Record> records = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            Map<String, Object> data = document.getData();
            records.add(new RefillAssistantStationRecords.Record(document.getId(),
                    data == null ? Collections.emptyMap() : data));
        }
        return records;
    }
}
