package com.omepikya.commandcenter.launcher;

import android.Manifest;
import android.app.TimePickerDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Editor for a weekly, local-time focus routine. */
public final class FocusScheduleActivity extends AppCompatActivity {

    private static final int NOTIFICATION_PERMISSION_REQUEST = 42029;
    private static final int BG = Color.rgb(11, 13, 17);
    private static final int SURFACE = Color.rgb(23, 27, 35);
    private static final int SURFACE_HIGH = Color.rgb(37, 42, 52);
    private static final int TEXT = Color.rgb(245, 246, 248);
    private static final int MUTED = Color.rgb(157, 164, 176);
    private static final int ACCENT = Color.rgb(178, 197, 255);

    private static final String[] DAY_LABELS = {
            "M", "T", "W", "T", "F", "S", "S"
    };
    private static final int[] PRESETS = {25, 45, 60, 90};

    private final TextView[] dayViews = new TextView[7];
    private final TextView[] durationViews = new TextView[PRESETS.length];

    private int selectedDaysMask;
    private int selectedHour;
    private int selectedMinute;
    private int selectedDuration;
    private TextView timeButton;
    private TextView statusLabel;
    private TextView statusSummary;
    private TextView saveButton;
    private TextView disableButton;
    private boolean pendingSaveAfterNotificationPermission;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        boolean enabled = FocusScheduleManager.isEnabled(this);
        selectedDaysMask = enabled
                ? FocusScheduleManager.getDaysMask(this)
                : 0b0011111;
        selectedHour = FocusScheduleManager.getHour(this);
        selectedMinute = FocusScheduleManager.getMinute(this);
        selectedDuration = FocusScheduleManager.getDurationMinutes(this);
        if (!isPreset(selectedDuration)) selectedDuration = 25;

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildScreen();
        updateScheduleStatus();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(22), dp(24), dp(30));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));

        TextView back = text("‹   OMEPIKYA", 13, ACCENT, true);
        back.setLetterSpacing(0.08f);
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setOnClickListener(v -> finish());
        page.addView(back, new LinearLayout.LayoutParams(-1, dp(34)));

        TextView title = text("Weekly focus", 28, TEXT, true);
        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(34);
        page.addView(title, titleParams);

        TextView subtitle = text(
                "Set the days and local time for a repeating focus block.",
                14, MUTED, false
        );
        subtitle.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams subtitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(7);
        page.addView(subtitle, subtitleParams);

        LinearLayout statusCard = card(page, SURFACE, 20, dp(22));
        statusLabel = text("SCHEDULE OFF", 11, ACCENT, true);
        statusLabel.setLetterSpacing(0.12f);
        statusCard.addView(statusLabel);

        statusSummary = text("Choose your days and time, then save.", 13, MUTED, false);
        LinearLayout.LayoutParams summaryParams =
                new LinearLayout.LayoutParams(-1, -2);
        summaryParams.topMargin = dp(8);
        statusCard.addView(statusSummary, summaryParams);

        addSectionTitle(page, "REPEAT ON");
        LinearLayout days = new LinearLayout(this);
        days.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams daysParams =
                new LinearLayout.LayoutParams(-1, dp(48));
        daysParams.topMargin = dp(12);
        page.addView(days, daysParams);

        for (int i = 0; i < DAY_LABELS.length; i++) {
            final int dayIndex = i;
            TextView day = text(DAY_LABELS[i], 13, TEXT, true);
            day.setGravity(Gravity.CENTER);
            day.setBackground(background(SURFACE, dp(13)));
            LinearLayout.LayoutParams dayParams =
                    new LinearLayout.LayoutParams(0, -1, 1f);
            if (i > 0) dayParams.leftMargin = dp(5);
            days.addView(day, dayParams);
            dayViews[i] = day;
            day.setOnClickListener(v -> {
                selectedDaysMask ^= (1 << dayIndex);
                refreshDayStyles();
            });
        }

        addSectionTitle(page, "START TIME");
        timeButton = text("", 17, TEXT, true);
        timeButton.setGravity(Gravity.CENTER_VERTICAL);
        timeButton.setPadding(dp(16), 0, dp(16), 0);
        timeButton.setBackground(background(SURFACE, dp(14)));
        LinearLayout.LayoutParams timeParams =
                new LinearLayout.LayoutParams(-1, dp(54));
        timeParams.topMargin = dp(12);
        page.addView(timeButton, timeParams);
        timeButton.setOnClickListener(v -> new TimePickerDialog(
                this,
                (picker, hour, minute) -> {
                    selectedHour = hour;
                    selectedMinute = minute;
                    refreshTimeLabel();
                },
                selectedHour,
                selectedMinute,
                android.text.format.DateFormat.is24HourFormat(this)
        ).show());

        addSectionTitle(page, "SESSION LENGTH");
        LinearLayout durations = new LinearLayout(this);
        durations.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams durationParams =
                new LinearLayout.LayoutParams(-1, dp(50));
        durationParams.topMargin = dp(12);
        page.addView(durations, durationParams);

        for (int i = 0; i < PRESETS.length; i++) {
            final int presetIndex = i;
            TextView duration = text(PRESETS[i] + " min", 12, TEXT, true);
            duration.setGravity(Gravity.CENTER);
            duration.setBackground(background(SURFACE, dp(12)));
            LinearLayout.LayoutParams itemParams =
                    new LinearLayout.LayoutParams(0, -1, 1f);
            if (i > 0) itemParams.leftMargin = dp(6);
            durations.addView(duration, itemParams);
            durationViews[i] = duration;
            duration.setOnClickListener(v -> {
                selectedDuration = PRESETS[presetIndex];
                refreshDurationStyles();
            });
        }

        saveButton = text("Save weekly schedule", 15, BG, true);
        saveButton.setGravity(Gravity.CENTER);
        saveButton.setBackground(background(ACCENT, dp(15)));
        LinearLayout.LayoutParams saveParams =
                new LinearLayout.LayoutParams(-1, dp(54));
        saveParams.topMargin = dp(28);
        page.addView(saveButton, saveParams);
        saveButton.setOnClickListener(v -> saveSchedule());

        disableButton = text("Turn schedule off", 13, MUTED, true);
        disableButton.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams disableParams =
                new LinearLayout.LayoutParams(-1, dp(46));
        disableParams.topMargin = dp(6);
        page.addView(disableButton, disableParams);
        disableButton.setOnClickListener(v -> {
            FocusScheduleManager.disable(this);
            Toast.makeText(this, "Weekly focus schedule turned off.", Toast.LENGTH_SHORT).show();
            updateScheduleStatus();
        });

        TextView note = text(
                "The schedule uses your phone's local time and repeats weekly. "
                        + "It starts a timer; it does not block apps. If another focus "
                        + "session is running or paused at that time, that occurrence is skipped. "
                        + "Android may deliver alarms later when exact-alarm access is unavailable.",
                12, MUTED, false
        );
        note.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams noteParams =
                new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = dp(20);
        page.addView(note, noteParams);

        setContentView(scroll);
        refreshDayStyles();
        refreshTimeLabel();
        refreshDurationStyles();
    }

    private LinearLayout card(LinearLayout parent, int color, int radius, int padding) {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(padding, padding, padding, padding);
        view.setBackground(background(color, dp(radius)));
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(24);
        parent.addView(view, params);
        return view;
    }

    private void addSectionTitle(LinearLayout parent, String title) {
        TextView label = text(title, 11, MUTED, true);
        label.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(28);
        parent.addView(label, params);
    }

    private void saveSchedule() {
        if (!FocusScheduleCalculator.isValid(
                selectedDaysMask, selectedHour, selectedMinute, selectedDuration)) {
            Toast.makeText(
                    this,
                    "Choose at least one day for your weekly schedule.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            pendingSaveAfterNotificationPermission = true;
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    NOTIFICATION_PERMISSION_REQUEST
            );
            return;
        }

        persistSchedule(true);
    }

    private void persistSchedule(boolean notificationsAllowed) {
        boolean saved = FocusScheduleManager.save(
                this,
                selectedDaysMask,
                selectedHour,
                selectedMinute,
                selectedDuration
        );
        if (!saved) {
            Toast.makeText(this, "Couldn't save the weekly schedule.", Toast.LENGTH_SHORT).show();
            return;
        }

        Toast.makeText(
                this,
                notificationsAllowed
                        ? "Weekly focus schedule saved."
                        : "Schedule saved. Completion notifications may be hidden by Android.",
                Toast.LENGTH_LONG
        ).show();
        updateScheduleStatus();
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @androidx.annotation.NonNull String[] permissions,
            @androidx.annotation.NonNull int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != NOTIFICATION_PERMISSION_REQUEST
                || !pendingSaveAfterNotificationPermission) {
            return;
        }

        pendingSaveAfterNotificationPermission = false;
        boolean granted = grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        persistSchedule(granted);
    }

    private void updateScheduleStatus() {
        boolean enabled = FocusScheduleManager.isEnabled(this);
        statusLabel.setText(enabled ? "✓  WEEKLY SCHEDULE ON" : "SCHEDULE OFF");
        statusSummary.setText(enabled
                ? describeDays(FocusScheduleManager.getDaysMask(this))
                        + " · " + formatTime(
                                FocusScheduleManager.getHour(this),
                                FocusScheduleManager.getMinute(this))
                        + " · " + FocusScheduleManager.getDurationMinutes(this) + " minutes"
                : "Choose your days and time, then save.");
        disableButton.setVisibility(enabled ? View.VISIBLE : View.GONE);
    }

    private void refreshDayStyles() {
        for (int i = 0; i < dayViews.length; i++) {
            boolean selected = (selectedDaysMask & (1 << i)) != 0;
            dayViews[i].setTextColor(selected ? BG : TEXT);
            dayViews[i].setBackground(background(
                    selected ? ACCENT : SURFACE,
                    dp(13)
            ));
            dayViews[i].setContentDescription(
                    dayName(i) + (selected ? ", selected" : ", not selected")
            );
        }
    }

    private void refreshTimeLabel() {
        timeButton.setText(formatTime(selectedHour, selectedMinute) + "   ✎");
    }

    private void refreshDurationStyles() {
        for (int i = 0; i < durationViews.length; i++) {
            boolean selected = PRESETS[i] == selectedDuration;
            durationViews[i].setTextColor(selected ? BG : TEXT);
            durationViews[i].setBackground(background(
                    selected ? ACCENT : SURFACE,
                    dp(12)
            ));
        }
    }

    private String describeDays(int mask) {
        String[] names = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            if ((mask & (1 << i)) == 0) continue;
            if (result.length() > 0) result.append(", ");
            result.append(names[i]);
        }
        return result.toString();
    }

    private String dayName(int index) {
        String[] names = {
                "Monday", "Tuesday", "Wednesday", "Thursday",
                "Friday", "Saturday", "Sunday"
        };
        return names[index];
    }

    private String formatTime(int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        DateFormat formatter = DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault());
        return formatter.format(new Date(calendar.getTimeInMillis()));
    }

    private boolean isPreset(int minutes) {
        for (int preset : PRESETS) {
            if (preset == minutes) return true;
        }
        return false;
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
