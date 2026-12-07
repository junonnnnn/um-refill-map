package com.example.umborrowbuddy.features.module3.model;

import androidx.annotation.NonNull;

/**
 * Problem types a reporter can choose. The stored label is written to the report's
 * {@code category} field, which Module 4 shows as-is in its queue and detail screens.
 */
public enum IssueCategory {
    NO_WATER("No water"),
    LEAK("Leaking"),
    WATER_QUALITY("Water quality"),
    TEMPERATURE("Hot or cold not working"),
    HYGIENE("Dirty or unhygienic"),
    DAMAGED("Damaged or broken"),
    OTHER("Other");

    private final String storedLabel;

    IssueCategory(String storedLabel) {
        this.storedLabel = storedLabel;
    }

    @NonNull
    public String getStoredLabel() {
        return storedLabel;
    }
}
