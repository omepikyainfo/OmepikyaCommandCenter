package com.omepikya.commandcenter.launcher;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;

/** Persists and schedules one upcoming occurrence of a weekly focus routine. */
public final class FocusScheduleManager {

    static final String ACTION_SCHEDULE_START =
            "com.omepikya.commandcenter.FOCUS_SCHEDULE_START";

    private static final String PREFS = "omepikya_focus_schedule";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_DAYS = "days";
    private static final String KEY_HOUR = "hour";
    private static final String KEY_MINUTE = "minute";
    private static final String KEY_DURATION = "duration";
    private static final int REQUEST_CODE = 42028;

    private FocusScheduleManager() {
    }

    public static synchronized boolean save(
            Context context,
            int daysMask,
            int hour,
            int minute,
            int durationMinutes
    ) {
        if (context == null || !FocusScheduleCalculator.isValid(
                daysMask, hour, minute, durationMinutes)) {
            return false;
        }

        Context app = context.getApplicationContext();
        prefs(app).edit()
                .putBoolean(KEY_ENABLED, true)
                .putInt(KEY_DAYS, daysMask)
                .putInt(KEY_HOUR, hour)
                .putInt(KEY_MINUTE, minute)
                .putInt(KEY_DURATION, durationMinutes)
                .apply();
        scheduleNext(app);
        return true;
    }

    public static synchronized void disable(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        prefs(app).edit().putBoolean(KEY_ENABLED, false).apply();
        cancelNext(app);
    }

    public static boolean isEnabled(Context context) {
        return context != null && prefs(context).getBoolean(KEY_ENABLED, false);
    }

    public static int getDaysMask(Context context) {
        return context == null ? 0 : prefs(context).getInt(KEY_DAYS, 0);
    }

    public static int getHour(Context context) {
        return context == null ? 9 : prefs(context).getInt(KEY_HOUR, 9);
    }

    public static int getMinute(Context context) {
        return context == null ? 0 : prefs(context).getInt(KEY_MINUTE, 0);
    }

    public static int getDurationMinutes(Context context) {
        return context == null ? 25 : prefs(context).getInt(KEY_DURATION, 25);
    }

    /** Rebuilds the next alarm after a reboot or device time-zone/time change. */
    public static synchronized void restore(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        if (isEnabled(app)) {
            scheduleNext(app);
        } else {
            cancelNext(app);
        }
    }

    /** Handles one occurrence, then queues the next selected weekday. */
    public static synchronized void onScheduledStart(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        if (!isEnabled(app)) return;

        // Queue the next weekly occurrence before starting this one.
        scheduleNext(app);

        String sessionState = FocusSessionManager.getState(app);
        if (FocusSessionManager.STATE_RUNNING.equals(sessionState)
                || FocusSessionManager.STATE_PAUSED.equals(sessionState)) {
            // Never interrupt a session the user already has in progress.
            return;
        }

        FocusSessionManager.start(app, getDurationMinutes(app));
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static void scheduleNext(Context context) {
        if (!isEnabled(context)) return;

        long triggerAt = FocusScheduleCalculator.nextTriggerMillis(
                System.currentTimeMillis(),
                getDaysMask(context),
                getHour(context),
                getMinute(context)
        );
        if (triggerAt <= 0L) return;

        AlarmManager alarms = (AlarmManager)
                context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pendingIntent = schedulePendingIntent(context, true);
        if (alarms == null || pendingIntent == null) return;

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && !alarms.canScheduleExactAlarms()) {
                alarms.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent
                );
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarms.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent
                );
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarms.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            } else {
                alarms.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            }
        } catch (SecurityException deniedExactAlarm) {
            try {
                alarms.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent
                );
            } catch (Exception ignored) {
                // The schedule remains saved and can be restored from this screen.
            }
        } catch (Exception ignored) {
            // The schedule remains saved and can be restored from this screen.
        }
    }

    private static void cancelNext(Context context) {
        AlarmManager alarms = (AlarmManager)
                context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pendingIntent = schedulePendingIntent(context, false);
        if (alarms != null && pendingIntent != null) {
            alarms.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }

    private static PendingIntent schedulePendingIntent(Context context, boolean create) {
        Intent intent = new Intent(context, FocusSessionReceiver.class);
        intent.setAction(ACTION_SCHEDULE_START);
        intent.setPackage(context.getPackageName());
        intent.setData(Uri.parse("omepikya://focus-session/weekly-schedule"));

        int flags = create
                ? PendingIntent.FLAG_UPDATE_CURRENT
                : PendingIntent.FLAG_NO_CREATE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        try {
            return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, flags);
        } catch (Exception ignored) {
            return null;
        }
    }
}
