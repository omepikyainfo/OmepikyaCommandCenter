package com.omepikya.commandcenter.launcher;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** A persistent, non-blocking focus timer. */
public final class FocusSessionActivity extends AppCompatActivity {

    private static final int NOTIFICATION_PERMISSION_REQUEST = 42027;

    private static final int BG = Color.rgb(11, 13, 17);
    private static final int SURFACE = Color.rgb(23, 27, 35);
    private static final int SURFACE_HIGH = Color.rgb(37, 42, 52);
    private static final int TEXT = Color.rgb(245, 246, 248);
    private static final int MUTED = Color.rgb(157, 164, 176);
    private static final int ACCENT = Color.rgb(178, 197, 255);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateScreen();
            handler.postDelayed(this, 1000L);
        }
    };

    private final int[] presets = {25, 45, 60, 90};
    private final TextView[] presetViews = new TextView[presets.length];

    private TextView timer;
    private TextView stateLabel;
    private TextView primaryButton;
    private TextView finishButton;
    private int selectedMinutes = 25;
    private boolean pendingStartAfterNotificationPermission;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildScreen();
        updateScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(24), dp(22), dp(24), dp(30));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));

        TextView back = text("‹   OMEPIKYA", 13, ACCENT, true);
        back.setLetterSpacing(0.08f);
        back.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        back.setOnClickListener(v -> finish());
        page.addView(back, new LinearLayout.LayoutParams(-1, dp(34)));

        TextView title = text("Focus session", 28, TEXT, true);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(34);
        page.addView(title, titleParams);

        TextView subtitle = text(
                "Choose a block of time for one thing.",
                14, MUTED, false
        );
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(7);
        page.addView(subtitle, subtitleParams);

        LinearLayout timerCard = new LinearLayout(this);
        timerCard.setOrientation(LinearLayout.VERTICAL);
        timerCard.setGravity(Gravity.CENTER);
        timerCard.setPadding(dp(18), dp(26), dp(18), dp(26));
        timerCard.setBackground(background(SURFACE, dp(22)));
        LinearLayout.LayoutParams timerCardParams =
                new LinearLayout.LayoutParams(-1, dp(220));
        timerCardParams.topMargin = dp(30);
        page.addView(timerCard, timerCardParams);

        timer = text("25:00", 58, TEXT, true);
        timer.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        timer.setGravity(Gravity.CENTER);
        timerCard.addView(timer);

        stateLabel = text("READY WHEN YOU ARE", 11, ACCENT, true);
        stateLabel.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams stateParams =
                new LinearLayout.LayoutParams(-1, -2);
        stateParams.topMargin = dp(13);
        stateLabel.setGravity(Gravity.CENTER);
        timerCard.addView(stateLabel, stateParams);

        TextView durationTitle = text("SESSION LENGTH", 11, MUTED, true);
        durationTitle.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams durationTitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        durationTitleParams.topMargin = dp(30);
        page.addView(durationTitle, durationTitleParams);

        LinearLayout choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams choicesParams =
                new LinearLayout.LayoutParams(-1, dp(52));
        choicesParams.topMargin = dp(12);
        page.addView(choices, choicesParams);

        for (int i = 0; i < presets.length; i++) {
            final int index = i;
            TextView choice = text(presets[i] + "m", 13, TEXT, true);
            choice.setGravity(Gravity.CENTER);
            choice.setBackground(background(
                    presets[i] == selectedMinutes ? SURFACE_HIGH : SURFACE,
                    dp(13)
            ));
            LinearLayout.LayoutParams choiceParams =
                    new LinearLayout.LayoutParams(0, -1, 1f);
            if (i > 0) choiceParams.leftMargin = dp(7);
            choices.addView(choice, choiceParams);
            presetViews[i] = choice;
            choice.setOnClickListener(v -> {
                String state = FocusSessionManager.getState(this);
                if (!FocusSessionManager.STATE_IDLE.equals(state)
                        && !FocusSessionManager.STATE_COMPLETED.equals(state)) {
                    return;
                }
                selectedMinutes = presets[index];
                if (FocusSessionManager.STATE_COMPLETED.equals(
                        FocusSessionManager.getState(this))) {
                    FocusSessionManager.finish(this);
                }
                refreshPresetStyles();
                updateScreen();
            });
        }

        primaryButton = text("Start focus session", 15, BG, true);
        primaryButton.setGravity(Gravity.CENTER);
        primaryButton.setBackground(background(ACCENT, dp(15)));
        LinearLayout.LayoutParams primaryParams =
                new LinearLayout.LayoutParams(-1, dp(54));
        primaryParams.topMargin = dp(26);
        page.addView(primaryButton, primaryParams);
        primaryButton.setOnClickListener(v -> onPrimaryAction());

        finishButton = text("Finish session", 13, MUTED, true);
        finishButton.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams finishParams =
                new LinearLayout.LayoutParams(-1, dp(46));
        finishParams.topMargin = dp(7);
        page.addView(finishButton, finishParams);
        finishButton.setOnClickListener(v -> {
            FocusSessionManager.finish(this);
            updateScreen();
        });

        LinearLayout scheduleCard = new LinearLayout(this);
        scheduleCard.setGravity(Gravity.CENTER_VERTICAL);
        scheduleCard.setPadding(dp(15), dp(12), dp(15), dp(12));
        scheduleCard.setBackground(background(SURFACE_HIGH, dp(14)));
        LinearLayout.LayoutParams scheduleCardParams =
                new LinearLayout.LayoutParams(-1, dp(64));
        scheduleCardParams.topMargin = dp(16);
        page.addView(scheduleCard, scheduleCardParams);

        LinearLayout scheduleText = new LinearLayout(this);
        scheduleText.setOrientation(LinearLayout.VERTICAL);
        scheduleCard.addView(scheduleText, new LinearLayout.LayoutParams(0, -2, 1));

        scheduleText.addView(text("Weekly focus schedule", 14, TEXT, true));
        TextView scheduleSubtitle = text(
                "Choose repeating days and a start time", 11, MUTED, false
        );
        LinearLayout.LayoutParams scheduleSubtitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        scheduleSubtitleParams.topMargin = dp(3);
        scheduleText.addView(scheduleSubtitle, scheduleSubtitleParams);
        scheduleCard.addView(text("→", 20, ACCENT, true));
        scheduleCard.setOnClickListener(v ->
                startActivity(new android.content.Intent(this, FocusScheduleActivity.class)));

        TextView note = text(
                "Your timer keeps running when you switch apps. "
                        + "Omepikya does not block apps in this version.",
                12, MUTED, false
        );
        note.setGravity(Gravity.CENTER);
        note.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams noteParams =
                new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = dp(22);
        page.addView(note, noteParams);

        setContentView(scroll);
    }

    private void onPrimaryAction() {
        String state = FocusSessionManager.getState(this);

        if (FocusSessionManager.STATE_RUNNING.equals(state)) {
            FocusSessionManager.pause(this);
        } else if (FocusSessionManager.STATE_PAUSED.equals(state)) {
            FocusSessionManager.resume(this);
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                pendingStartAfterNotificationPermission = true;
                requestPermissions(
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        NOTIFICATION_PERMISSION_REQUEST
                );
                return;
            }
            startSelectedSession();
        }
        updateScreen();
    }

    private void startSelectedSession() {
        if (!FocusSessionFormatter.isAllowedDuration(selectedMinutes)
                || !FocusSessionManager.start(this, selectedMinutes)) {
            Toast.makeText(this, "Couldn't start the focus session.", Toast.LENGTH_SHORT).show();
        }
        updateScreen();
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @androidx.annotation.NonNull String[] permissions,
            @androidx.annotation.NonNull int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode != NOTIFICATION_PERMISSION_REQUEST
                || !pendingStartAfterNotificationPermission) {
            return;
        }

        pendingStartAfterNotificationPermission = false;
        boolean granted = grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;

        // Notification permission is optional: the timer still starts if denied.
        startSelectedSession();
        if (!granted) {
            Toast.makeText(
                    this,
                    "Focus is running, but Android may hide the completion notification.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void updateScreen() {
        if (timer == null) return;

        String state = FocusSessionManager.getState(this);
        long remaining = FocusSessionManager.getRemainingMillis(this);
        if (FocusSessionManager.STATE_RUNNING.equals(state) && remaining <= 0L) {
            FocusSessionManager.completeIfDue(this);
            state = FocusSessionManager.getState(this);
            remaining = FocusSessionManager.getRemainingMillis(this);
        }

        if (FocusSessionManager.STATE_RUNNING.equals(state)) {
            timer.setText(FocusSessionFormatter.formatRemaining(remaining));
            stateLabel.setText("FOCUS IN PROGRESS");
            primaryButton.setText("Pause session");
            finishButton.setVisibility(View.VISIBLE);
            setPresetsEnabled(false);
        } else if (FocusSessionManager.STATE_PAUSED.equals(state)) {
            timer.setText(FocusSessionFormatter.formatRemaining(remaining));
            stateLabel.setText("SESSION PAUSED");
            primaryButton.setText("Resume session");
            finishButton.setVisibility(View.VISIBLE);
            setPresetsEnabled(false);
        } else if (FocusSessionManager.STATE_COMPLETED.equals(state)) {
            timer.setText("00:00");
            stateLabel.setText("SESSION COMPLETE");
            primaryButton.setText("Start another session");
            finishButton.setVisibility(View.GONE);
            setPresetsEnabled(true);
        } else {
            timer.setText(FocusSessionFormatter.formatRemaining(
                    selectedMinutes * 60_000L
            ));
            stateLabel.setText("READY WHEN YOU ARE");
            primaryButton.setText("Start focus session");
            finishButton.setVisibility(View.GONE);
            setPresetsEnabled(true);
        }
    }

    private void setPresetsEnabled(boolean enabled) {
        for (TextView preset : presetViews) {
            if (preset != null) {
                preset.setEnabled(enabled);
                preset.setAlpha(enabled ? 1f : 0.45f);
            }
        }
    }

    private void refreshPresetStyles() {
        for (int i = 0; i < presetViews.length; i++) {
            TextView view = presetViews[i];
            if (view != null) {
                view.setBackground(background(
                        presets[i] == selectedMinutes ? SURFACE_HIGH : SURFACE,
                        dp(13)
                ));
            }
        }
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(
                "sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL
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
}
