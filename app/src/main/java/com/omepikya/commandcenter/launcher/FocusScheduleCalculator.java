package com.omepikya.commandcenter.launcher;

import java.util.Calendar;

/** Pure date/time rules for recurring weekly focus schedules. */
public final class FocusScheduleCalculator {

    public static final int ALL_DAYS_MASK = 0x7f;

    private FocusScheduleCalculator() {
    }

    public static boolean isValid(int daysMask, int hour, int minute, int durationMinutes) {
        return daysMask > 0
                && (daysMask & ~ALL_DAYS_MASK) == 0
                && hour >= 0 && hour <= 23
                && minute >= 0 && minute <= 59
                && durationMinutes >= 1 && durationMinutes <= 180;
    }

    /**
     * Returns the next selected local weekday/time strictly after now, or -1
     * for an invalid schedule. Calendar applies the device's current time zone.
     */
    public static long nextTriggerMillis(
            long nowMillis,
            int daysMask,
            int hour,
            int minute
    ) {
        if (daysMask <= 0 || (daysMask & ~ALL_DAYS_MASK) != 0
                || hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            return -1L;
        }

        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(nowMillis);

        for (int offset = 0; offset <= 7; offset++) {
            Calendar candidate = (Calendar) now.clone();
            candidate.add(Calendar.DAY_OF_YEAR, offset);
            candidate.set(Calendar.HOUR_OF_DAY, hour);
            candidate.set(Calendar.MINUTE, minute);
            candidate.set(Calendar.SECOND, 0);
            candidate.set(Calendar.MILLISECOND, 0);

            int dayBit = dayBit(candidate.get(Calendar.DAY_OF_WEEK));
            long trigger = candidate.getTimeInMillis();
            if ((daysMask & dayBit) != 0 && trigger > nowMillis) {
                return trigger;
            }
        }

        return -1L;
    }

    /** Converts Calendar's Sunday-first weekday constants to Monday-first bits. */
    public static int dayBit(int calendarDayOfWeek) {
        if (calendarDayOfWeek < Calendar.SUNDAY
                || calendarDayOfWeek > Calendar.SATURDAY) {
            return 0;
        }
        int mondayFirstIndex = (calendarDayOfWeek + 5) % 7;
        return 1 << mondayFirstIndex;
    }
}
