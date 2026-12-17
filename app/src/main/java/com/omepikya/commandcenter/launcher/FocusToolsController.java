package com.omepikya.commandcenter.launcher;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Narrow bridge between the Astryx focus tools and native timer/alarm managers. */
public final class FocusToolsController {

    private static final int[] PRESETS = {25, 45, 60, 90};
    private static final String[] DAY_NAMES = {
            "Monday", "Tuesday", "Wednesday", "Thursday",
            "Friday", "Saturday", "Sunday"
    };
    private static final String[] DAY_SHORT_NAMES = {
            "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"
    };

    private FocusToolsController() {
    }

    public static JSONObject snapshot(Context context) {
        JSONObject result = new JSONObject();
        try {
            result.put("timer", timerSnapshot(context));
            result.put("schedule", scheduleSnapshot(context));
        } catch (Exception ignored) {
            // Return the fields already collected.
        }
        return result;
    }

    public static JSONObject timerSnapshot(Context context) {
        JSONObject result = new JSONObject();
        try {
            String state = FocusSessionManager.getState(context);
            long remaining = FocusSessionManager.getRemainingMillis(context);
            if (FocusSessionManager.STATE_RUNNING.equals(state) && remaining <= 0L) {
                FocusSessionManager.completeIfDue(context);
                state = FocusSessionManager.getState(context);
                remaining = FocusSessionManager.getRemainingMillis(context);
            }

            long duration = FocusSessionManager.getDurationMillis(context);
            result.put("state", state);
            result.put("remainingMillis", remaining);
            result.put("durationMillis", duration);
            result.put("remainingLabel", FocusSessionFormatter.formatRemaining(remaining));
            result.put("durationMinutes", Math.max(0L, duration / 60000L));
            result.put("isRunning", FocusSessionManager.STATE_RUNNING.equals(state));
            result.put("isPaused", FocusSessionManager.STATE_PAUSED.equals(state));
            result.put("isComplete", FocusSessionManager.STATE_COMPLETED.equals(state));

            JSONArray presets = new JSONArray();
            for (int preset : PRESETS) presets.put(preset);
            result.put("presets", presets);
        } catch (Exception ignored) {
            // Keep an empty snapshot rather than crashing the UI bridge.
        }
        return result;
    }

    public static JSONObject scheduleSnapshot(Context context) {
        JSONObject result = new JSONObject();
        try {
            boolean enabled = FocusScheduleManager.isEnabled(context);
            int daysMask = FocusScheduleManager.getDaysMask(context);
            int hour = FocusScheduleManager.getHour(context);
            int minute = FocusScheduleManager.getMinute(context);
            int duration = FocusScheduleManager.getDurationMinutes(context);
            long nextAt = enabled
                    ? FocusScheduleCalculator.nextTriggerMillis(
                            System.currentTimeMillis(), daysMask, hour, minute)
                    : -1L;

            result.put("enabled", enabled);
            result.put("daysMask", daysMask);
            result.put("hour", hour);
            result.put("minute", minute);
            result.put("durationMinutes", duration);
            result.put("daysLabel", describeDays(daysMask));
            result.put("timeLabel", formatTime(hour, minute));
            result.put("nextTriggerMillis", nextAt);
            result.put("nextTriggerLabel", nextAt > 0L ? formatDateTime(nextAt) : "");
        } catch (Exception ignored) {
            // Keep the defaults from JSONObject.
        }
        return result;
    }

    public static boolean startSession(Context context, int durationMinutes) {
        if (context == null || !FocusSessionFormatter.isAllowedDuration(durationMinutes)) {
            return false;
        }
        String state = FocusSessionManager.getState(context);
        if (FocusSessionManager.STATE_RUNNING.equals(state)
                || FocusSessionManager.STATE_PAUSED.equals(state)) {
            return false;
        }
        if (FocusSessionManager.STATE_COMPLETED.equals(state)) {
            FocusSessionManager.finish(context);
        }
        return FocusSessionManager.start(context, durationMinutes);
    }

    public static boolean pauseSession(Context context) {
        return FocusSessionManager.pause(context);
    }

    public static boolean resumeSession(Context context) {
        return FocusSessionManager.resume(context);
    }

    public static boolean finishSession(Context context) {
        String state = FocusSessionManager.getState(context);
        if (FocusSessionManager.STATE_IDLE.equals(state)) return false;
        FocusSessionManager.finish(context);
        return true;
    }

    public static boolean saveSchedule(
            Context context,
            int daysMask,
            int hour,
            int minute,
            int durationMinutes
    ) {
        return FocusScheduleManager.save(
                context, daysMask, hour, minute, durationMinutes
        );
    }

    public static void disableSchedule(Context context) {
        FocusScheduleManager.disable(context);
    }

    public static String describeDays(int daysMask) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < DAY_NAMES.length; i++) {
            if ((daysMask & (1 << i)) == 0) continue;
            if (result.length() > 0) result.append(", ");
            result.append(DAY_SHORT_NAMES[i]);
        }
        return result.length() == 0 ? "No days selected" : result.toString();
    }

    private static String formatTime(int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault())
                .format(calendar.getTime());
    }

    private static String formatDateTime(long millis) {
        return DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM,
                DateFormat.SHORT,
                Locale.getDefault()
        ).format(new Date(millis));
    }
}
