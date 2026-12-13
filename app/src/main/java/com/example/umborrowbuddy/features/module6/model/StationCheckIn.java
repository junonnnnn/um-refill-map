package com.example.umborrowbuddy.features.module6.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.Timestamp;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * One user's latest check-in at one station: {@code station_checkins/{stationId}_{uid}}.
 * The document ID makes it one per user per station; checking in again replaces it.
 * PROPOSED schema (Module 6), pending owner approval.
 */
public final class StationCheckIn {
    public static final String COLLECTION = "station_checkins";

    @NonNull public final String stationId;
    @NonNull public final String uid;
    @NonNull public final CheckInStatus status;
    /** Server time of the latest check-in; null only while a write is still pending. */
    @Nullable public final Date updatedAt;

    public StationCheckIn(@NonNull String stationId, @NonNull String uid,
                          @NonNull CheckInStatus status, @Nullable Date updatedAt) {
        this.stationId = stationId;
        this.uid = uid;
        this.status = status;
        this.updatedAt = updatedAt;
    }

    @NonNull
    public static String documentId(@NonNull String stationId, @NonNull String uid) {
        return requireId(stationId, "stationId") + "_" + requireId(uid, "uid");
    }

    /** Exactly the fields firestore.rules accepts; {@code timestamp} is a server timestamp. */
    @NonNull
    public static Map<String, Object> toFirestoreMap(@NonNull String stationId, @NonNull String uid,
                                                     @NonNull CheckInStatus status,
                                                     @NonNull Object timestamp) {
        Map<String, Object> data = new HashMap<>();
        data.put("stationId", requireId(stationId, "stationId"));
        data.put("uid", requireId(uid, "uid"));
        data.put("status", status.stored());
        data.put("updatedAt", timestamp);
        return data;
    }

    /** Reads a stored check-in; null when the record is malformed, so it is left out. */
    @Nullable
    public static StationCheckIn fromMap(@Nullable Map<String, Object> data) {
        if (data == null) return null;
        Object stationId = data.get("stationId");
        Object uid = data.get("uid");
        CheckInStatus status = CheckInStatus.fromStored(data.get("status"));
        if (!(stationId instanceof String) || ((String) stationId).trim().isEmpty()
                || !(uid instanceof String) || ((String) uid).trim().isEmpty()
                || status == null) {
            return null;
        }
        Object time = data.get("updatedAt");
        Date updatedAt = time instanceof Timestamp ? ((Timestamp) time).toDate()
                : time instanceof Date ? (Date) time : null;
        return new StationCheckIn((String) stationId, (String) uid, status, updatedAt);
    }

    @NonNull
    static String requireId(@Nullable String value, @NonNull String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " is required.");
        }
        return value.trim();
    }
}
