package com.omepikya.commandcenter.launcher;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Process;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reads real Android usage data for the Astryx Screen Time surface. */
public final class ScreenTimeDataProvider {

    private ScreenTimeDataProvider() {}

    public static JSONObject snapshot(Context context) {
        JSONObject result = new JSONObject();
        JSONArray week = new JSONArray();
        JSONArray apps = new JSONArray();

        try {
            boolean allowed = hasUsageAccess(context);
            result.put("hasAccess", allowed);
            result.put("week", week);
            result.put("apps", apps);
            result.put("totalMillis", 0L);
            result.put("totalLabel", allowed ? "No data yet" : "Permission needed");
            result.put("weekTotalLabel", "Usage history unavailable");

            if (!allowed) {
                result.put("message", "Enable Usage Access in Android Settings to see screen time.");
                return result;
            }

            UsageStatsManager manager = (UsageStatsManager)
                    context.getSystemService(Context.USAGE_STATS_SERVICE);
            if (manager == null) {
                result.put("message", "Android usage statistics are unavailable on this device.");
                return result;
            }

            long now = System.currentTimeMillis();
            Calendar midnight = Calendar.getInstance();
            midnight.set(Calendar.HOUR_OF_DAY, 0);
            midnight.set(Calendar.MINUTE, 0);
            midnight.set(Calendar.SECOND, 0);
            midnight.set(Calendar.MILLISECOND, 0);

            List<UsageStats> stats = manager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    midnight.getTimeInMillis(),
                    now
            );
            Map<String, Long> totalsByPackage = new HashMap<>();
            if (stats != null) {
                for (UsageStats stat : stats) {
                    if (stat == null || stat.getPackageName() == null) continue;
                    long duration = Math.max(0L, stat.getTotalTimeInForeground());
                    if (duration > 0L) {
                        Long old = totalsByPackage.get(stat.getPackageName());
                        totalsByPackage.put(
                                stat.getPackageName(),
                                (old == null ? 0L : old) + duration
                        );
                    }
                }
            }

            List<AppUsage> entries = new ArrayList<>();
            long totalMillis = 0L;
            for (Map.Entry<String, Long> item : totalsByPackage.entrySet()) {
                AppUsage entry = resolveApp(context, item.getKey(), item.getValue());
                entries.add(entry);
                totalMillis += item.getValue();
            }

            Collator collator = Collator.getInstance();
            Collections.sort(entries, (left, right) -> {
                int usage = Long.compare(right.durationMillis, left.durationMillis);
                return usage != 0 ? usage : collator.compare(left.name, right.name);
            });

            for (int i = 0; i < Math.min(20, entries.size()); i++) {
                AppUsage entry = entries.get(i);
                JSONObject app = new JSONObject();
                app.put("name", entry.name);
                app.put("packageName", entry.packageName);
                app.put("durationMillis", entry.durationMillis);
                app.put("durationLabel", UsageDurationFormatter.format(entry.durationMillis));
                apps.put(app);
            }

            long[] daily = loadWeeklyUsage(manager, now);
            long weekTotal = 0L;
            String[] labels = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
            int today = (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7;
            for (int i = 0; i < daily.length; i++) {
                JSONObject day = new JSONObject();
                day.put("label", labels[i]);
                day.put("durationMillis", daily[i]);
                day.put("isToday", i == today);
                week.put(day);
                weekTotal += daily[i];
            }

            result.put("totalMillis", totalMillis);
            result.put("totalLabel", UsageDurationFormatter.format(totalMillis));
            result.put("weekTotalMillis", weekTotal);
            result.put("weekTotalLabel", UsageDurationFormatter.format(weekTotal));
            result.put("message", entries.isEmpty()
                    ? "No app screen time recorded yet today."
                    : "Usage Access is enabled on this device.");
        } catch (Exception error) {
            try {
                result.put("error", true);
                result.put("message", "Android did not return screen-time data.");
            } catch (Exception ignored) {
                // The empty JSON object remains a safe fallback.
            }
        }
        return result;
    }

    public static boolean hasUsageAccess(Context context) {
        AppOpsManager appOps = (AppOpsManager)
                context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) return false;
        int mode = appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.getPackageName()
        );
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private static AppUsage resolveApp(Context context, String packageName, long duration) {
        String label = packageName;
        try {
            PackageManager manager = context.getPackageManager();
            ApplicationInfo info = manager.getApplicationInfo(packageName, 0);
            CharSequence appLabel = manager.getApplicationLabel(info);
            if (appLabel != null && appLabel.length() > 0) {
                label = appLabel.toString();
            }
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {
            // Keep the package name when Android package visibility hides app metadata.
        }
        return new AppUsage(label, packageName, duration);
    }

    private static long[] loadWeeklyUsage(UsageStatsManager manager, long now) {
        long[] totals = new long[7];
        Calendar monday = Calendar.getInstance();
        monday.setTimeInMillis(now);
        monday.set(Calendar.HOUR_OF_DAY, 0);
        monday.set(Calendar.MINUTE, 0);
        monday.set(Calendar.SECOND, 0);
        monday.set(Calendar.MILLISECOND, 0);
        int daysSinceMonday = (monday.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        monday.add(Calendar.DAY_OF_YEAR, -daysSinceMonday);

        UsageEvents events = manager.queryEvents(monday.getTimeInMillis(), now);
        if (events == null) return totals;

        UsageEvents.Event event = new UsageEvents.Event();
        String activePackage = null;
        long activeSince = 0L;
        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            int type = event.getEventType();
            boolean foreground = type == UsageEvents.Event.MOVE_TO_FOREGROUND
                    || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    && type == UsageEvents.Event.ACTIVITY_RESUMED);
            boolean background = type == UsageEvents.Event.MOVE_TO_BACKGROUND
                    || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    && type == UsageEvents.Event.ACTIVITY_PAUSED);
            long timestamp = event.getTimeStamp();
            String packageName = event.getPackageName();

            if (foreground) {
                if (activePackage != null && timestamp > activeSince) {
                    addInterval(totals, activeSince, timestamp);
                }
                activePackage = packageName;
                activeSince = timestamp;
            } else if (background && activePackage != null
                    && activePackage.equals(packageName)) {
                if (timestamp > activeSince) {
                    addInterval(totals, activeSince, timestamp);
                }
                activePackage = null;
                activeSince = 0L;
            }
        }
        if (activePackage != null && now > activeSince) {
            addInterval(totals, activeSince, now);
        }
        return totals;
    }

    private static void addInterval(long[] totals, long start, long end) {
        long cursor = start;
        while (cursor < end) {
            Calendar day = Calendar.getInstance();
            day.setTimeInMillis(cursor);
            day.set(Calendar.HOUR_OF_DAY, 0);
            day.set(Calendar.MINUTE, 0);
            day.set(Calendar.SECOND, 0);
            day.set(Calendar.MILLISECOND, 0);
            int index = (day.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            Calendar nextDay = (Calendar) day.clone();
            nextDay.add(Calendar.DAY_OF_YEAR, 1);
            long segmentEnd = Math.min(end, nextDay.getTimeInMillis());
            if (segmentEnd <= cursor) break;
            totals[index] += segmentEnd - cursor;
            cursor = segmentEnd;
        }
    }

    private static final class AppUsage {
        final String name;
        final String packageName;
        final long durationMillis;

        AppUsage(String name, String packageName, long durationMillis) {
            this.name = name;
            this.packageName = packageName;
            this.durationMillis = durationMillis;
        }
    }
}
