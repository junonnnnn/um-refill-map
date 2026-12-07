package com.example.umborrowbuddy.features.module4.notifications;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessaging;

public final class FcmTopicManager {

    private FcmTopicManager() { }

    @NonNull
    public static String stationTopic(@NonNull String stationId) {
        return "station_" + sanitizeTopicSuffix(stationId);
    }

    @NonNull
    public static String reportTopic(@NonNull String reportId) {
        return "report_" + sanitizeTopicSuffix(reportId);
    }

    @NonNull
    static String sanitizeTopicSuffix(@NonNull String rawId) {
        String sanitized = rawId.trim().replaceAll("[^a-zA-Z0-9-_.~%]", "_");
        return sanitized.isEmpty() ? "unknown" : sanitized;
    }

    public static void setStationFollowed(@NonNull String stationId, boolean following) {
        String topic = stationTopic(stationId);
        if (following) {
            FirebaseMessaging.getInstance().subscribeToTopic(topic);
        } else {
            FirebaseMessaging.getInstance().unsubscribeFromTopic(topic);
        }
    }
}
