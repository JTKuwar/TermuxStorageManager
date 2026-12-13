/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.work;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.termuxmanager.MainActivity;
import com.termuxmanager.R;
import com.termuxmanager.utils.Formatters;

public final class NotificationHelper {
    public static final String CHANNEL_MONITORING = "monitoring";
    public static final String CHANNEL_CLEANUP = "cleanup_results";

    private static final int NOTIFICATION_LOW_STORAGE = 1001;
    private static final int NOTIFICATION_SCAN_REMINDER = 1002;

    private NotificationHelper() {
    }

    public static void createChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel monitoring = new NotificationChannel(
                CHANNEL_MONITORING,
                context.getString(R.string.notification_channel_monitoring),
                NotificationManager.IMPORTANCE_LOW);
        monitoring.setDescription(
                context.getString(R.string.notification_channel_monitoring_desc));
        manager.createNotificationChannel(monitoring);

        NotificationChannel cleanup = new NotificationChannel(
                CHANNEL_CLEANUP,
                context.getString(R.string.notification_channel_cleanup),
                NotificationManager.IMPORTANCE_DEFAULT);
        cleanup.setDescription(context.getString(R.string.notification_channel_cleanup_desc));
        manager.createNotificationChannel(cleanup);
    }

    public static void notifyLowStorage(Context context, long availableBytes) {
        String body = context.getString(R.string.notification_low_storage_body,
                Formatters.formatBytes(availableBytes));
        notify(context, NOTIFICATION_LOW_STORAGE,
                context.getString(R.string.notification_low_storage_title), body);
    }

    public static void notifyScanReminder(Context context) {
        notify(context, NOTIFICATION_SCAN_REMINDER,
                context.getString(R.string.notification_scan_reminder_title),
                context.getString(R.string.notification_scan_reminder_body));
    }

    private static void notify(Context context, int id, String title, String body) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return;
        }
        Intent openApp = new Intent(context, MainActivity.class);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, id, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(
                context, CHANNEL_MONITORING)
                .setSmallIcon(R.drawable.ic_nav_scanner)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build());
        } catch (SecurityException ignored) {
            // POST_NOTIFICATIONS may have been revoked between the check and notify().
        }
    }
}
