package com.omepikya.commandcenter.launcher;

/** Pure Java formatting helpers for usage statistics. */
public final class UsageDurationFormatter {

    private UsageDurationFormatter() {
        // Utility class.
    }

    public static String format(long durationMillis) {
        long totalMinutes = Math.max(0L, durationMillis) / 60000L;
        if (totalMinutes < 1L) return "Less than 1 min";

        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;

        if (hours == 0L) return minutes + " min";
        if (minutes == 0L) return hours + " hr";
        return hours + " hr " + minutes + " min";
    }
}
