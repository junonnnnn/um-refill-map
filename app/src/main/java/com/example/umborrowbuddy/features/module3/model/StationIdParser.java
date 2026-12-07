package com.example.umborrowbuddy.features.module3.model;

import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * Validates a station ID typed by the reporter or received from Module 2: the canonical
 * {@code refill_stations/{stationId}} document ID, e.g. {@code fsktm-001}.
 * The ID is still looked up in Firestore before a report is submitted.
 */
public final class StationIdParser {
    private static final Pattern STATION_ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");

    private StationIdParser() { }

    /** Returns the trimmed station ID, or null when the input cannot be a canonical station ID. */
    @Nullable
    public static String parse(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return STATION_ID.matcher(trimmed).matches() ? trimmed : null;
    }
}
