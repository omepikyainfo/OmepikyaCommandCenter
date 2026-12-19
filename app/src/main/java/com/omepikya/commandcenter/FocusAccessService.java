package com.omepikya.commandcenter;

import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.Set;

/**
 * Opt-in distraction guard. It only checks the foreground package name.
 * It does not retrieve window content, text, passwords, or user input.
 */
public class FocusAccessService extends AccessibilityService {
    private static final String PREFS = "omepikya_focus";
    private static final int INK = 0xFF172642;
    private static final int MUTED = 0xFF78849A;
    private static final int ACCENT = 0xFF5268E8;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager windowManager;
    private View blockerView;
    private String blockedPackage;

    private final Runnable expiryCheck = new Runnable() {
        @Override public void run() {
            if (!isFocusSessionActive()) {
                removeBlocker();
                return;
            }
            if (blockerView != null) handler.postDelayed(this, 1000L);
        }
    };

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence packageName = event.getPackageName();
        if (packageName == null) return;
        String current = packageName.toString();
        if (getPackageName().equals(current)) { removeBlocker(); return; }

        if (!isFocusSessionActive()) {
            removeBlocker();
            return;
        }
        Set<String> blocked = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getStringSet("blocked_apps", Collections.emptySet());
        if (blocked != null && blocked.contains(current)) {
            showBlocker(current);
        } else {
            removeBlocker();
        }
    }

    private boolean isFocusSessionActive() {
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        boolean running = prefs.getBoolean("running", false);
        long endAt = prefs.getLong("end_at", 0L);
        return running && endAt > System.currentTimeMillis();
    }

    private void showBlocker(String packageName) {
        if (blockerView != null && packageName.equals(blockedPackage)) return;
        removeBlocker();
        blockedPackage = packageName;
        if (windowManager == null) windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        LinearLayout backdrop = new LinearLayout(this);
        backdrop.setOrientation(LinearLayout.VERTICAL);
        backdrop.setGravity(Gravity.CENTER);
        backdrop.setPadding(dp(28), dp(28), dp(28), dp(28));
        backdrop.setBackgroundColor(0xF5F5F6FA);
        backdrop.setClickable(true);
        backdrop.setFocusable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(22));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(dp(24));
        cardBg.setStroke(dp(1), 0xFFE4E8F0);
        card.setBackground(cardBg);

        TextView symbol = label("✦", 26, ACCENT, Typeface.BOLD);
        symbol.setGravity(Gravity.CENTER);
        card.addView(symbol, new LinearLayout.LayoutParams(-1, dp(38)));

        TextView heading = label("This app can wait.", 25, INK, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);
        card.addView(heading, top(10));

        String appLabel = packageName;
        try {
            android.content.pm.ApplicationInfo info = getPackageManager().getApplicationInfo(packageName, 0);
            appLabel = getPackageManager().getApplicationLabel(info).toString();
        } catch (Exception ignored) { }
        TextView detail = label(appLabel + " is paused while your focus session is running.", 13, MUTED, Typeface.NORMAL);
        detail.setGravity(Gravity.CENTER);
        detail.setLineSpacing(dp(2), 1.05f);
        card.addView(detail, top(10));

        Button home = actionButton("Return to home", ACCENT, Color.WHITE);
        card.addView(home, top(22));
        home.setOnClickListener(v -> {
            removeBlocker();
            performGlobalAction(GLOBAL_ACTION_HOME);
        });

        Button pause = actionButton("Pause focus session", 0xFFF0F2F7, INK);
        card.addView(pause, top(8));
        pause.setOnClickListener(v -> {
            pauseFocusSession();
            removeBlocker();
            performGlobalAction(GLOBAL_ACTION_HOME);
            Toast.makeText(this, "Focus session paused.", Toast.LENGTH_SHORT).show();
        });

        TextView note = label("Only apps you selected are paused. You can stop or change this at any time.", 10, MUTED, Typeface.NORMAL);
        note.setGravity(Gravity.CENTER);
        card.addView(note, top(14));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        backdrop.addView(card, cardParams);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.CENTER;
        try {
            windowManager.addView(backdrop, params);
            blockerView = backdrop;
            handler.removeCallbacks(expiryCheck);
            handler.postDelayed(expiryCheck, 1000L);
        } catch (RuntimeException exception) {
            blockerView = null;
            blockedPackage = null;
        }
    }

    private void pauseFocusSession() {
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        long endAt = prefs.getLong("end_at", 0L);
        long remaining = Math.max(0L, endAt - System.currentTimeMillis());
        long sessionId = prefs.getLong("session_id", 0L);
        FocusSessionAlarms.cancel(this, sessionId);
        FocusNotificationSilencer.restore(this, sessionId);
        prefs.edit().putBoolean("running", false).putLong("remaining", remaining)
                .putLong("end_at", 0L).apply();
    }

    private void removeBlocker() {
        handler.removeCallbacks(expiryCheck);
        if (blockerView != null && windowManager != null) {
            try { windowManager.removeView(blockerView); } catch (RuntimeException ignored) { }
        }
        blockerView = null;
        blockedPackage = null;
    }

    @Override public void onInterrupt() {
        removeBlocker();
    }

    @Override public void onDestroy() {
        removeBlocker();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private TextView label(String value, float size, int color, int style) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(Typeface.DEFAULT, style);
        return text;
    }

    private Button actionButton(String value, int bg, int fg) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(13);
        button.setTextColor(fg);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setMinHeight(dp(48));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(bg);
        shape.setCornerRadius(dp(14));
        button.setBackground(shape);
        return button;
    }

    private LinearLayout.LayoutParams top(int margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(margin);
        return p;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
