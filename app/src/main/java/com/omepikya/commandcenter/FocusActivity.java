package com.omepikya.commandcenter;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * A deliberately quiet focus space: task-first, timer-led and offline.
 * This first release tracks sessions locally; it does not claim to block apps.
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
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            // The accessibility blocker can pause this session while this Activity
            // is in the background, so persisted state remains the source of truth.
            if (!prefs.getBoolean("running", false)) {
                running = false;
                remainingMillis = prefs.getLong("remaining", remainingMillis);
                endAtMillis = 0L;
                stateText.setText("SESSION PAUSED");
                startButton.setText("Resume focus");
                renderTimer();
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
    }

    private void restoreSession() {
        running = prefs.getBoolean("running", false);
        selectedMinutes = prefs.getInt("minutes", 25);
        remainingMillis = prefs.getLong("remaining", selectedMinutes * 60_000L);
        endAtMillis = prefs.getLong("end_at", 0L);
        if (running) {
            remainingMillis = Math.max(0L, endAtMillis - System.currentTimeMillis());
            if (remainingMillis == 0L) {
                running = false;
                prefs.edit().putBoolean("running", false).putLong("remaining", 0L).apply();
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
                prefs.edit().putInt("minutes", mins).putLong("remaining", remainingMillis).apply();
                buildUi();
                renderStats();
                renderTimer();
            });
        }
        timerCard.addView(presets);
        startButton = smallButton(running ? "Pause session" : "Start focus", ACCENT, Color.WHITE);
        startButton.setTextSize(14);
        timerCard.addView(startButton, new LinearLayout.LayoutParams(-1, dp(54)));
        startButton.setOnClickListener(v -> toggleSession());
        Button reset = smallButton("Reset timer", 0xFFF0F2F7, INK);
        timerCard.addView(reset, new LinearLayout.LayoutParams(-1, dp(44)));
        reset.setOnClickListener(v -> resetSession());
        page.addView(timerCard, params(14, 0));

        Button manageApps = smallButton("Choose apps to block during focus", 0xFFEAF0FF, ACCENT);
        page.addView(manageApps, params(12, 0));
        manageApps.setOnClickListener(v -> startActivity(new Intent(this, DistractionControlActivity.class)));
        page.addView(text("Blocking is optional and works only after you enable Omepikya Focus Access in Android Accessibility settings.", 10, MUTED, Typeface.NORMAL), params(6, 0));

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

    private void toggleSession() {
        String task = taskInput.getText().toString().trim();
        prefs.edit().putString("task", task).apply();
        if (running) {
            remainingMillis = Math.max(0L, endAtMillis - System.currentTimeMillis());
            running = false;
            endAtMillis = 0L;
            handler.removeCallbacks(tick);
            persist();
        } else {
            if (remainingMillis <= 0L) remainingMillis = selectedMinutes * 60_000L;
            endAtMillis = System.currentTimeMillis() + remainingMillis;
            running = true;
            persist();
            handler.post(tick);
        }
        startButton.setText(running ? "Pause session" : "Resume focus");
        stateText.setText(running ? "SESSION IN PROGRESS" : "SESSION PAUSED");
        renderTimer();
    }

    private void finishSession() {
        running = false;
        remainingMillis = 0L;
        handler.removeCallbacks(tick);
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        long old = prefs.getLong("day_" + today, 0L);
        int count = prefs.getInt("count_" + today, 0);
        prefs.edit().putBoolean("running", false).putLong("remaining", 0L)
                .putLong("day_" + today, old + selectedMinutes)
                .putInt("count_" + today, count + 1).apply();
        stateText.setText("SESSION COMPLETE");
        startButton.setText("Start another session");
        renderStats();
    }

    private void resetSession() {
        running = false;
        endAtMillis = 0L;
        handler.removeCallbacks(tick);
        remainingMillis = selectedMinutes * 60_000L;
        persist();
        stateText.setText("READY WHEN YOU ARE");
        startButton.setText("Start focus");
        renderTimer();
    }

    private void persist() {
        prefs.edit().putBoolean("running", running).putLong("remaining", remainingMillis)
                .putLong("end_at", endAtMillis).putInt("minutes", selectedMinutes).apply();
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
            stateText.setText(remainingMillis > 0L && remainingMillis < selectedMinutes * 60_000L
                    ? "SESSION PAUSED" : "READY WHEN YOU ARE");
            startButton.setText(remainingMillis > 0L && remainingMillis < selectedMinutes * 60_000L
                    ? "Resume focus" : "Start focus");
        }
        renderTimer();
        renderStats();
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
