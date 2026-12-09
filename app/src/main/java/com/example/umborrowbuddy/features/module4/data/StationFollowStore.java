package com.example.umborrowbuddy.features.module4.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

import java.util.HashSet;
import java.util.Set;

public final class StationFollowStore {

    private static final String PREFS_NAME = "m4_station_follows";
    private static final String KEY_FOLLOWED_STATIONS = "followed_station_ids";

    private StationFollowStore() { }

    public static boolean isFollowing(@NonNull Context context, @NonNull String stationId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> followed = prefs.getStringSet(KEY_FOLLOWED_STATIONS, null);
        return followed != null && followed.contains(stationId);
    }

    @NonNull
    public static Set<String> followedStations(@NonNull Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> followed = prefs.getStringSet(KEY_FOLLOWED_STATIONS, null);
        return followed == null ? new HashSet<>() : new HashSet<>(followed);
    }

    public static boolean toggleFollow(@NonNull Context context, @NonNull String stationId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> existing = prefs.getStringSet(KEY_FOLLOWED_STATIONS, null);
        Set<String> updated = existing == null ? new HashSet<>() : new HashSet<>(existing);
        boolean nowFollowing;
        if (updated.contains(stationId)) {
            updated.remove(stationId);
            nowFollowing = false;
        } else {
            updated.add(stationId);
            nowFollowing = true;
        }
        prefs.edit().putStringSet(KEY_FOLLOWED_STATIONS, updated).apply();
        return nowFollowing;
    }
}
