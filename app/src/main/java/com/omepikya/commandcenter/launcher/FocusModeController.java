package com.omepikya.commandcenter.launcher;

import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/** Shared, permission-aware controller for Omepikya's Android interruption profiles. */
public final class FocusModeController {

    public static final String PREFS = "omepikya_focus_modes";
    public static final String KEY_ACTIVE = "active_mode";
    public static final String KEY_PREVIOUS_FILTER = "previous_filter";
    public static final String KEY_PENDING_MODE = "pending_mode";

    private static final Mode[] MODES = {
            new Mode("dnd", "Do Not Disturb",
                    "Silence calls, alerts and other interruptions.",
                    NotificationManager.INTERRUPTION_FILTER_NONE),
            new Mode("sleep", "Sleep",
                    "Allow alarms while silencing other interruptions.",
                    NotificationManager.INTERRUPTION_FILTER_ALARMS),
            new Mode("reduce", "Reduce Interruptions",
                    "Allow only priority interruptions configured in Android.",
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY),
            new Mode("work", "Work",
                    "Keep priority interruptions while you focus on work.",
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY),
            new Mode("personal", "Personal time",
                    "Keep only priority interruptions during your personal reset.",
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    };

    private FocusModeController() {}

    public static JSONObject snapshot(Context context) {
        JSONObject result = new JSONObject();
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        SharedPreferences preferences = preferences(context);
        boolean hasAccess = manager != null && manager.isNotificationPolicyAccessGranted();
        String active = preferences.getString(KEY_ACTIVE, "");
        int filter = manager == null
                ? NotificationManager.INTERRUPTION_FILTER_UNKNOWN
                : manager.getCurrentInterruptionFilter();
        Mode activeMode = find(active);

        try {
            result.put("hasAccess", hasAccess);
            result.put("activeMode", active);
            result.put("activeTitle", activeMode == null ? "" : activeMode.title);
            result.put("currentFilter", filter);
            result.put("currentFilterLabel", filterLabel(filter));
            result.put("modeChangedOutsideOmepikya",
                    activeMode != null && filter != activeMode.filter);
            result.put("modes", modesJson());
        } catch (Exception ignored) {
            // Return a best-effort status object.
        }
        return result;
    }

    public static JSONObject modesJson() {
        JSONArray modes = new JSONArray();
        for (Mode mode : MODES) {
            JSONObject item = new JSONObject();
            try {
                item.put("id", mode.id);
                item.put("title", mode.title);
                item.put("description", mode.description);
            } catch (Exception ignored) {
                // Keep the remaining mode entries.
            }
            modes.put(item);
        }
        JSONObject wrapper = new JSONObject();
        try {
            wrapper.put("items", modes);
        } catch (Exception ignored) {
            // Not expected for a JSON object.
        }
        return wrapper;
    }

    /** Returns true when the mode was applied; false when permission is missing. */
    public static boolean activate(Context context, String id) {
        Mode mode = find(id);
        if (mode == null) return false;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || !manager.isNotificationPolicyAccessGranted()) {
            preferences(context).edit().putString(KEY_PENDING_MODE, id).apply();
            return false;
        }

        SharedPreferences preferences = preferences(context);
        String active = preferences.getString(KEY_ACTIVE, "");
        if (active.isEmpty()) {
            preferences.edit()
                    .putInt(KEY_PREVIOUS_FILTER, manager.getCurrentInterruptionFilter())
                    .apply();
        }
        try {
            manager.setInterruptionFilter(mode.filter);
            preferences.edit()
                    .putString(KEY_ACTIVE, mode.id)
                    .remove(KEY_PENDING_MODE)
                    .apply();
            return true;
        } catch (SecurityException denied) {
            return false;
        }
    }

    public static boolean deactivate(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || !manager.isNotificationPolicyAccessGranted()) return false;
        SharedPreferences preferences = preferences(context);
        int previous = preferences.getInt(
                KEY_PREVIOUS_FILTER,
                NotificationManager.INTERRUPTION_FILTER_ALL
        );
        try {
            manager.setInterruptionFilter(previous);
            preferences.edit()
                    .remove(KEY_ACTIVE)
                    .remove(KEY_PENDING_MODE)
                    .remove(KEY_PREVIOUS_FILTER)
                    .apply();
            return true;
        } catch (SecurityException denied) {
            return false;
        }
    }

    public static void applyPendingIfGranted(Context context) {
        SharedPreferences preferences = preferences(context);
        String pending = preferences.getString(KEY_PENDING_MODE, "");
        if (pending.isEmpty()) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || !manager.isNotificationPolicyAccessGranted()) return;
        activate(context, pending);
    }

    public static boolean hasAccess(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        return manager != null && manager.isNotificationPolicyAccessGranted();
    }

    public static String filterLabel(int filter) {
        if (filter == NotificationManager.INTERRUPTION_FILTER_NONE) return "Total silence";
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALARMS) return "Alarms only";
        if (filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) return "Priority only";
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALL) return "All interruptions";
        return "Custom Android setting";
    }

    private static SharedPreferences preferences(Context context) {
        SharedPreferences current = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!current.contains(KEY_ACTIVE)
                && !current.contains(KEY_PREVIOUS_FILTER)
                && !current.contains(KEY_PENDING_MODE)) {
            // Migrate settings written by the earlier Activity.getPreferences() screen.
            SharedPreferences legacy = context.getSharedPreferences(
                    "launcher.FocusModeActivity_preferences",
                    Context.MODE_PRIVATE
            );
            if (legacy.contains(KEY_ACTIVE)
                    || legacy.contains(KEY_PREVIOUS_FILTER)
                    || legacy.contains(KEY_PENDING_MODE)) {
                SharedPreferences.Editor editor = current.edit();
                if (legacy.contains(KEY_ACTIVE)) {
                    editor.putString(KEY_ACTIVE, legacy.getString(KEY_ACTIVE, ""));
                }
                if (legacy.contains(KEY_PREVIOUS_FILTER)) {
                    editor.putInt(
                            KEY_PREVIOUS_FILTER,
                            legacy.getInt(
                                    KEY_PREVIOUS_FILTER,
                                    NotificationManager.INTERRUPTION_FILTER_ALL
                            )
                    );
                }
                if (legacy.contains(KEY_PENDING_MODE)) {
                    editor.putString(KEY_PENDING_MODE, legacy.getString(KEY_PENDING_MODE, ""));
                }
                editor.apply();
            }
        }
        return current;
    }

    private static Mode find(String id) {
        if (id == null || id.isEmpty()) return null;
        for (Mode mode : MODES) {
            if (mode.id.equals(id)) return mode;
        }
        return null;
    }

    private static final class Mode {
        final String id;
        final String title;
        final String description;
        final int filter;

        Mode(String id, String title, String description, int filter) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.filter = filter;
        }
    }
}
