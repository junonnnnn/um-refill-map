package com.example.umborrowbuddy.features.module6.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.Timestamp;

import java.util.Date;
import java.util.Map;

/**
 * The read-only view of a {@code maintenance_reports} document that Module 6 shows next to
 * "I'm seeing this too". Module 3 writes reports and Module 4 changes their status.
 */
public final class CommunityReport {

    @NonNull public final String id;
    @NonNull public final String stationId;
    @NonNull public final String category;
    @NonNull public final String description;
    @NonNull public final String status;
    @NonNull public final String reporterUid;
    @Nullable public final Date createdAt;

    public CommunityReport(@NonNull String id, @NonNull String stationId, @NonNull String category,
                           @NonNull String description, @NonNull String status,
                           @NonNull String reporterUid, @Nullable Date createdAt) {
        this.id = id;
        this.stationId = stationId;
        this.category = category;
        this.description = description;
        this.status = status;
        this.reporterUid = reporterUid;
        this.createdAt = createdAt;
    }

    public boolean isOpen() {
        return "OPEN".equals(status) || "IN_PROGRESS".equals(status);
    }

    /** Null when the record lacks a station, description or status, so it is left out. */
    @Nullable
    public static CommunityReport fromMap(@NonNull String id, @Nullable Map<String, Object> data) {
        if (data == null) return null;
        String stationId = text(data.get("stationId"));
        String description = text(data.get("description"));
        String status = text(data.get("status"));
        if (stationId.isEmpty() || description.isEmpty() || status.isEmpty()) return null;
        Object created = data.get("createdAt");
        Date createdAt = created instanceof Timestamp ? ((Timestamp) created).toDate()
                : created instanceof Date ? (Date) created : null;
        return new CommunityReport(id, stationId, text(data.get("category")), description, status,
                text(data.get("reporterUid")), createdAt);
    }

    @NonNull
    private static String text(@Nullable Object value) {
        return value instanceof String ? ((String) value).trim() : "";
    }
}
