package com.example.umborrowbuddy.features.module4.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

public final class MaintenanceReport {
    private final String id;
    private final String stationId;
    private final String stationName;
    private final String category;
    private final String description;
    private final MaintenancePriority priority;
    private final MaintenanceStatus status;
    private final String reporterUid;
    private final Date createdAt;
    private final List<TimelineEntry> timeline;
    private final boolean hasPhoto;

    public MaintenanceReport(
            @NonNull String id,
            @NonNull String stationId,
            @NonNull String stationName,
            @NonNull String category,
            @NonNull String description,
            @NonNull MaintenancePriority priority,
            @NonNull MaintenanceStatus status,
            @Nullable String reporterUid,
            @Nullable Date createdAt,
            @Nullable List<TimelineEntry> timeline) {
        this(id, stationId, stationName, category, description, priority, status,
                reporterUid, createdAt, timeline, false);
    }

    /**
     * @param hasPhoto true when Module 3 stored the reporter's photo at
     *                 {@code maintenance_report_photos/{id}} (report field {@code hasPhoto})
     */
    public MaintenanceReport(
            @NonNull String id,
            @NonNull String stationId,
            @NonNull String stationName,
            @NonNull String category,
            @NonNull String description,
            @NonNull MaintenancePriority priority,
            @NonNull MaintenanceStatus status,
            @Nullable String reporterUid,
            @Nullable Date createdAt,
            @Nullable List<TimelineEntry> timeline,
            boolean hasPhoto) {
        this.hasPhoto = hasPhoto;
        this.id = id;
        this.stationId = stationId;
        this.stationName = stationName;
        this.category = category;
        this.description = description;
        this.priority = priority;
        this.status = status;
        this.reporterUid = reporterUid == null ? "" : reporterUid;
        this.createdAt = createdAt;
        this.timeline = timeline == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(timeline));
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getStationId() {
        return stationId;
    }

    @NonNull
    public String getStationName() {
        return stationName;
    }

    @NonNull
    public String getCategory() {
        return category;
    }

    @NonNull
    public String getDescription() {
        return description;
    }

    @NonNull
    public MaintenancePriority getPriority() {
        return priority;
    }

    @NonNull
    public MaintenanceStatus getStatus() {
        return status;
    }

    @NonNull
    public String getReporterUid() {
        return reporterUid;
    }

    @Nullable
    public Date getCreatedAt() {
        return createdAt;
    }

    @NonNull
    public List<TimelineEntry> getTimeline() {
        return timeline;
    }

    /** Whether the reporter attached a photo; load it with MaintenanceRepository.loadReportPhoto. */
    public boolean hasPhoto() {
        return hasPhoto;
    }

    @NonNull
    public static MaintenanceReport fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        String stationId = stringOrDefault(data.get("stationId"), "unknown-station");
        String stationName = stringOrDefault(data.get("stationName"), stationId);
        String category = stringOrDefault(data.get("category"), "General Fault");
        String description = stringOrDefault(data.get("description"), "No description provided.");
        MaintenancePriority priority = MaintenancePriority.fromString(asString(data.get("priority")));
        MaintenanceStatus status = MaintenanceStatus.fromString(asString(data.get("status")));
        String reporterUid = stringOrDefault(data.get("reporterUid"), "");
        Date createdAt = parseDate(data.get("createdAt"));

        List<TimelineEntry> entries = parseTimeline(data.get("timeline"), status, createdAt);
        return new MaintenanceReport(
                id,
                stationId,
                stationName,
                category,
                description,
                priority,
                status,
                reporterUid,
                createdAt,
                entries,
                Boolean.TRUE.equals(data.get("hasPhoto"))
        );
    }

    @SuppressWarnings("unchecked")
    private static List<TimelineEntry> parseTimeline(
            @Nullable Object rawTimeline,
            @NonNull MaintenanceStatus currentStatus,
            @Nullable Date createdAt) {
        List<TimelineEntry> entries = new ArrayList<>();
        if (rawTimeline instanceof List<?>) {
            for (Object item : (List<?>) rawTimeline) {
                if (item instanceof Map<?, ?>) {
                    Map<String, Object> map = (Map<String, Object>) item;
                    MaintenanceStatus entryStatus = MaintenanceStatus.fromString(asString(map.get("status")));
                    entries.add(new TimelineEntry(
                            entryStatus,
                            asString(map.get("note")),
                            asString(map.get("photoUrl")),
                            asString(map.get("photoId")),
                            asString(map.get("updatedBy")),
                            parseDate(map.get("timestamp"))
                    ));
                }
            }
        }
        if (entries.isEmpty()) {
            entries.add(new TimelineEntry(currentStatus, "Report logged", null, null, createdAt));
        }
        return entries;
    }

    @Nullable
    private static String asString(@Nullable Object value) {
        return value instanceof String ? (String) value : null;
    }

    @NonNull
    private static String stringOrDefault(@Nullable Object value, @NonNull String fallback) {
        if (value instanceof String) {
            String trimmed = ((String) value).trim();
            if (!trimmed.isEmpty()) {
                return trimmed;
            }
        }
        return fallback;
    }

    @Nullable
    private static Date parseDate(@Nullable Object value) {
        if (value instanceof Date) {
            return (Date) value;
        }
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toDate();
        }
        return null;
    }
}
