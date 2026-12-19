package com.omepikya.commandcenter;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Schedules the end-of-session alert, using an inexact fallback without special access. */
public final class FocusSessionAlarms {
    private static final int REQUEST_CODE = 9036;

    private FocusSessionAlarms() { }

    /** Restores the active focus end alarm after a normal device reboot. */
    public static void restoreActiveSession(Context context) {
        android.content.SharedPreferences prefs =
                context.getSharedPreferences("omepikya_focus", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("running", false)) return;

        long sessionId = prefs.getLong("session_id", 0L);
        long endAtMillis = prefs.getLong("end_at", 0L);
        if (sessionId <= 0L || endAtMillis <= 0L) {
            prefs.edit().putBoolean("running", false)
                    .putLong("remaining", 0L).putLong("end_at", 0L).apply();
            return;
        }

        if (endAtMillis <= System.currentTimeMillis()) {
            int minutes = prefs.getInt("minutes", 25);
            if (FocusSessionStats.completeIfDue(context, sessionId)) {
                FocusSessionStats.postCompletionNotification(context, minutes);
            }
            cancel(context, sessionId);
        } else {
            schedule(context, endAtMillis, sessionId);
        }
    }


    public static void schedule(Context context, long endAtMillis, long sessionId) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null || sessionId <= 0L) return;
        PendingIntent operation = buildPendingIntent(context, sessionId);
        if (operation == null) return;

        try {
            if (Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, endAtMillis, operation);
            } else {
                manager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, endAtMillis, operation);
            }
        } catch (SecurityException exception) {
            manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, endAtMillis, operation);
        }
    }

    public static void cancel(Context context, long sessionId) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null || sessionId <= 0L) return;
        PendingIntent operation = buildPendingIntent(context, sessionId);
        if (operation != null) manager.cancel(operation);
    }

    private static PendingIntent buildPendingIntent(Context context, long sessionId) {
        Intent intent = new Intent(context, FocusSessionAlarmReceiver.class);
        intent.putExtra(FocusSessionAlarmReceiver.EXTRA_SESSION_ID, sessionId);
        return PendingIntent.getBroadcast(
                context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
