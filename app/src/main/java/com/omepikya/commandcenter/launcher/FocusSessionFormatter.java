package com.omepikya.commandcenter.launcher;

/** Pure Java helpers for focus-session timer display. */
public final class FocusSessionFormatter {

    private FocusSessionFormatter() {
    }

    public static String formatRemaining(long millis) {
        long totalSeconds = Math.max(0L, millis + 999L) / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes, seconds);
    }

    public static boolean isAllowedDuration(int minutes) {
        return minutes >= 1 && minutes <= 180;
    }
}
