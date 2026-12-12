package com.example.umborrowbuddy.features.module6;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

/**
 * Public entry point to Module 6 for other modules, in the same style as Module 2's
 * StationReportContract: a package-restricted intent handled by the non-exported
 * {@link CommunityActivity}.
 */
public final class CommunityContract {
    public static final String ACTION_COMMUNITY = "com.example.umborrowbuddy.action.COMMUNITY";
    public static final String EXTRA_STATION_ID = "com.example.umborrowbuddy.extra.COMMUNITY_STATION_ID";

    private CommunityContract() {
    }

    /** Opens community check-ins and open-report confirmations for one station. */
    @NonNull
    public static Intent forStation(@NonNull Context context, @NonNull String stationId) {
        if (stationId == null || stationId.trim().isEmpty()) {
            throw new IllegalArgumentException("Station ID is required.");
        }
        return new Intent(ACTION_COMMUNITY).setPackage(context.getPackageName())
                .putExtra(EXTRA_STATION_ID, stationId.trim());
    }
}
