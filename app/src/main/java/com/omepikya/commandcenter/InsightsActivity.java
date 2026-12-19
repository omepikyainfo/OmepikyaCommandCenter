package com.omepikya.commandcenter;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Local screen-time and focus totals. Requires the user's explicit Usage Access grant. */
public class InsightsActivity extends Activity {
    private static final String PREFS = "omepikya_focus";
    private static final int BG = 0xFFF5F6FA;
    private static final int INK = 0xFF172642;
    private static final int MUTED = 0xFF78849A;
    private static final int ACCENT = 0xFF5268E8;
    private static final int LINE = 0xFFE4E8F0;
    private LinearLayout page;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(18), dp(22), dp(30));
        scroll.addView(page);
        setContentView(scroll);
        renderContent();
    }

    @Override protected void onResume() {
        super.onResume();
        if (page != null) renderContent();
    }

    private void renderContent() {
        page.removeAllViews();
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text("‹", 32, INK, Typeface.NORMAL);
        back.setGravity(Gravity.CENTER);
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        back.setOnClickListener(v -> finish());
        header.addView(text("INSIGHTS", 11, INK, Typeface.BOLD),
                new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(text(new SimpleDateFormat("EEE, d MMM", Locale.getDefault())
                .format(new Date()).toUpperCase(Locale.getDefault()), 10, MUTED, Typeface.BOLD));
        page.addView(header);

        page.addView(text("Your time,\nmore visible.", 30, INK, Typeface.BOLD), params(28, 0));
        page.addView(text("A private snapshot of your digital day.", 12, MUTED, Typeface.NORMAL), params(7, 0));

        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        String dayKey = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        long focusMinutes = prefs.getLong("day_" + dayKey, 0L);
        int sessions = prefs.getInt("count_" + dayKey, 0);
        int dailyGoal = prefs.getInt("daily_goal_minutes", 120);
        int streak = currentStreak(prefs, today);

        LinearLayout focusCard = card();
        focusCard.addView(text("OMEPIKYA FOCUS TODAY", 9, ACCENT, Typeface.BOLD));
        LinearLayout metrics = new LinearLayout(this);
        metrics.addView(metric("FOCUS TIME", formatMinutes(focusMinutes)),
                new LinearLayout.LayoutParams(0, -2, 1));
        metrics.addView(metric("SESSIONS", String.valueOf(sessions)),
                new LinearLayout.LayoutParams(0, -2, 1));
        metrics.addView(metric("STREAK", streak + " days"),
                new LinearLayout.LayoutParams(0, -2, 1));
        focusCard.addView(metrics, params(12, 0));
        TextView goalSummary = text(
                formatMinutes(focusMinutes) + " of " + formatMinutes(dailyGoal) + " goal",
                11, MUTED, Typeface.BOLD);
        focusCard.addView(goalSummary, params(16, 0));

        ProgressBar goalProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        goalProgress.setMax(Math.max(1, dailyGoal));
        goalProgress.setProgress((int) Math.min(focusMinutes, dailyGoal));
        goalProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        goalProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFEAF0FF));
        focusCard.addView(goalProgress, new LinearLayout.LayoutParams(-1, dp(8)));

        TextView goalLabel = text("DAILY TARGET", 9, MUTED, Typeface.BOLD);
        goalLabel.setLetterSpacing(.08f);
        focusCard.addView(goalLabel, params(14, 6));

        LinearLayout goalChoices = new LinearLayout(this);
        goalChoices.setOrientation(LinearLayout.HORIZONTAL);
        int[] goalValues = {60, 120, 180};
        String[] goalLabels = {"1 hour", "2 hours", "3 hours"};
        for (int i = 0; i < goalValues.length; i++) {
            final int selectedGoal = goalValues[i];
            boolean selected = selectedGoal == dailyGoal;
            Button option = button(goalLabels[i],
                    selected ? ACCENT : 0xFFF0F2F7,
                    selected ? Color.WHITE : INK);
            option.setTextSize(10);
            LinearLayout.LayoutParams optionParams = new LinearLayout.LayoutParams(0, dp(42), 1f);
            if (i > 0) optionParams.leftMargin = dp(6);
            goalChoices.addView(option, optionParams);
            option.setOnClickListener(v -> {
                prefs.edit().putInt("daily_goal_minutes", selectedGoal).apply();
                renderContent();
            });
        }
        focusCard.addView(goalChoices);
        page.addView(focusCard, params(22, 0));

        long weekTotal = 0L;
        int weekSessions = 0;
        long[] dailyMinutes = new long[7];
        String[] dayLabels = new String[7];
        SimpleDateFormat dayKeyFormat = new SimpleDateFormat("yyyyMMdd", Locale.US);
        SimpleDateFormat dayLabelFormat = new SimpleDateFormat("EE", Locale.getDefault());
        long maxDay = 0L;
        for (int i = 0; i < 7; i++) {
            Calendar day = (Calendar) today.clone();
            day.add(Calendar.DAY_OF_YEAR, i - 6);
            String key = dayKeyFormat.format(day.getTime());
            dailyMinutes[i] = prefs.getLong("day_" + key, 0L);
            weekTotal += dailyMinutes[i];
            weekSessions += prefs.getInt("count_" + key, 0);
            dayLabels[i] = dayLabelFormat.format(day.getTime()).toUpperCase(Locale.getDefault());
            maxDay = Math.max(maxDay, dailyMinutes[i]);
        }

        LinearLayout weekTrendCard = card();
        weekTrendCard.addView(text("LAST 7 DAYS · FOCUS TIME", 9, ACCENT, Typeface.BOLD));
        LinearLayout weekChart = new LinearLayout(this);
        weekChart.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        weekChart.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 7; i++) {
            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            TextView value = text(dailyMinutes[i] == 0L ? "–" : formatMinutes(dailyMinutes[i]),
                    8, MUTED, Typeface.BOLD);
            value.setGravity(Gravity.CENTER);
            column.addView(value, new LinearLayout.LayoutParams(-1, dp(16)));
            View bar = new View(this);
            GradientDrawable barShape = new GradientDrawable();
            barShape.setColor(i == 6 ? ACCENT : 0xFF9CAAF5);
            barShape.setCornerRadius(dp(5));
            bar.setBackground(barShape);
            int barHeight = dailyMinutes[i] == 0L ? dp(3)
                    : dp(8) + (int) Math.round(dp(42) * dailyMinutes[i] / (double) Math.max(1L, maxDay));
            LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(dp(15), barHeight);
            barParams.topMargin = dp(5);
            column.addView(bar, barParams);
            TextView dayLabel = text(dayLabels[i], 8, MUTED, Typeface.BOLD);
            dayLabel.setGravity(Gravity.CENTER);
            column.addView(dayLabel, new LinearLayout.LayoutParams(-1, dp(16)));
            weekChart.addView(column, new LinearLayout.LayoutParams(0, dp(90), 1));
        }
        weekTrendCard.addView(weekChart, params(12, 0));
        weekTrendCard.addView(text(formatDuration(weekTotal) + " focused  ·  " + weekSessions + " sessions",
                10, MUTED, Typeface.NORMAL), params(6, 0));
        page.addView(weekTrendCard, params(10, 0));


        LinearLayout dailyGoalCard = card();
        dailyGoalCard.addView(text("DAILY GOAL TRACKER", 9, ACCENT, Typeface.BOLD));
        Calendar weekStart = (Calendar) today.clone();
        weekStart.add(Calendar.DAY_OF_YEAR, -6);
        for (int dayIndex = 0; dayIndex < 7; dayIndex++) {
            Calendar day = (Calendar) weekStart.clone();
            day.add(Calendar.DAY_OF_YEAR, dayIndex);
            String key = new SimpleDateFormat("yyyyMMdd", Locale.US).format(day.getTime());
            long minutes = prefs.getLong("day_" + key, 0L);

            LinearLayout dayRow = new LinearLayout(this);
            dayRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView dayLabel = text(new SimpleDateFormat("EEE", Locale.getDefault())
                    .format(day.getTime()), 10, MUTED, Typeface.BOLD);
            dayRow.addView(dayLabel, new LinearLayout.LayoutParams(dp(38), -2));

            ProgressBar dayProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            dayProgress.setMax(Math.max(1, dailyGoal));
            dayProgress.setProgress((int) Math.min(minutes, dailyGoal));
            dayProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
            dayProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFEAF0FF));
            LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(0, dp(6), 1f);
            dayRow.addView(dayProgress, progressParams);

            TextView dayValue = text(formatMinutes(minutes), 10, INK, Typeface.BOLD);
            dayValue.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            dayRow.addView(dayValue, new LinearLayout.LayoutParams(dp(58), -2));
            dailyGoalCard.addView(dayRow, params(10, 0));
        }
        page.addView(dailyGoalCard, params(10, 0));

        page.addView(text("SCREEN TIME", 10, MUTED, Typeface.BOLD), params(24, 8));
        if (!hasUsageAccess()) {
            LinearLayout permissionCard = card();
            permissionCard.addView(text("Usage access is off", 16, INK, Typeface.BOLD));
            permissionCard.addView(text("Allow Omepikya to view aggregate app foreground time. Android asks you to grant this in Settings. The data stays on this device.", 11, MUTED, Typeface.NORMAL), params(7, 0));
            Button grant = button("Open Usage Access settings", ACCENT, Color.WHITE);
            permissionCard.addView(grant, params(14, 0));
            grant.setOnClickListener(v -> {
                try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); }
                catch (Exception e) { Toast.makeText(this, "Usage Access settings are unavailable.", Toast.LENGTH_LONG).show(); }
            });
            page.addView(permissionCard);
            return;
        }

        Map<String, Long> usage = queryTodayUsage(today.getTimeInMillis(), System.currentTimeMillis());
        long total = 0L;
        for (Long value : usage.values()) total += value;
        LinearLayout totalCard = card();
        totalCard.addView(text("TOTAL APP TIME", 9, ACCENT, Typeface.BOLD));
        totalCard.addView(text(formatDuration(total), 34, INK, Typeface.BOLD), params(6, 0));
        totalCard.addView(text("Foreground time recorded by Android today", 10, MUTED, Typeface.NORMAL), params(3, 0));
        page.addView(totalCard);

        page.addView(text("MOST USED APPS", 10, MUTED, Typeface.BOLD), params(22, 8));
        List<Map.Entry<String, Long>> sorted = new ArrayList<>(usage.entrySet());
        for (Iterator<Map.Entry<String, Long>> iterator = sorted.iterator(); iterator.hasNext();) {
            Map.Entry<String, Long> entry = iterator.next();
            if (entry.getValue() == null || entry.getValue() <= 0L
                    || getPackageName().equals(entry.getKey())) iterator.remove();
        }
        Collections.sort(sorted, (a, b) -> Long.compare(b.getValue(), a.getValue()));
        if (sorted.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(text("No app usage recorded yet today.", 12, MUTED, Typeface.NORMAL));
            page.addView(empty);
        } else {
            long max = sorted.get(0).getValue();
            int shown = 0;
            for (Map.Entry<String, Long> entry : sorted) {
                if (shown++ >= 8) break;
                addAppRow(entry.getKey(), entry.getValue(), max);
            }
        }
        page.addView(text("Usage permission can be switched off any time in Android Settings. Omepikya does not upload app usage.", 10, MUTED, Typeface.NORMAL), params(18, 0));
    }

    private int currentStreak(android.content.SharedPreferences prefs, Calendar today) {
        Calendar cursor = (Calendar) today.clone();
        String todayKey = new SimpleDateFormat("yyyyMMdd", Locale.US).format(cursor.getTime());
        if (prefs.getLong("day_" + todayKey, 0L) <= 0L) {
            cursor.add(Calendar.DAY_OF_YEAR, -1);
        }
        int streak = 0;
        for (int i = 0; i < 365; i++) {
            String key = new SimpleDateFormat("yyyyMMdd", Locale.US).format(cursor.getTime());
            if (prefs.getLong("day_" + key, 0L) <= 0L) break;
            streak++;
            cursor.add(Calendar.DAY_OF_YEAR, -1);
        }
        return streak;
    }

    private Map<String, Long> queryTodayUsage(long start, long end) {
        Map<String, Long> result = new HashMap<>();
        UsageStatsManager manager = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        if (manager == null) return result;
        try {
            List<UsageStats> stats = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end);
            if (stats == null) return result;
            for (UsageStats stat : stats) {
                if (stat == null || stat.getPackageName() == null) continue;
                Long previous = result.get(stat.getPackageName());
                result.put(stat.getPackageName(), (previous == null ? 0L : previous)
                        + stat.getTotalTimeInForeground());
            }
        } catch (SecurityException ignored) { }
        return result;
    }

    private boolean hasUsageAccess() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
        if (appOps == null) return false;
        int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(), getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private void addAppRow(String packageName, long duration, long max) {
        PackageManager pm = getPackageManager();
        String label = packageName;
        android.graphics.drawable.Drawable icon = null;
        try {
            ApplicationInfo info = pm.getApplicationInfo(packageName, 0);
            label = pm.getApplicationLabel(info).toString();
            icon = pm.getApplicationIcon(info);
        } catch (PackageManager.NameNotFoundException ignored) { }

        LinearLayout row = card();
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (icon != null) {
            ImageView image = new ImageView(this);
            image.setImageDrawable(icon);
            row.addView(image, new LinearLayout.LayoutParams(dp(34), dp(34)));
        }
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(text(label, 13, INK, Typeface.BOLD));
        content.addView(text(formatDuration(duration), 10, MUTED, Typeface.NORMAL), params(3, 0));
        View track = new View(this);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(0xFFEAF0FF);
        trackBg.setCornerRadius(dp(4));
        track.setBackground(trackBg);
        LinearLayout.LayoutParams trackParams = new LinearLayout.LayoutParams(-1, dp(5));
        trackParams.topMargin = dp(8);
        content.addView(track, trackParams);
        View bar = new View(this);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(ACCENT);
        barBg.setCornerRadius(dp(4));
        bar.setBackground(barBg);
        int maxWidth = Math.max(dp(80), getResources().getDisplayMetrics().widthPixels - dp(115));
        int width = (int) Math.max(dp(12), Math.round(maxWidth * duration / (double) Math.max(1L, max)));
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(width, dp(5));
        barParams.topMargin = -dp(5);
        content.addView(bar, barParams);
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(0, -2, 1);
        contentParams.leftMargin = dp(12);
        row.addView(content, contentParams);
        page.addView(row, params(0, 7));
    }

    private LinearLayout metric(String label, String value) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.addView(text(label, 9, MUTED, Typeface.BOLD));
        v.addView(text(value, 23, INK, Typeface.BOLD), params(5, 0));
        return v;
    }

    private LinearLayout card() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(15), dp(14), dp(15), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(19));
        bg.setStroke(dp(1), LINE);
        v.setBackground(bg);
        return v;
    }

    private TextView text(String value, float size, int color, int style) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(Typeface.DEFAULT, style);
        v.setIncludeFontPadding(true);
        return v;
    }

    private Button button(String value, int background, int foreground) {
        Button b = new Button(this);
        b.setText(value);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(foreground);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setMinHeight(dp(48));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(background);
        bg.setCornerRadius(dp(14));
        b.setBackground(bg);
        return b;
    }

    private String formatMinutes(long minutes) {
        return minutes >= 60 ? (minutes / 60) + "h " + (minutes % 60) + "m" : minutes + "m";
    }

    private String formatDuration(long millis) {
        return formatMinutes(Math.max(0L, millis / 60_000L));
    }

    private LinearLayout.LayoutParams params(int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        p.bottomMargin = dp(bottom);
        return p;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
