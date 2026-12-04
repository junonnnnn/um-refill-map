package com.example.umborrowbuddy.features.module4.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Priority levels for maintenance reports, ordered from highest urgency to lowest.
 */
public enum MaintenancePriority {
    URGENT(0, "Urgent"),
    HIGH(1, "High"),
    MEDIUM(2, "Medium"),
    LOW(3, "Low");

    private final int rank;
    private final String label;

    MaintenancePriority(int rank, String label) {
        this.rank = rank;
        this.label = label;
    }

    public int getRank() {
        return rank;
    }

    @NonNull
    public String getLabel() {
        return label;
    }

    /**
     * Parses a Firestore priority string safely, defaulting to {@link #MEDIUM} when missing or unknown.
     */
    @NonNull
    public static MaintenancePriority fromString(@Nullable String raw) {
        if (raw == null) {
            return MEDIUM;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (MaintenancePriority priority : values()) {
            if (priority.name().equals(normalized)) {
                return priority;
            }
        }
        return MEDIUM;
    }
}
