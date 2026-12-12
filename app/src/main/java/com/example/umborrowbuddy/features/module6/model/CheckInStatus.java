package com.example.umborrowbuddy.features.module6.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.PluralsRes;
import androidx.annotation.StringRes;

import com.example.umborrowbuddy.R;

/**
 * What a user saw at a station on a community check-in. Stored by name in
 * {@code station_checkins.status}. Advisory only: it never changes the station's own status,
 * which Module 2 owns.
 */
public enum CheckInStatus {
    WORKING(R.string.m6_checkin_working, R.plurals.m6_summary_working),
    NOT_WORKING(R.string.m6_checkin_not_working, R.plurals.m6_summary_not_working),
    SLOW(R.string.m6_checkin_slow, R.plurals.m6_summary_slow),
    DIRTY(R.string.m6_checkin_dirty, R.plurals.m6_summary_dirty);

    @StringRes public final int label;
    @PluralsRes public final int summary;

    CheckInStatus(@StringRes int label, @PluralsRes int summary) {
        this.label = label;
        this.summary = summary;
    }

    /** The stored name, or null when it is missing or not one of the four values. */
    @Nullable
    public static CheckInStatus fromStored(@Nullable Object value) {
        if (!(value instanceof String)) return null;
        for (CheckInStatus status : values()) {
            if (status.name().equals(value)) return status;
        }
        return null;
    }

    @NonNull
    public String stored() {
        return name();
    }
}
