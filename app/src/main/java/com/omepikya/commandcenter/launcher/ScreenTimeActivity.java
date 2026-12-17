package com.omepikya.commandcenter.launcher;

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.app.usage.UsageEvents;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Daily app-usage summary powered by Android UsageStatsManager.
 *
 * Usage access is special app access. It is not requested as a silent runtime
 * permission: the user must open Android Settings and explicitly enable it.
 */
public final class ScreenTimeActivity extends AppCompatActivity {

    private static final int BG = Color.rgb(11, 13, 17);
    private static final int SURFACE = Color.rgb(23, 27, 35);
    private static final int TEXT = Color.rgb(245, 246, 248);
    private static final int MUTED = Color.rgb(157, 164, 176);
    private static final int ACCENT = Color.rgb(178, 197, 255);
    private static final int DIVIDER = Color.rgb(48, 53, 62);

    private LinearLayout usageList;
    private TextView totalTime;
    private TextView accessStatus;
    private TextView weeklySummary;
    private final List<View> weeklyBars = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUsage();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(20), dp(22), dp(30));
        scroll.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        TextView back = text("‹   OMEPIKYA", 13, ACCENT, true);
        back.setLetterSpacing(0.08f);
        back.setPadding(0, 0, 0, dp(10));
        back.setOnClickListener(v -> finish());
        page.addView(back);

        TextView title = text("Screen time", 28, TEXT, true);
        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(18);
        page.addView(title, titleParams);

        TextView subtitle = text("Your app usage today", 13, MUTED, false);
        LinearLayout.LayoutParams subtitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(5);
        page.addView(subtitle, subtitleParams);

        LinearLayout totalCard = new LinearLayout(this);
        totalCard.setOrientation(LinearLayout.VERTICAL);
        totalCard.setPadding(dp(18), dp(18), dp(18), dp(18));
        totalCard.setBackground(background(SURFACE, dp(18)));
        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(-1, -2);
        cardParams.topMargin = dp(24);
        page.addView(totalCard, cardParams);

        TextView totalLabel = text("TOTAL SCREEN TIME", 10, ACCENT, true);
        totalLabel.setLetterSpacing(0.12f);
        totalCard.addView(totalLabel);

        totalTime = text("—", 38, TEXT, true);
        LinearLayout.LayoutParams totalParams =
                new LinearLayout.LayoutParams(-1, -2);
        totalParams.topMargin = dp(8);
        totalCard.addView(totalTime, totalParams);

        TextView dayNote = text("From midnight until now", 12, MUTED, false);
        LinearLayout.LayoutParams dayNoteParams =
                new LinearLayout.LayoutParams(-1, -2);
        dayNoteParams.topMargin = dp(2);
        totalCard.addView(dayNote, dayNoteParams);

        LinearLayout weeklyCard = new LinearLayout(this);
        weeklyCard.setOrientation(LinearLayout.VERTICAL);
        weeklyCard.setPadding(dp(16), dp(16), dp(16), dp(14));
        weeklyCard.setBackground(background(SURFACE, dp(18)));
        LinearLayout.LayoutParams weeklyCardParams =
                new LinearLayout.LayoutParams(-1, -2);
        weeklyCardParams.topMargin = dp(12);
        page.addView(weeklyCard, weeklyCardParams);

        TextView weeklyTitle = text("LAST 7 DAYS", 10, ACCENT, true);
        weeklyTitle.setLetterSpacing(0.12f);
        weeklyCard.addView(weeklyTitle);

        weeklySummary = text("Usage history", 13, MUTED, false);
        LinearLayout.LayoutParams weeklySummaryParams =
                new LinearLayout.LayoutParams(-1, -2);
        weeklySummaryParams.topMargin = dp(5);
        weeklyCard.addView(weeklySummary, weeklySummaryParams);

        LinearLayout chartRow = new LinearLayout(this);
        chartRow.setOrientation(LinearLayout.HORIZONTAL);
        chartRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams chartRowParams =
                new LinearLayout.LayoutParams(-1, dp(112));
        chartRowParams.topMargin = dp(10);
        weeklyCard.addView(chartRow, chartRowParams);

        String[] dayLabels = {"M", "T", "W", "T", "F", "S", "S"};
        for (String dayLabel : dayLabels) {
            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            chartRow.addView(column, new LinearLayout.LayoutParams(0, -1, 1f));

            LinearLayout barTrack = new LinearLayout(this);
            barTrack.setOrientation(LinearLayout.VERTICAL);
            barTrack.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            column.addView(barTrack, new LinearLayout.LayoutParams(-1, dp(82)));

            View bar = new View(this);
            bar.setBackground(background(0xFF465064, dp(7)));
            barTrack.addView(bar, new LinearLayout.LayoutParams(dp(17), dp(6)));
            weeklyBars.add(bar);

            TextView label = text(dayLabel, 10, MUTED, true);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams labelParams =
                    new LinearLayout.LayoutParams(-1, dp(20));
            labelParams.topMargin = dp(5);
            column.addView(label, labelParams);
        }

        accessStatus = text("", 12, MUTED, false);
        LinearLayout.LayoutParams accessParams =
                new LinearLayout.LayoutParams(-1, -2);
        accessParams.topMargin = dp(14);
        page.addView(accessStatus, accessParams);

        TextView appsTitle = text("APP BREAKDOWN", 11, MUTED, true);
        appsTitle.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams appsTitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        appsTitleParams.topMargin = dp(28);
        page.addView(appsTitle, appsTitleParams);

        usageList = new LinearLayout(this);
        usageList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listParams =
                new LinearLayout.LayoutParams(-1, -2);
        listParams.topMargin = dp(10);
        page.addView(usageList, listParams);

        setContentView(scroll);
    }

    private void refreshUsage() {
        usageList.removeAllViews();

        if (!hasUsageAccess()) {
            totalTime.setText("Permission needed");
            renderWeeklyChart(new long[7]);
            accessStatus.setText(
                    "Android requires you to enable Usage Access before Omepikya can read app screen-time totals."
            );
            addSettingsButton();
            addInfo(
                    "Your choice stays under your control. You can revoke Usage Access at any time in Android Settings."
            );
            return;
        }

        accessStatus.setText("Usage Access is enabled on this device.");
        UsageStatsManager manager =
                (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);

        if (manager == null) {
            totalTime.setText("Unavailable");
            renderWeeklyChart(new long[7]);
            addInfo("Android's usage statistics service is not available on this device.");
            return;
        }

        Calendar start = Calendar.getInstance();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        long now = System.currentTimeMillis();
        renderWeeklyChart(loadWeeklyUsage(manager, now));
        List<UsageStats> stats = manager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                start.getTimeInMillis(),
                now
        );

        if (stats == null || stats.isEmpty()) {
            totalTime.setText("No data yet");
            addInfo("Android has not returned app-usage data for today. Check again after using a few apps.");
            return;
        }

        Map<String, Long> totalsByPackage = new HashMap<>();
        for (UsageStats stat : stats) {
            if (stat == null || stat.getPackageName() == null) continue;
            long used = Math.max(0L, stat.getTotalTimeInForeground());
            if (used <= 0L) continue;
            String packageName = stat.getPackageName();
            Long old = totalsByPackage.get(packageName);
            totalsByPackage.put(packageName, (old == null ? 0L : old) + used);
        }

        List<UsageEntry> entries = new ArrayList<>();
        long totalMillis = 0L;
        for (Map.Entry<String, Long> entry : totalsByPackage.entrySet()) {
            entries.add(resolveEntry(entry.getKey(), entry.getValue()));
            totalMillis += entry.getValue();
        }

        Collator collator = Collator.getInstance();
        Collections.sort(entries, (a, b) -> {
            int usageCompare = Long.compare(b.durationMillis, a.durationMillis);
            return usageCompare != 0 ? usageCompare : collator.compare(a.label, b.label);
        });

        totalTime.setText(UsageDurationFormatter.format(totalMillis));

        if (entries.isEmpty()) {
            addInfo("No app screen time recorded yet today.");
            return;
        }

        for (UsageEntry entry : entries) {
            addUsageRow(entry);
        }
    }

    private long[] loadWeeklyUsage(UsageStatsManager manager, long now) {
        long[] dailyTotals = new long[7];
        Calendar weekStart = Calendar.getInstance();
        weekStart.setTimeInMillis(now);
        weekStart.set(Calendar.HOUR_OF_DAY, 0);
        weekStart.set(Calendar.MINUTE, 0);
        weekStart.set(Calendar.SECOND, 0);
        weekStart.set(Calendar.MILLISECOND, 0);
        int daysSinceMonday = (weekStart.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        weekStart.add(Calendar.DAY_OF_YEAR, -daysSinceMonday);
        long startMillis = weekStart.getTimeInMillis();

        UsageEvents events = manager.queryEvents(startMillis, now);
        if (events == null) return dailyTotals;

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
                    addUsageInterval(dailyTotals, activeSince, timestamp);
                }
                activePackage = packageName;
                activeSince = timestamp;
            } else if (background && activePackage != null
                    && activePackage.equals(packageName)) {
                if (timestamp > activeSince) {
                    addUsageInterval(dailyTotals, activeSince, timestamp);
                }
                activePackage = null;
                activeSince = 0L;
            }
        }

        if (activePackage != null && now > activeSince) {
            addUsageInterval(dailyTotals, activeSince, now);
        }
        return dailyTotals;
    }

    /** Splits a foreground interval across local calendar days. */
    private void addUsageInterval(long[] totals, long startMillis, long endMillis) {
        long cursor = startMillis;
        while (cursor < endMillis) {
            Calendar day = Calendar.getInstance();
            day.setTimeInMillis(cursor);
            day.set(Calendar.HOUR_OF_DAY, 0);
            day.set(Calendar.MINUTE, 0);
            day.set(Calendar.SECOND, 0);
            day.set(Calendar.MILLISECOND, 0);

            int dayIndex = (day.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            Calendar nextDay = (Calendar) day.clone();
            nextDay.add(Calendar.DAY_OF_YEAR, 1);
            long segmentEnd = Math.min(endMillis, nextDay.getTimeInMillis());
            if (segmentEnd <= cursor) break;
            totals[dayIndex] += segmentEnd - cursor;
            cursor = segmentEnd;
        }
    }

    private void renderWeeklyChart(long[] totals) {
        long max = 0L;
        long sum = 0L;
        for (long value : totals) {
            max = Math.max(max, value);
            sum += value;
        }

        weeklySummary.setText(
                UsageDurationFormatter.format(sum) + " recorded this week"
        );

        Calendar today = Calendar.getInstance();
        int todayIndex = (today.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        for (int i = 0; i < weeklyBars.size(); i++) {
            long value = totals[i];
            int height = max <= 0L
                    ? dp(6)
                    : Math.max(dp(6), (int) (dp(72) * (value / (double) max)));
            View bar = weeklyBars.get(i);
            bar.setBackground(background(
                    i == todayIndex ? ACCENT : 0xFF465064,
                    dp(7)
            ));
            LinearLayout.LayoutParams params =
                    (LinearLayout.LayoutParams) bar.getLayoutParams();
            params.height = height;
            bar.setLayoutParams(params);
        }
    }

    private boolean hasUsageAccess() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
        if (appOps == null) return false;

        int mode = appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                getPackageName()
        );
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private UsageEntry resolveEntry(String packageName, long durationMillis) {
        String label = packageName;
        android.graphics.drawable.Drawable icon = null;

        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo info = pm.getApplicationInfo(packageName, 0);
            CharSequence appLabel = pm.getApplicationLabel(info);
            if (appLabel != null && appLabel.length() > 0) {
                label = appLabel.toString();
            }
            icon = pm.getApplicationIcon(info);
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {
            // Package visibility can hide details for some apps; keep the package name as a fallback.
        }

        return new UsageEntry(label, packageName, durationMillis, icon);
    }

    private void addUsageRow(UsageEntry entry) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), dp(9), dp(7), dp(9));

        ImageView icon = new ImageView(this);
        if (entry.icon != null) {
            icon.setImageDrawable(entry.icon);
        } else {
            icon.setImageDrawable(background(0xFF343A45, dp(10)));
        }
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);

        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(dp(38), dp(38));
        iconParams.rightMargin = dp(12);
        row.addView(icon, iconParams);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));

        TextView name = text(entry.label, 14, TEXT, true);
        labels.addView(name);

        TextView packageName = text(entry.packageName, 10, MUTED, false);
        packageName.setSingleLine(true);
        packageName.setMaxLines(1);
        LinearLayout.LayoutParams packageParams =
                new LinearLayout.LayoutParams(-1, -2);
        packageParams.topMargin = dp(2);
        labels.addView(packageName, packageParams);

        TextView duration = text(UsageDurationFormatter.format(entry.durationMillis), 12, ACCENT, true);
        duration.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        row.addView(duration, new LinearLayout.LayoutParams(dp(76), -2));

        usageList.addView(row, new LinearLayout.LayoutParams(-1, dp(58)));

        View divider = new View(this);
        divider.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams dividerParams =
                new LinearLayout.LayoutParams(-1, dp(1));
        dividerParams.leftMargin = dp(57);
        usageList.addView(divider, dividerParams);
    }

    private void addSettingsButton() {
        TextView button = text("Open Usage Access settings  →", 14, TEXT, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(14), 0, dp(14), 0);
        button.setBackground(background(0xFF222833, dp(13)));
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, dp(48));
        params.topMargin = dp(14);
        usageList.addView(button, params);
        button.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(this,
                        "Open Android Settings → Special app access → Usage access.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void addInfo(String message) {
        TextView info = text(message, 13, MUTED, false);
        info.setPadding(dp(4), dp(16), dp(4), dp(16));
        usageList.addView(info);
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(
                "sans-serif",
                bold ? Typeface.BOLD : Typeface.NORMAL
        ));
        return view;
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static final class UsageEntry {
        final String label;
        final String packageName;
        final long durationMillis;
        final android.graphics.drawable.Drawable icon;

        UsageEntry(String label, String packageName, long durationMillis,
                   android.graphics.drawable.Drawable icon) {
            this.label = label;
            this.packageName = packageName;
            this.durationMillis = durationMillis;
            this.icon = icon;
        }
    }
}
