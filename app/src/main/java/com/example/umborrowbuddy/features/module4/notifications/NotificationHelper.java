package com.example.umborrowbuddy.features.module4.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.umborrowbuddy.R;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;
import com.example.umborrowbuddy.features.module4.ui.ReportDetailActivity;

public final class NotificationHelper {

    public static final String CHANNEL_ID = "m4_maintenance_updates";

    private NotificationHelper() { }

    public static void ensureChannel(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || manager.getNotificationChannel(CHANNEL_ID) != null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.m4_notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
        );
        channel.setDescription(context.getString(R.string.m4_notif_channel_desc));
        manager.createNotificationChannel(channel);
    }

    public static boolean hasNotificationPermission(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static void showStatusUpdateNotification(
            @NonNull Context context,
            @NonNull MaintenanceReport report,
            @NonNull String latestNote) {
        String title = report.getStatus() == MaintenanceStatus.RESOLVED
                ? context.getString(
                        R.string.m4_notif_working_again_title,
                        report.getStationName())
                : context.getString(
                        R.string.m4_notif_status_title,
                        report.getStationName(),
                        report.getStatus().getDisplayLabel());
        String body = latestNote.isEmpty()
                ? context.getString(
                        R.string.m4_notif_working_again_body,
                        report.getCategory(),
                        report.getPriority().getLabel())
                : context.getString(
                        R.string.m4_notif_status_body,
                        report.getCategory(),
                        report.getPriority().getLabel(),
                        latestNote);
        showNotification(context, title, body, report.getId());
    }

    public static void showNotification(
            @NonNull Context context,
            @NonNull String title,
            @NonNull String body,
            @Nullable String reportId) {
        if (!hasNotificationPermission(context)) {
            return;
        }
        ensureChannel(context);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);

        if (reportId != null && !reportId.trim().isEmpty()) {
            Intent intent = new Intent(context, ReportDetailActivity.class);
            intent.putExtra(ReportDetailActivity.EXTRA_REPORT_ID, reportId);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    context,
                    reportId.hashCode(),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            builder.setContentIntent(pendingIntent);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        int notificationId = reportId != null ? reportId.hashCode() : (int) System.currentTimeMillis();
        NotificationManagerCompat.from(context).notify(notificationId, builder.build());
    }
}
