package com.omepikya.commandcenter.launcher;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;

import java.util.concurrent.TimeUnit;

/**
 * Stores and schedules one local focus session.
 *
 * The session is a timer only: it keeps running while the user switches apps,
 * but it does not block, hide, or monitor other applications.
 */
public final class FocusSessionManager {

    public static final String STATE_IDLE = "idle";
    public static final String STATE_RUNNING = "running";
    public static final String STATE_PAUSED = "paused";
    public static final String STATE_COMPLETED = "completed";

    static final String ACTION_COMPLETE =
            "com.omepikya.commandcenter.FOCUS_SESSION_COMPLETE";

    private static final String PREFS = "omepikya_focus_session";
    private static final String KEY_STATE = "state";
    private static final String KEY_END_AT = "end_at";
    private static final String KEY_REMAINING = "remaining";
    private static final String KEY_DURATION = "duration";
    private static final String CHANNEL_ID = "omepikya_focus";
    private static final int NOTIFICATION_ID = 42025;

    private FocusSessionManager() {
    }

    public static synchronized boolean start(Context context, int durationMinutes) {
        if (context == null || durationMinutes < 1 || durationMinutes > 180) {
            return false;
        }

        Context app = context.getApplicationContext();
        long duration = TimeUnit.MINUTES.toMillis(durationMinutes);
        long endAt = System.currentTimeMillis() + duration;

        SharedPreferences.Editor editor = prefs(app).edit();
        editor.putString(KEY_STATE, STATE_RUNNING);
        editor.putLong(KEY_DURATION, duration);
        editor.putLong(KEY_REMAINING, duration);
        editor.putLong(KEY_END_AT, endAt);
        editor.apply();

        scheduleCompletion(app, endAt);
        return true;
    }

    public static synchronized boolean pause(Context context) {
        if (context == null || !STATE_RUNNING.equals(getState(context))) {
            return false;
        }

        Context app = context.getApplicationContext();
        long remaining = Math.max(0L, getEndAt(app) - System.currentTimeMillis());
        cancelCompletion(app);

        if (remaining == 0L) {
            prefs(app).edit()
                    .putString(KEY_STATE, STATE_COMPLETED)
                    .putLong(KEY_REMAINING, 0L)
                    .apply();
            showCompletionNotification(app);
            return true;
        }

        prefs(app).edit()
                .putString(KEY_STATE, STATE_PAUSED)
                .putLong(KEY_REMAINING, remaining)
                .apply();
        return true;
    }

    public static synchronized boolean resume(Context context) {
        if (context == null || !STATE_PAUSED.equals(getState(context))) {
            return false;
        }

        Context app = context.getApplicationContext();
        long remaining = getRemainingMillis(app);
        if (remaining <= 0L) {
            prefs(app).edit().putString(KEY_STATE, STATE_COMPLETED).apply();
            showCompletionNotification(app);
            return false;
        }

        long endAt = System.currentTimeMillis() + remaining;
        prefs(app).edit()
                .putString(KEY_STATE, STATE_RUNNING)
                .putLong(KEY_END_AT, endAt)
                .apply();
        scheduleCompletion(app, endAt);
        return true;
    }

    public static synchronized void finish(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        cancelCompletion(app);
        prefs(app).edit()
                .putString(KEY_STATE, STATE_IDLE)
                .putLong(KEY_END_AT, 0L)
                .putLong(KEY_REMAINING, 0L)
                .putLong(KEY_DURATION, 0L)
                .apply();

        NotificationManager manager = (NotificationManager)
                app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.cancel(NOTIFICATION_ID);
        }
    }

    public static String getState(Context context) {
        if (context == null) return STATE_IDLE;
        return prefs(context).getString(KEY_STATE, STATE_IDLE);
    }

    public static long getRemainingMillis(Context context) {
        if (context == null) return 0L;
        String state = getState(context);
        if (STATE_RUNNING.equals(state)) {
            return Math.max(0L, getEndAt(context) - System.currentTimeMillis());
        }
        if (STATE_PAUSED.equals(state)) {
            return Math.max(0L, prefs(context).getLong(KEY_REMAINING, 0L));
        }
        return 0L;
    }

    public static long getDurationMillis(Context context) {
        if (context == null) return 0L;
        return Math.max(0L, prefs(context).getLong(KEY_DURATION, 0L));
    }

    /**
     * Called after device boot. Alarms do not survive a reboot, so a running
     * session is rescheduled from its persisted wall-clock end time.
     */
    public static synchronized void restoreAfterBoot(Context context) {
        if (context == null || !STATE_RUNNING.equals(getState(context))) {
            return;
        }

        Context app = context.getApplicationContext();
        long endAt = getEndAt(app);
        if (endAt <= System.currentTimeMillis()) {
            completeIfDue(app);
        } else {
            scheduleCompletion(app, endAt);
        }
    }

    static synchronized void completeIfDue(Context context) {
        if (context == null || !STATE_RUNNING.equals(getState(context))) {
            return;
        }

        Context app = context.getApplicationContext();
        if (getEndAt(app) > System.currentTimeMillis()) {
            return;
        }

        prefs(app).edit()
                .putString(KEY_STATE, STATE_COMPLETED)
                .putLong(KEY_REMAINING, 0L)
                .apply();
        cancelCompletion(app);
        showCompletionNotification(app);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static long getEndAt(Context context) {
        return prefs(context).getLong(KEY_END_AT, 0L);
    }

    private static void scheduleCompletion(Context context, long endAt) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pendingIntent = completionPendingIntent(context, true);
        if (alarms == null || pendingIntent == null) return;

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && !alarms.canScheduleExactAlarms()) {
                alarms.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        endAt,
                        pendingIntent
                );
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarms.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        endAt,
                        pendingIntent
                );
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarms.setExact(AlarmManager.RTC_WAKEUP, endAt, pendingIntent);
            } else {
                alarms.set(AlarmManager.RTC_WAKEUP, endAt, pendingIntent);
            }
        } catch (SecurityException deniedExactAlarm) {
            try {
                alarms.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        endAt,
                        pendingIntent
                );
            } catch (Exception ignored) {
                // The in-app timer still reflects the persisted end time.
            }
        } catch (Exception ignored) {
            // The in-app timer still reflects the persisted end time.
        }
    }

    private static void cancelCompletion(Context context) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pendingIntent = completionPendingIntent(context, false);
        if (alarms != null && pendingIntent != null) {
            alarms.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }

    private static PendingIntent completionPendingIntent(Context context, boolean create) {
        Intent intent = new Intent(context, FocusSessionReceiver.class);
        intent.setAction(ACTION_COMPLETE);
        intent.setPackage(context.getPackageName());
        intent.setData(Uri.parse("omepikya://focus-session/completion"));

        int flags = create ? PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_NO_CREATE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        try {
            return PendingIntent.getBroadcast(context, 42025, intent, flags);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void showCompletionNotification(Context context) {
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Focus sessions",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Notifications when an Omepikya focus session ends");
            manager.createNotificationChannel(channel);
        }

        Intent open = new Intent(
                context,
                com.omepikya.commandcenter.MainActivity.class
        );
        open.putExtra(
                com.omepikya.commandcenter.MainActivity.EXTRA_INITIAL_VIEW,
                "focusTimer"
        );
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        PendingIntent contentIntent;
        try {
            contentIntent = PendingIntent.getActivity(context, 42026, open, flags);
        } catch (Exception ignored) {
            return;
        }

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);

        builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Focus session complete")
                .setContentText("Your focus block is finished. Take a short break.")
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .setPriority(Notification.PRIORITY_DEFAULT);

        try {
            manager.notify(NOTIFICATION_ID, builder.build());
        } catch (SecurityException denied) {
            // On Android 13+, notifications may be disabled by the user.
        }
    }
}
