package com.example.umborrowbuddy.features.module4.notifications;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

public class RefillMapMessagingService extends FirebaseMessagingService {

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        // Token refresh hook; never log raw FCM tokens.
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        super.onMessageReceived(message);
        Map<String, String> data = message.getData();
        String reportId = data.get("reportId");

        String title = null;
        String body = null;
        if (message.getNotification() != null) {
            title = message.getNotification().getTitle();
            body = message.getNotification().getBody();
        }
        if (title == null || title.trim().isEmpty()) {
            title = data.get("title");
        }
        if (body == null || body.trim().isEmpty()) {
            body = data.get("body");
        }
        if (title == null || title.trim().isEmpty() || body == null || body.trim().isEmpty()) {
            return;
        }

        NotificationHelper.showNotification(getApplicationContext(), title, body, reportId);
    }
}
