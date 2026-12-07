package com.example.umborrowbuddy.features.module3.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * A validated issue report, ready to be written to {@code maintenance_reports/{reportId}}.
 *
 * <p>Fields match what Module 2 ({@code StationReport}) and Module 4
 * ({@code MaintenanceReport}) already read. Reports are visible to all verified UM users,
 * so no email or other personal profile detail is stored; only the reporter's Auth UID.</p>
 */
public final class IssueReportDraft {
    public static final int MAX_DESCRIPTION_LENGTH = 1000;
    public static final String STATUS_OPEN = "OPEN";

    public enum DescriptionProblem { MISSING, TOO_LONG }

    private final String stationId;
    private final String stationName;
    private final IssueCategory category;
    private final String description;
    private final String reporterUid;

    private IssueReportDraft(String stationId, String stationName, IssueCategory category,
                             String description, String reporterUid) {
        this.stationId = stationId;
        this.stationName = stationName;
        this.category = category;
        this.description = description;
        this.reporterUid = reporterUid;
    }

    /**
     * Builds a draft, throwing {@link IllegalArgumentException} for any invalid field.
     * The station must already have been confirmed to exist in {@code refill_stations}.
     */
    @NonNull
    public static IssueReportDraft create(@Nullable String stationId, @Nullable String stationName,
                                          @Nullable IssueCategory category, @Nullable String description,
                                          @Nullable String reporterUid) {
        String id = StationIdParser.parse(stationId);
        if (id == null) {
            throw new IllegalArgumentException("A valid station ID is required.");
        }
        if (category == null) {
            throw new IllegalArgumentException("A category is required.");
        }
        if (checkDescription(description) != null) {
            throw new IllegalArgumentException("A description of 1-" + MAX_DESCRIPTION_LENGTH
                    + " characters is required.");
        }
        if (reporterUid == null || reporterUid.trim().isEmpty()) {
            throw new IllegalArgumentException("The reporter UID is required.");
        }
        return new IssueReportDraft(id, stationNameOrId(stationName, id), category,
                description.trim(), reporterUid);
    }

    /** Returns null when the description is acceptable. */
    @Nullable
    public static DescriptionProblem checkDescription(@Nullable String description) {
        if (description == null || description.trim().isEmpty()) {
            return DescriptionProblem.MISSING;
        }
        if (description.trim().length() > MAX_DESCRIPTION_LENGTH) {
            return DescriptionProblem.TOO_LONG;
        }
        return null;
    }

    /** Uses the station's nonblank {@code name} field, falling back to its ID. */
    @NonNull
    public static String stationNameOrId(@Nullable Object name, @NonNull String stationId) {
        if (name instanceof String && !((String) name).trim().isEmpty()) {
            return ((String) name).trim();
        }
        return stationId;
    }

    /**
     * Firestore document data. {@code timestampValue} is normally
     * {@code FieldValue.serverTimestamp()}; it is a parameter so tests need no Firebase runtime.
     */
    @NonNull
    public Map<String, Object> toFirestoreMap(@NonNull Object timestampValue) {
        return toFirestoreMap(timestampValue, false);
    }

    /**
     * As {@link #toFirestoreMap(Object)}; with {@code hasPhoto} the report also gets
     * {@code hasPhoto: true}, and its {@link ReportPhoto} document must be written in the
     * same batch. Reports without a photo keep exactly the original eight fields.
     */
    @NonNull
    public Map<String, Object> toFirestoreMap(@NonNull Object timestampValue, boolean hasPhoto) {
        Map<String, Object> data = new HashMap<>();
        if (hasPhoto) {
            data.put("hasPhoto", true);
        }
        data.put("stationId", stationId);
        data.put("stationName", stationName);
        data.put("category", category.getStoredLabel());
        data.put("description", description);
        data.put("status", STATUS_OPEN);
        data.put("reporterUid", reporterUid);
        data.put("createdAt", timestampValue);
        data.put("updatedAt", timestampValue);
        return data;
    }

    @NonNull public String getStationId() { return stationId; }
    @NonNull public String getStationName() { return stationName; }
    @NonNull public IssueCategory getCategory() { return category; }
    @NonNull public String getDescription() { return description; }
    @NonNull public String getReporterUid() { return reporterUid; }
}
