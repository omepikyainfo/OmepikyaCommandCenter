package com.omepikya.commandcenter;

import android.app.NotificationManager;
import android.content.Context;

/**
 * Applies Android's Priority interruption filter only when the user opted in,
 * access is granted, and the device is not already in another DND mode.
 * Restores the prior filter for the same focus session.
 */
public final class FocusNotificationSilencer {
    private static final String PREFS = "omepikya_focus";
    private static final String KEY_SESSION = "quiet_session_id";
    private static final String KEY_PREVIOUS_FILTER = "quiet_previous_filter";
    private static final String KEY_APPLIED = "quiet_filter_applied";

    private FocusNotificationSilencer() { }

    public static boolean hasAccess(Context context) {
        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return false;
        try {
            return manager.isNotificationPolicyAccessGranted();
        } catch (SecurityException exception) {
            return false;
        }
    }

    public static synchronized boolean applyForSession(Context context, long sessionId) {
        if (sessionId <= 0L) return false;
        android.content.SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean("silence_notifications", false) || !hasAccess(context)) return false;

        if (prefs.getLong(KEY_SESSION, -1L) == sessionId) {
            return prefs.getBoolean(KEY_APPLIED, false);
        }

        NotificationManager manager = (NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return false;

        final int previous;
        try {
            previous = manager.getCurrentInterruptionFilter();
        } catch (SecurityException exception) {
            return false;
        }

        // Do not relax an existing user-selected DND mode. Priority mode only
        // replaces the normal "All interruptions" filter.
        if (previous != NotificationManager.INTERRUPTION_FILTER_ALL) {
            prefs.edit().putLong(KEY_SESSION, sessionId)
                    .putInt(KEY_PREVIOUS_FILTER, previous)
                    .putBoolean(KEY_APPLIED, false).commit();
            return false;
        }

        // Persist the intended restoration before changing the system filter.
        if (!prefs.edit().putLong(KEY_SESSION, sessionId)
                .putInt(KEY_PREVIOUS_FILTER, previous)
                .putBoolean(KEY_APPLIED, true).commit()) return false;

        try {
            manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
            return true;
        } catch (SecurityException exception) {
            prefs.edit().putBoolean(KEY_APPLIED, false).apply();
            return false;
        }
    }

    public static synchronized void restore(Context context, long sessionId) {
        if (sessionId <= 0L) return;
        android.content.SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getLong(KEY_SESSION, -1L) != sessionId) return;

        boolean applied = prefs.getBoolean(KEY_APPLIED, false);
        int previous = prefs.getInt(KEY_PREVIOUS_FILTER,
                NotificationManager.INTERRUPTION_FILTER_ALL);
        if (applied && hasAccess(context)) {
            NotificationManager manager = (NotificationManager)
                    context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                try {
                    // If the user changed DND manually while a session was active,
                    // leave their new choice alone.
                    if (manager.getCurrentInterruptionFilter()
                            == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                        manager.setInterruptionFilter(previous);
                    }
                } catch (SecurityException ignored) {
                    // Access may have been revoked in Android Settings.
                }
            }
        }
        prefs.edit().remove(KEY_SESSION).remove(KEY_PREVIOUS_FILTER)
                .remove(KEY_APPLIED).apply();
    }
}
