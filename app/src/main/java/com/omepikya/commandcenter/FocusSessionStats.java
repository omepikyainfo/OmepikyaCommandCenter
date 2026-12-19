package com.omepikya.commandcenter;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Shared, idempotent completion logic for the live timer and its alarm receiver. */
public final class FocusSessionStats {
    private static final String PREFS = "omepikya_focus";
    private static final String CHANNEL_ID = "focus_session_finished";

    private FocusSessionStats() { }

    public static synchronized boolean completeIfDue(Context context, long expectedSessionId) {
        if (expectedSessionId <= 0L) return false;
        android.content.SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long sessionId = prefs.getLong("session_id", 0L);
        long endAt = prefs.getLong("end_at", 0L);
        if (!prefs.getBoolean("running", false)
                || sessionId != expectedSessionId
                || endAt <= 0L
                || endAt > System.currentTimeMillis()
                || prefs.getLong("last_completed_session_id", -1L) == expectedSessionId) {
            return false;
        }

        int minutes = Math.max(1, prefs.getInt("minutes", 25));
        String dayKey = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        long previousMinutes = prefs.getLong("day_" + dayKey, 0L);
        int previousSessions = prefs.getInt("count_" + dayKey, 0);
        boolean completed = prefs.edit()
                .putBoolean("running", false)
                .putLong("remaining", 0L)
                .putLong("end_at", 0L)
                .putLong("last_completed_session_id", expectedSessionId)
                .putLong("day_" + dayKey, previousMinutes + minutes)
                .putInt("count_" + dayKey, previousSessions + 1)
                .commit();
        if (completed) FocusNotificationSilencer.restore(context, expectedSessionId);
        return completed;
    }

    public static void postCompletionNotification(Context context, int minutes) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Focus session alerts", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("A notification when a focus session finishes.");
            manager.createNotificationChannel(channel);
        }

        Intent open = new Intent(context, FocusActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pending = PendingIntent.getActivity(
                context, 9034, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Focus session complete")
                .setContentText("Your " + Math.max(1, minutes) + "-minute session is finished.")
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setPriority(Notification.PRIORITY_DEFAULT);

        try {
            manager.notify(9035, builder.build());
        } catch (SecurityException ignored) {
            // Session data is still saved when notifications are not permitted.
        }
    }
}
