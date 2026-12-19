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
