package com.example.umborrowbuddy.features.module5.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure validation and formatting of {@code refill_stations} documents for the assistant.
 *
 * <p>Only records that satisfy the approved Module 2 required fields are used, so the model
 * is never grounded on malformed station data.</p>
 */
public final class RefillAssistantStationRecords {

    static final String NO_VALID_RECORDS = "No valid station records are currently available.";

    /** One raw station document: canonical document ID plus its field map. */
    static final class Record {
        final String id;
        final Map<String, Object> data;

        Record(@NonNull String id, @NonNull Map<String, Object> data) {
            this.id = Objects.requireNonNull(id, "id");
            this.data = Objects.requireNonNull(data, "data");
        }
    }

    /** A selectable station shown in the report-station spinner. */
    public static final class StationOption {
        public final String id;
        public final String name;
        public final String building;

        StationOption(@NonNull String id, @NonNull String name, @NonNull String building) {
            this.id = id;
            this.name = name;
            this.building = building;
        }

        @Override
        @NonNull
        public String toString() {
            return id.isEmpty() ? name : name + " · " + building;
        }
    }

    private RefillAssistantStationRecords() {
    }

    /** Formats valid records as the per-turn source-of-truth context for the model. */
    @NonNull
    static String formatContext(@NonNull List<Record> records) {
        List<String> lines = new ArrayList<>();
        for (Record record : records) {
            if (!isValid(record)) continue;
            Map<String, Object> data = record.data;
            StringBuilder line = new StringBuilder()
                    .append("Station ID: ").append(record.id)
                    .append("; name: ").append(text(data, "name"))
                    .append("; building: ").append(text(data, "building"))
                    .append("; floor: ").append(text(data, "floor"))
                    .append("; landmark: ").append(text(data, "landmark"))
                    .append("; status: ").append(statusWords(text(data, "status")));

            String faculty = text(data, "faculty");
            String college = text(data, "college");
            String waterTypes = waterTypes(data.get("waterTypes"));
            if (!faculty.isEmpty()) line.append("; faculty: ").append(faculty);
            if (!college.isEmpty()) line.append("; college: ").append(college);
            if (!waterTypes.isEmpty()) line.append("; water types: ").append(waterTypes);
            lines.add(line.toString());
        }
        return lines.isEmpty() ? NO_VALID_RECORDS : String.join("\n", lines);
    }

    /** Returns valid stations sorted by name (case-insensitive), then by ID. */
    @NonNull
    static List<StationOption> stationOptions(@NonNull List<Record> records) {
        List<StationOption> stations = new ArrayList<>();
        for (Record record : records) {
            if (!isValid(record)) continue;
            stations.add(new StationOption(record.id, text(record.data, "name"),
                    text(record.data, "building")));
        }
        stations.sort(Comparator.comparing((StationOption station) -> station.name,
                String.CASE_INSENSITIVE_ORDER).thenComparing(station -> station.id));
        return stations;
    }

    static boolean isValid(@NonNull Record record) {
        Map<String, Object> data = record.data;
        return !record.id.trim().isEmpty()
                && !text(data, "name").isEmpty()
                && !text(data, "building").isEmpty()
                && !text(data, "floor").isEmpty()
                && !text(data, "landmark").isEmpty()
                && validStatus(text(data, "status"));
    }

    /** Plain words for a status code, so replies don't echo codes like OUT_OF_SERVICE. */
    @NonNull
    static String statusWords(@NonNull String status) {
        switch (status) {
            case "AVAILABLE": return "working";
            case "REPORTED": return "problem reported, may still work";
            case "OUT_OF_SERVICE": return "out of service";
            default: return "unknown";
        }
    }

    static boolean validStatus(@NonNull String status) {
        return "AVAILABLE".equals(status) || "REPORTED".equals(status)
                || "OUT_OF_SERVICE".equals(status) || "UNKNOWN".equals(status);
    }

    @NonNull
    private static String text(@NonNull Map<String, Object> data, @NonNull String key) {
        Object value = data.get(key);
        return value instanceof String ? ((String) value).trim() : "";
    }

    @NonNull
    static String waterTypes(@Nullable Object value) {
        if (!(value instanceof List)) return "";
        List<String> values = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (("COLD".equals(item) || "HOT".equals(item) || "FILTERED".equals(item))
                    && !values.contains(item)) {
                values.add((String) item);
            }
        }
        return String.join(", ", values);
    }
}
