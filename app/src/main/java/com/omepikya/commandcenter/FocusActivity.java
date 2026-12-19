package com.omepikya.commandcenter;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.ComponentName;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.TileService;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * A deliberately quiet focus space with local session tracking and optional app blocking.
 */
public class FocusActivity extends Activity {
    private static final int BG = 0xFFF5F6FA;
    private static final int INK = 0xFF172642;
    private static final int MUTED = 0xFF78849A;
    private static final int ACCENT = 0xFF5268E8;
    private static final int LINE = 0xFFE4E8F0;
    private static final String PREFS = "omepikya_focus";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private TextView timerText, stateText, todayText, sessionsText, startButtonText;
    private EditText taskInput;
    private Button startButton;
    private int selectedMinutes = 25;
    private long remainingMillis = 25 * 60 * 1000L;
    private long endAtMillis;
    private boolean running;
    private long sessionId;
    private Button exactAlarmButton;
    private Switch silenceNotificationsSwitch;
    private TextView notificationAccessStatus;
    private Button notificationAccessButton;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            // The accessibility blocker can pause this session while this Activity
            // is in the background, so persisted state remains the source of truth.
            if (!prefs.getBoolean("running", false)) {
                running = false;
                remainingMillis = prefs.getLong("remaining", remainingMillis);
                endAtMillis = 0L;
                boolean completed = sessionId > 0L
                        && prefs.getLong("last_completed_session_id", -1L) == sessionId;
                if (completed) {
                    remainingMillis = 0L;
                    stateText.setText("SESSION COMPLETE");
                    startButton.setText("Start another session");
                } else {
                    stateText.setText("SESSION PAUSED");
                    startButton.setText("Resume focus");
                }
                renderTimer();
                renderStats();
                return;
            }
            endAtMillis = prefs.getLong("end_at", endAtMillis);
            remainingMillis = Math.max(0L, endAtMillis - System.currentTimeMillis());
            renderTimer();
            if (remainingMillis <= 0L) finishSession();
            else handler.postDelayed(this, 500L);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        restoreSession();
        buildUi();
        renderStats();
        renderTimer();
        updateExactAlarmButton();
    }

    private void restoreSession() {
        running = prefs.getBoolean("running", false);
        selectedMinutes = prefs.getInt("minutes", 25);
        remainingMillis = prefs.getLong("remaining", selectedMinutes * 60_000L);
        endAtMillis = prefs.getLong("end_at", 0L);
        sessionId = prefs.getLong("session_id", 0L);
        if (running) {
            remainingMillis = Math.max(0L, endAtMillis - System.currentTimeMillis());
            if (remainingMillis == 0L) {
                if (FocusSessionStats.completeIfDue(this, sessionId)) {
                    FocusSessionStats.postCompletionNotification(this, selectedMinutes);
                }
                FocusSessionAlarms.cancel(this, sessionId);
                running = false;
                remainingMillis = 0L;
                prefs.edit().putBoolean("running", false).putLong("remaining", 0L).putLong("end_at", 0L).apply();
            } else handler.post(tick);
        }
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(18), dp(22), dp(28));
        scroll.addView(page);
        setContentView(scroll);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text("‹", 32, INK, Typeface.NORMAL);
        back.setGravity(Gravity.CENTER);
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        back.setOnClickListener(v -> finish());
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView brandTitle = text("OMEPIKYA", 12, INK, Typeface.BOLD);
        brandTitle.setLetterSpacing(.16f);
        brand.addView(brandTitle);
        brand.addView(text("FOCUS SPACE", 9, MUTED, Typeface.BOLD));
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView day = text(new SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(new Date()).toUpperCase(Locale.getDefault()), 10, MUTED, Typeface.BOLD);
        header.addView(day);
        page.addView(header);

        page.addView(text("Make room\nfor what matters.", 31, INK, Typeface.BOLD), params(34, 0));
        page.addView(text("One task. One session. No noise.", 13, MUTED, Typeface.NORMAL), params(8, 0));

        LinearLayout taskCard = card();
        taskCard.addView(text("YOUR FOCUS", 10, ACCENT, Typeface.BOLD));
        taskInput = new EditText(this);
        taskInput.setSingleLine(true);
        taskInput.setTextSize(17);
        taskInput.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        taskInput.setTextColor(INK);
        taskInput.setHintTextColor(0xFFA0A9B8);
        taskInput.setHint("What are you working on?");
        taskInput.setPadding(0, dp(12), 0, dp(8));
        taskInput.setBackgroundColor(Color.TRANSPARENT);
        taskInput.setText(prefs.getString("task", ""));
        taskCard.addView(taskInput, params(4, 0));
        page.addView(taskCard, params(25, 0));

        LinearLayout timerCard = card();
        timerCard.setPadding(dp(18), dp(22), dp(18), dp(20));
        timerCard.setGravity(Gravity.CENTER_HORIZONTAL);
        stateText = text(running ? "SESSION IN PROGRESS" : "READY WHEN YOU ARE", 10, ACCENT, Typeface.BOLD);
        stateText.setLetterSpacing(.13f);
        timerCard.addView(stateText);
        timerText = text("25:00", 58, INK, Typeface.BOLD);
        timerText.setGravity(Gravity.CENTER);
        timerCard.addView(timerText, params(12, 0));
        timerCard.addView(text("Stay with this task until the timer ends.", 11, MUTED, Typeface.NORMAL), params(1, 0));

        LinearLayout presets = new LinearLayout(this);
        presets.setGravity(Gravity.CENTER);
        int[] choices = {15,25,50};
        for (int mins : choices) {
            Button choice = smallButton(mins + " min", mins == selectedMinutes ? ACCENT : 0xFFF0F2F7,
                    mins == selectedMinutes ? Color.WHITE : INK);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(42), 1);
            cp.setMargins(dp(4), dp(18), dp(4), 0);
            presets.addView(choice, cp);
            choice.setOnClickListener(v -> {
                if (running) return;
                selectedMinutes = mins;
                remainingMillis = mins * 60_000L;
                String savedTask = taskInput == null
                        ? prefs.getString("task", "")
                        : taskInput.getText().toString();
                prefs.edit().putString("task", savedTask).putInt("minutes", mins)
                        .putLong("remaining", remainingMillis).apply();
                buildUi();
                renderStats();
                renderTimer();
            });
        }

        Button customDuration = smallButton("Custom", 
                (selectedMinutes == 15 || selectedMinutes == 25 || selectedMinutes == 50)
                        ? 0xFFF0F2F7 : ACCENT,
                (selectedMinutes == 15 || selectedMinutes == 25 || selectedMinutes == 50)
                        ? INK : Color.WHITE);
        LinearLayout.LayoutParams customParams = new LinearLayout.LayoutParams(0, dp(42), 1);
        customParams.setMargins(dp(4), dp(18), dp(4), 0);
        presets.addView(customDuration, customParams);
        customDuration.setOnClickListener(v -> showCustomDurationPicker());

        timerCard.addView(presets);
        startButton = smallButton(running ? "Pause session" : "Start focus", ACCENT, Color.WHITE);
        startButton.setTextSize(14);
        timerCard.addView(startButton, new LinearLayout.LayoutParams(-1, dp(54)));
        startButton.setOnClickListener(v -> toggleSession());
        Button reset = smallButton("Reset timer", 0xFFF0F2F7, INK);
        timerCard.addView(reset, new LinearLayout.LayoutParams(-1, dp(44)));
        reset.setOnClickListener(v -> resetSession());
        exactAlarmButton = smallButton("Enable on-time finish alerts", 0xFFEAF0FF, ACCENT);
        timerCard.addView(exactAlarmButton, new LinearLayout.LayoutParams(-1, dp(44)));
        exactAlarmButton.setOnClickListener(v -> requestExactAlarmAccess());
        page.addView(timerCard, params(14, 0));

        LinearLayout notificationCard = card();
        notificationCard.addView(text("QUIET HOURS", 10, ACCENT, Typeface.BOLD));
        LinearLayout notificationRow = new LinearLayout(this);
        notificationRow.setOrientation(LinearLayout.HORIZONTAL);
        notificationRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout notificationCopy = new LinearLayout(this);
        notificationCopy.setOrientation(LinearLayout.VERTICAL);
        notificationCopy.addView(text("Silence notifications", 14, INK, Typeface.BOLD));
        notificationCopy.addView(text("Use Android Priority mode only while this timer runs.", 10, MUTED, Typeface.NORMAL), params(3, 0));
        notificationRow.addView(notificationCopy, new LinearLayout.LayoutParams(0, -2, 1));
        silenceNotificationsSwitch = new Switch(this);
        silenceNotificationsSwitch.setChecked(prefs.getBoolean("silence_notifications", false));
        silenceNotificationsSwitch.setContentDescription("Silence notifications during focus sessions");
        notificationRow.addView(silenceNotificationsSwitch);
        notificationCard.addView(notificationRow);
        notificationAccessStatus = text("", 10, MUTED, Typeface.NORMAL);
        notificationCard.addView(notificationAccessStatus, params(8, 0));
        notificationAccessButton = smallButton("Open Do Not Disturb access settings", 0xFFEAF0FF, ACCENT);
        notificationCard.addView(notificationAccessButton, params(8, 0));
        notificationAccessButton.setOnClickListener(v -> requestNotificationPolicyAccess());
        silenceNotificationsSwitch.setOnCheckedChangeListener((button, checked) -> {
            prefs.edit().putBoolean("silence_notifications", checked).apply();
            if (checked) {
                if (FocusNotificationSilencer.hasAccess(this)) {
                    if (running) FocusNotificationSilencer.applyForSession(this, sessionId);
                } else {
                    requestNotificationPolicyAccess();
                }
            } else {
                FocusNotificationSilencer.restore(this, sessionId);
            }
            updateNotificationSilencingUi();
        });
        page.addView(notificationCard, params(12, 0));


        Button manageApps = smallButton("Choose apps to block during focus", 0xFFEAF0FF, ACCENT);
        page.addView(manageApps, params(12, 0));
        manageApps.setOnClickListener(v -> startActivity(new Intent(this, DistractionControlActivity.class)));
        page.addView(text("Blocking is optional and works only after you enable Omepikya Focus Access in Android Accessibility settings.", 10, MUTED, Typeface.NORMAL), params(6, 0));

        LinearLayout quickTileCard = card();
        quickTileCard.addView(text("QUICK ACCESS", 9, ACCENT, Typeface.BOLD));
        quickTileCard.addView(text("Open Focus from your notification shade.", 13, INK, Typeface.BOLD), params(5, 0));
        quickTileCard.addView(text("Add the Focus tile to Android Quick Settings for one-swipe access.", 10, MUTED, Typeface.NORMAL), params(3, 0));
        Button addQuickTile = smallButton("Add Focus to Quick Settings", 0xFFEAF0FF, ACCENT);
        quickTileCard.addView(addQuickTile, params(10, 0));
        addQuickTile.setOnClickListener(v -> requestQuickSettingsTile());
        page.addView(quickTileCard, params(12, 0));


        page.addView(text("TODAY", 10, MUTED, Typeface.BOLD), params(24, 10));
        LinearLayout stats = new LinearLayout(this);
        stats.addView(statCard("FOCUS TIME", "0m", 0), new LinearLayout.LayoutParams(0, dp(92), 1));
        stats.addView(statCard("SESSIONS", "0", 1), new LinearLayout.LayoutParams(0, dp(92), 1));
        page.addView(stats);

        LinearLayout note = card();
        note.setOrientation(LinearLayout.HORIZONTAL);
        TextView glyph = text("✦", 22, ACCENT, Typeface.BOLD);
        note.addView(glyph, new LinearLayout.LayoutParams(dp(32), -2));
        LinearLayout noteText = new LinearLayout(this);
        noteText.setOrientation(LinearLayout.VERTICAL);
        noteText.addView(text("A small rule", 13, INK, Typeface.BOLD));
        noteText.addView(text("When your mind wanders, gently return to the task. You can pause whenever you need.", 11, MUTED, Typeface.NORMAL), params(4, 0));
        note.addView(noteText, new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(note, params(18, 0));
    }

    private View statCard(String label, String value, int index) {
        LinearLayout box = card();
        box.setPadding(dp(12), dp(13), dp(12), dp(12));
        TextView v = text(value, 23, INK, Typeface.BOLD);
        v.setTag("stat_" + index);
        box.addView(text(label, 9, MUTED, Typeface.BOLD));
        box.addView(v, params(8, 0));
        return box;
    }

    private void renderStats() {
        if (prefs == null) return;
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        long minutes = prefs.getLong("day_" + today, 0L);
        int sessions = prefs.getInt("count_" + today, 0);
        if (getWindow().getDecorView() instanceof android.view.ViewGroup) {
            android.view.ViewGroup root = (android.view.ViewGroup) getWindow().getDecorView();
            updateTag(root, "stat_0", minutes + "m");
            updateTag(root, "stat_1", String.valueOf(sessions));
        }
    }

    private void updateTag(android.view.ViewGroup group, String tag, String value) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (tag.equals(child.getTag()) && child instanceof TextView) ((TextView) child).setText(value);
            if (child instanceof android.view.ViewGroup) updateTag((android.view.ViewGroup) child, tag, value);
        }
    }



    private void requestQuickSettingsTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                Intent openFocus = new Intent(this, FocusActivity.class);
                openFocus.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent result = PendingIntent.getActivity(
                        this, 9038, openFocus,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                TileService.requestAddTileService(
                        this,
                        new ComponentName(this, FocusQuickSettingsTile.class),
                        "Omepikya Focus",
                        Icon.createWithResource(this, R.drawable.ic_focus_qs),
                        result
                );
                return;
            } catch (Exception ignored) {
                // Use the manual Quick Settings editor instructions below.
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("Add the Focus tile")
                .setMessage("Swipe down twice to open Quick Settings, tap Edit, then drag the Focus tile into your active tiles.")
                .setPositiveButton("Got it", null)
                .show();
    }

    private void showCustomDurationPicker() {
        if (running) {
            Toast.makeText(this, "Pause the current session before changing its length.", Toast.LENGTH_SHORT).show();
            return;
        }
        NumberPicker picker = new NumberPicker(this);
        picker.setMinValue(5);
        picker.setMaxValue(180);
        picker.setValue(Math.max(5, Math.min(180, selectedMinutes)));
        picker.setWrapSelectorWheel(false);
        picker.setContentDescription("Focus session length in minutes");

        LinearLayout container = new LinearLayout(this);
        container.setGravity(Gravity.CENTER);
        container.setPadding(dp(18), dp(4), dp(18), dp(4));
        container.addView(picker, new LinearLayout.LayoutParams(dp(112), -2));

        new AlertDialog.Builder(this)
                .setTitle("Custom focus length")
                .setMessage("Choose between 5 and 180 minutes.")
                .setView(container)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Set duration", (dialog, which) -> {
                    selectedMinutes = picker.getValue();
                    remainingMillis = selectedMinutes * 60_000L;
                    String savedTask = taskInput == null
                            ? prefs.getString("task", "")
                            : taskInput.getText().toString();
                    prefs.edit().putString("task", savedTask)
                            .putInt("minutes", selectedMinutes)
                            .putLong("remaining", remainingMillis).apply();
                    buildUi();
                    renderStats();
                    renderTimer();
                    updateExactAlarmButton();
                    updateNotificationSilencingUi();
                })
                .show();
    }

    private void toggleSession() {
        String task = taskInput.getText().toString().trim();
        prefs.edit().putString("task", task).apply();
        if (running) {
            remainingMillis = Math.max(0L, endAtMillis - System.currentTimeMillis());
            running = false;
            endAtMillis = 0L;
            handler.removeCallbacks(tick);
            FocusSessionAlarms.cancel(this, sessionId);
            FocusNotificationSilencer.restore(this, sessionId);
            persist();
        } else {
            if (remainingMillis <= 0L
                    || sessionId == 0L
                    || sessionId == prefs.getLong("last_completed_session_id", -1L)) {
                remainingMillis = selectedMinutes * 60_000L;
                sessionId = System.currentTimeMillis();
            }
            endAtMillis = System.currentTimeMillis() + remainingMillis;
            running = true;
            persist();
            FocusSessionAlarms.schedule(this, endAtMillis, sessionId);
            if (prefs.getBoolean("silence_notifications", false)) {
                FocusNotificationSilencer.applyForSession(this, sessionId);
            }
            requestNotificationPermission();
            handler.post(tick);
        }
        startButton.setText(running ? "Pause session" : "Resume focus");
        stateText.setText(running ? "SESSION IN PROGRESS" : "SESSION PAUSED");
        renderTimer();
    }

    private void finishSession() {
        running = false;
        remainingMillis = 0L;
        endAtMillis = 0L;
        handler.removeCallbacks(tick);
        FocusSessionAlarms.cancel(this, sessionId);
        boolean newlyCompleted = FocusSessionStats.completeIfDue(this, sessionId);
        FocusNotificationSilencer.restore(this, sessionId);
        if (newlyCompleted) FocusSessionStats.postCompletionNotification(this, selectedMinutes);
        prefs.edit().putBoolean("running", false).putLong("remaining", 0L)
                .putLong("end_at", 0L).apply();
        stateText.setText("SESSION COMPLETE");
        startButton.setText("Start another session");
        renderStats();
    }

    private void resetSession() {
        running = false;
        endAtMillis = 0L;
        FocusSessionAlarms.cancel(this, sessionId);
        FocusNotificationSilencer.restore(this, sessionId);
        sessionId = 0L;
        handler.removeCallbacks(tick);
        remainingMillis = selectedMinutes * 60_000L;
        persist();
        stateText.setText("READY WHEN YOU ARE");
        startButton.setText("Start focus");
        renderTimer();
    }

    private void persist() {
        prefs.edit().putBoolean("running", running).putLong("remaining", remainingMillis)
                .putLong("end_at", endAtMillis).putInt("minutes", selectedMinutes)
                .putLong("session_id", sessionId).apply();
    }

    private void renderTimer() {
        if (timerText == null) return;
        long sec = Math.max(0L, (remainingMillis + 999L) / 1000L);
        timerText.setText(String.format(Locale.getDefault(), "%02d:%02d", sec / 60L, sec % 60L));
    }

    @Override protected void onResume() {
        super.onResume();
        syncSessionFromPrefs();
    }

    private void syncSessionFromPrefs() {
        if (prefs == null || startButton == null) return;
        handler.removeCallbacks(tick);
        running = prefs.getBoolean("running", false);
        selectedMinutes = prefs.getInt("minutes", 25);
        remainingMillis = prefs.getLong("remaining", selectedMinutes * 60_000L);
        endAtMillis = prefs.getLong("end_at", 0L);
        sessionId = prefs.getLong("session_id", 0L);
        if (running) {
            remainingMillis = Math.max(0L, endAtMillis - System.currentTimeMillis());
            if (remainingMillis == 0L) {
                finishSession();
                return;
            }
            handler.post(tick);
            stateText.setText("SESSION IN PROGRESS");
            startButton.setText("Pause session");
        } else {
            boolean completed = sessionId > 0L
                    && prefs.getLong("last_completed_session_id", -1L) == sessionId;
            if (completed) {
                remainingMillis = 0L;
                stateText.setText("SESSION COMPLETE");
                startButton.setText("Start another session");
            } else {
                boolean paused = remainingMillis > 0L && remainingMillis < selectedMinutes * 60_000L;
                stateText.setText(paused ? "SESSION PAUSED" : "READY WHEN YOU ARE");
                startButton.setText(paused ? "Resume focus" : "Start focus");
            }
        }
        renderTimer();
        renderStats();
        updateExactAlarmButton();
        updateNotificationSilencingUi();
        if (running && prefs.getBoolean("silence_notifications", false)) {
            FocusNotificationSilencer.applyForSession(this, sessionId);
        }
    }

    private void updateNotificationSilencingUi() {
        if (notificationAccessStatus == null || notificationAccessButton == null
                || silenceNotificationsSwitch == null) return;
        boolean selected = prefs.getBoolean("silence_notifications", false);
        boolean granted = FocusNotificationSilencer.hasAccess(this);
        notificationAccessButton.setVisibility(selected && !granted ? View.VISIBLE : View.GONE);
        if (!selected) {
            notificationAccessStatus.setText("Off. Your phone's notification settings stay unchanged.");
        } else if (granted) {
            notificationAccessStatus.setText("Access granted. Normal mode switches to Priority; any existing DND mode is left unchanged.");
        } else {
            notificationAccessStatus.setText("Needs Do Not Disturb access from Android Settings. Not active yet.");
        }
        silenceNotificationsSwitch.setOnCheckedChangeListener(null);
        silenceNotificationsSwitch.setChecked(selected);
        silenceNotificationsSwitch.setOnCheckedChangeListener((button, checked) -> {
            prefs.edit().putBoolean("silence_notifications", checked).apply();
            if (checked) {
                if (FocusNotificationSilencer.hasAccess(this)) {
                    if (running) FocusNotificationSilencer.applyForSession(this, sessionId);
                } else {
                    requestNotificationPolicyAccess();
                }
            } else {
                FocusNotificationSilencer.restore(this, sessionId);
            }
            updateNotificationSilencingUi();
        });
    }

    private void requestNotificationPolicyAccess() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        } catch (Exception exception) {
            Toast.makeText(this,
                    "Open Android Settings > Sound & vibration > Do Not Disturb > Apps.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 9033);
        }
    }

    private void requestExactAlarmAccess() {
        if (Build.VERSION.SDK_INT < 31) return;
        AlarmManager manager = (AlarmManager) getSystemService(ALARM_SERVICE);
        if (manager != null && manager.canScheduleExactAlarms()) {
            Toast.makeText(this, "On-time finish alerts are already enabled.", Toast.LENGTH_SHORT).show();
            updateExactAlarmButton();
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception exception) {
            Toast.makeText(this, "Open Android Settings > Apps > Special app access > Alarms & reminders.", Toast.LENGTH_LONG).show();
        }
    }

    private void updateExactAlarmButton() {
        if (exactAlarmButton == null) return;
        if (Build.VERSION.SDK_INT < 31) {
            exactAlarmButton.setVisibility(View.GONE);
            return;
        }
        AlarmManager manager = (AlarmManager) getSystemService(ALARM_SERVICE);
        boolean allowed = manager != null && manager.canScheduleExactAlarms();
        exactAlarmButton.setVisibility(allowed ? View.GONE : View.VISIBLE);
    }

    @Override protected void onDestroy() {
        if (running) {
            remainingMillis = Math.max(0L, endAtMillis - System.currentTimeMillis());
            persist();
        }
        super.onDestroy();
    }

    private LinearLayout card() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), LINE);
        view.setBackground(bg);
        return view;
    }

    private TextView text(String value, float size, int color, int style) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, style);
        view.setIncludeFontPadding(true);
        return view;
    }

    private Button smallButton(String label, int bgColor, int fgColor) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(12);
        button.setTextColor(fgColor);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setMinHeight(dp(44));
        button.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(14));
        button.setBackground(bg);
        button.setStateListAnimator(null);
        return button;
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
