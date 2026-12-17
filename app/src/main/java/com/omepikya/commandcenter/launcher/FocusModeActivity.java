package com.omepikya.commandcenter.launcher;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** User-controlled Android interruption profiles backed by NotificationManager. */
public final class FocusModeActivity extends AppCompatActivity {

    private static final int BG = Color.rgb(11, 13, 17);
    private static final int SURFACE = Color.rgb(23, 27, 35);
    private static final int SURFACE_HIGH = Color.rgb(37, 42, 52);
    private static final int TEXT = Color.rgb(243, 244, 248);
    private static final int MUTED = Color.rgb(160, 166, 179);
    private static final int ACCENT = Color.rgb(184, 199, 255);
    private static final String PREFS = "omepikya_focus_modes";
    private static final String KEY_ACTIVE = "active_mode";
    private static final String KEY_PREVIOUS_FILTER = "previous_filter";
    private static final String KEY_PENDING_MODE = "pending_mode";

    private TextView statusTitle;
    private TextView statusDescription;
    private TextView accessButton;
    private TextView turnOffButton;
    private LinearLayout modeCards;

    private final Mode[] modes = {
            new Mode(
                    "dnd",
                    "Do Not Disturb",
                    "Silence calls, alerts and other interruptions.",
                    "◐",
                    NotificationManager.INTERRUPTION_FILTER_NONE
            ),
            new Mode(
                    "sleep",
                    "Sleep",
                    "Allow alarms while silencing other interruptions.",
                    "☾",
                    NotificationManager.INTERRUPTION_FILTER_ALARMS
            ),
            new Mode(
                    "reduce",
                    "Reduce Interruptions",
                    "Allow only priority interruptions configured in Android.",
                    "◇",
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
            ),
            new Mode(
                    "work",
                    "Work",
                    "Keep priority interruptions while you focus on work.",
                    "▣",
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
            ),
            new Mode(
                    "personal",
                    "Personal time",
                    "Keep only priority interruptions during your personal reset.",
                    "♡",
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
            )
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildScreen();
        refreshScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        FocusModeController.applyPendingIfGranted(this);
        applyPendingModeIfGranted();
        refreshScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(20), dp(22), dp(30));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));

        TextView back = text("‹   OMEPIKYA", 13, ACCENT, true);
        back.setLetterSpacing(0.08f);
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setOnClickListener(v -> finish());
        page.addView(back, new LinearLayout.LayoutParams(-1, dp(34)));

        TextView title = text("Focus modes", 28, TEXT, true);
        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(30);
        page.addView(title, titleParams);

        TextView subtitle = text(
                "Choose how much your phone interrupts you.",
                13, MUTED, false
        );
        LinearLayout.LayoutParams subtitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(6);
        page.addView(subtitle, subtitleParams);

        LinearLayout statusCard = new LinearLayout(this);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        statusCard.setBackground(background(SURFACE, dp(17)));
        LinearLayout.LayoutParams statusParams =
                new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = dp(22);
        page.addView(statusCard, statusParams);

        TextView smallLabel = text("CURRENT SETTING", 10, ACCENT, true);
        smallLabel.setLetterSpacing(0.12f);
        statusCard.addView(smallLabel);

        statusTitle = text("No focus mode active", 17, TEXT, true);
        LinearLayout.LayoutParams statusTitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        statusTitleParams.topMargin = dp(8);
        statusCard.addView(statusTitle, statusTitleParams);

        statusDescription = text("", 12, MUTED, false);
        LinearLayout.LayoutParams statusDescriptionParams =
                new LinearLayout.LayoutParams(-1, -2);
        statusDescriptionParams.topMargin = dp(5);
        statusCard.addView(statusDescription, statusDescriptionParams);

        accessButton = text("Allow notification control  →", 13, BG, true);
        accessButton.setGravity(Gravity.CENTER);
        accessButton.setBackground(background(ACCENT, dp(12)));
        LinearLayout.LayoutParams accessParams =
                new LinearLayout.LayoutParams(-1, dp(44));
        accessParams.topMargin = dp(14);
        statusCard.addView(accessButton, accessParams);
        accessButton.setOnClickListener(v -> openPolicyAccessSettings());

        turnOffButton = text("Turn off focus mode", 13, TEXT, true);
        turnOffButton.setGravity(Gravity.CENTER);
        turnOffButton.setBackground(background(SURFACE_HIGH, dp(12)));
        LinearLayout.LayoutParams offParams =
                new LinearLayout.LayoutParams(-1, dp(44));
        offParams.topMargin = dp(8);
        statusCard.addView(turnOffButton, offParams);
        turnOffButton.setOnClickListener(v -> deactivateMode());

        TextView modesLabel = text("YOUR MODES", 11, MUTED, true);
        modesLabel.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams modesLabelParams =
                new LinearLayout.LayoutParams(-1, -2);
        modesLabelParams.topMargin = dp(28);
        page.addView(modesLabel, modesLabelParams);

        modeCards = new LinearLayout(this);
        modeCards.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cardsParams =
                new LinearLayout.LayoutParams(-1, -2);
        cardsParams.topMargin = dp(10);
        page.addView(modeCards, cardsParams);

        for (Mode mode : modes) {
            addModeCard(mode);
        }

        TextView timerLabel = text("FOCUS TOOLS", 11, MUTED, true);
        timerLabel.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams toolsLabelParams =
                new LinearLayout.LayoutParams(-1, -2);
        toolsLabelParams.topMargin = dp(28);
        page.addView(timerLabel, toolsLabelParams);

        addToolCard(
                page,
                "Focus timer",
                "25, 45, 60 or 90-minute sessions",
                () -> startActivity(new Intent(this, FocusSessionActivity.class))
        );
        addToolCard(
                page,
                "Weekly schedule",
                "Repeat a focus session on selected days",
                () -> startActivity(new Intent(this, FocusScheduleActivity.class))
        );

        TextView note = text(
                "These modes control Android's Do Not Disturb filter. "
                        + "They do not block apps or mute a specific person inside every app. "
                        + "Set priority callers and exceptions in Android's Do Not Disturb settings.",
                12, MUTED, false
        );
        note.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams noteParams =
                new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = dp(20);
        page.addView(note, noteParams);

        setContentView(scroll);
    }

    private void addModeCard(Mode mode) {
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        card.setBackground(background(SURFACE, dp(15)));

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(-1, dp(78));
        cardParams.bottomMargin = dp(8);
        modeCards.addView(card, cardParams);

        TextView icon = text(mode.icon, 22, ACCENT, true);
        icon.setGravity(Gravity.CENTER);
        card.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(46)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams =
                new LinearLayout.LayoutParams(0, -2, 1f);
        labelsParams.leftMargin = dp(10);
        card.addView(labels, labelsParams);

        labels.addView(text(mode.title, 14, TEXT, true));
        TextView detail = text(mode.description, 11, MUTED, false);
        detail.setMaxLines(2);
        LinearLayout.LayoutParams detailParams =
                new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(3);
        labels.addView(detail, detailParams);

        TextView state = text("SET", 11, ACCENT, true);
        state.setGravity(Gravity.CENTER);
        state.setPadding(dp(10), 0, dp(10), 0);
        state.setBackground(background(SURFACE_HIGH, dp(10)));
        card.addView(state, new LinearLayout.LayoutParams(dp(62), dp(36)));

        card.setOnClickListener(v -> activateMode(mode.id));
        card.setContentDescription(mode.title + ". " + mode.description);
        card.setTag(state);
    }

    private void addToolCard(
            LinearLayout parent,
            String title,
            String description,
            Runnable action
    ) {
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(15), dp(12), dp(15), dp(12));
        card.setBackground(background(SURFACE, dp(14)));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, dp(66));
        params.topMargin = dp(8);
        parent.addView(card, params);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        card.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));
        labels.addView(text(title, 14, TEXT, true));
        TextView detail = text(description, 11, MUTED, false);
        LinearLayout.LayoutParams detailParams =
                new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(3);
        labels.addView(detail, detailParams);
        card.addView(text("→", 20, ACCENT, true));
        card.setOnClickListener(v -> action.run());
    }

    private void activateMode(String modeId) {
        Mode mode = findMode(modeId);
        if (mode == null) return;

        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null) {
            Toast.makeText(this, "Do Not Disturb controls are unavailable.", Toast.LENGTH_LONG).show();
            return;
        }

        if (!manager.isNotificationPolicyAccessGranted()) {
            getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_PENDING_MODE, modeId)
                    .apply();
            openPolicyAccessSettings();
            return;
        }

        SharedPreferences preferences = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String currentlySelected = preferences.getString(KEY_ACTIVE, "");
        if (currentlySelected.isEmpty()) {
            preferences.edit()
                    .putInt(KEY_PREVIOUS_FILTER, manager.getCurrentInterruptionFilter())
                    .apply();
        }

        try {
            manager.setInterruptionFilter(mode.interruptionFilter);
            preferences.edit()
                    .putString(KEY_ACTIVE, mode.id)
                    .remove(KEY_PENDING_MODE)
                    .apply();
            refreshScreen();
            Toast.makeText(this, mode.title + " enabled.", Toast.LENGTH_SHORT).show();
        } catch (SecurityException denied) {
            Toast.makeText(
                    this,
                    "Android did not allow the Do Not Disturb change.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void deactivateMode() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        SharedPreferences preferences = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (manager == null || !manager.isNotificationPolicyAccessGranted()) {
            openPolicyAccessSettings();
            return;
        }

        int previous = preferences.getInt(
                KEY_PREVIOUS_FILTER,
                NotificationManager.INTERRUPTION_FILTER_ALL
        );
        try {
            manager.setInterruptionFilter(previous);
            preferences.edit()
                    .remove(KEY_ACTIVE)
                    .remove(KEY_PENDING_MODE)
                    .apply();
            refreshScreen();
            Toast.makeText(this, "Previous notification setting restored.", Toast.LENGTH_SHORT).show();
        } catch (SecurityException denied) {
            Toast.makeText(this, "Android did not allow this change.", Toast.LENGTH_LONG).show();
        }
    }

    private void openPolicyAccessSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Open Android Settings → Special app access → Do Not Disturb access.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void applyPendingModeIfGranted() {
        SharedPreferences preferences = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String pending = preferences.getString(KEY_PENDING_MODE, "");
        if (pending.isEmpty()) return;

        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null || !manager.isNotificationPolicyAccessGranted()) return;

        preferences.edit().remove(KEY_PENDING_MODE).apply();
        activateMode(pending);
    }

    private void refreshScreen() {
        if (statusTitle == null) return;
        NotificationManager manager = getSystemService(NotificationManager.class);
        boolean hasAccess = manager != null && manager.isNotificationPolicyAccessGranted();

        String active = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ACTIVE, "");
        Mode mode = findMode(active);
        int currentFilter = manager == null
                ? NotificationManager.INTERRUPTION_FILTER_UNKNOWN
                : manager.getCurrentInterruptionFilter();
        if (mode != null && hasAccess) {
            boolean filterStillMatches = currentFilter == mode.interruptionFilter;
            statusTitle.setText(filterStillMatches
                    ? mode.title + " is on"
                    : mode.title + " was changed in Android");
            statusDescription.setText(filterStillMatches
                    ? "Android interruption filter: " + filterLabel(currentFilter)
                    : "Current Android setting: " + filterLabel(currentFilter)
                            + ". Turn off to restore the setting saved before this mode.");
        } else if (!hasAccess) {
            statusTitle.setText("Notification access needed");
            statusDescription.setText("Grant Do Not Disturb access to activate these phone-level modes.");
        } else {
            statusTitle.setText("No Omepikya mode active");
            statusDescription.setText("Your current Android setting: " + filterLabel(manager.getCurrentInterruptionFilter()));
        }

        accessButton.setVisibility(hasAccess ? View.GONE : View.VISIBLE);
        turnOffButton.setVisibility(mode != null && hasAccess ? View.VISIBLE : View.GONE);

        for (int i = 0; i < modeCards.getChildCount(); i++) {
            View card = modeCards.getChildAt(i);
            if (!(card instanceof LinearLayout)) continue;
            Mode rowMode = modes[i];
            View stateView = (View) card.getTag();
            if (stateView instanceof TextView) {
                TextView state = (TextView) stateView;
                boolean selected = rowMode.id.equals(active) && hasAccess;
                state.setText(selected ? "ON" : "SET");
                state.setTextColor(selected ? BG : ACCENT);
                state.setBackground(background(selected ? ACCENT : SURFACE_HIGH, dp(10)));
            }
        }
    }

    private String filterLabel(int filter) {
        if (filter == NotificationManager.INTERRUPTION_FILTER_NONE) return "Total silence";
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALARMS) return "Alarms only";
        if (filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) return "Priority only";
        if (filter == NotificationManager.INTERRUPTION_FILTER_ALL) return "All interruptions";
        return "Custom Android setting";
    }

    private Mode findMode(String id) {
        if (id == null || id.isEmpty()) return null;
        for (Mode mode : modes) {
            if (mode.id.equals(id)) return mode;
        }
        return null;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(
                Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL)
        );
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

    private static final class Mode {
        final String id;
        final String title;
        final String description;
        final String icon;
        final int interruptionFilter;

        Mode(String id, String title, String description, String icon, int interruptionFilter) {
            this.id = id;
            this.title = title;
            this.description = description;
            this.icon = icon;
            this.interruptionFilter = interruptionFilter;
        }
    }
}
