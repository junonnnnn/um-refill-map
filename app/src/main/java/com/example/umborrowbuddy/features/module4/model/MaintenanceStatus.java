package com.example.umborrowbuddy.features.module4.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Report lifecycle statuses aligned with Module 2's {@code StationReport.Status} Firestore values.
 * {@link #OPEN} is presented to users and staff as "Received".
 */
public enum MaintenanceStatus {
    OPEN("Received"),
    IN_PROGRESS("In progress"),
    RESOLVED("Resolved"),
    CLOSED("Closed");

    private final String displayLabel;

    MaintenanceStatus(String displayLabel) {
        this.displayLabel = displayLabel;
    }

    @NonNull
    public String getDisplayLabel() {
        return displayLabel;
    }

    public boolean isQueueOpen() {
        return this == OPEN || this == IN_PROGRESS;
    }

    @Nullable
    public MaintenanceStatus nextStaffStatus() {
        if (this == OPEN) {
            return IN_PROGRESS;
        }
        if (this == IN_PROGRESS) {
            return RESOLVED;
        }
        return null;
    }

    @NonNull
    public static MaintenanceStatus fromString(@Nullable String raw) {
        if (raw == null) {
            return OPEN;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if ("RECEIVED".equals(normalized)) {
            return OPEN;
        }
        for (MaintenanceStatus status : values()) {
            if (status.name().equals(normalized)) {
                return status;
            }
        }
        return OPEN;
    }
}
