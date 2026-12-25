package com.omepikya.commandcenter;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.view.accessibility.AccessibilityManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** App picker and explicit setup for the optional Focus Accessibility Service. */
public class DistractionControlActivity extends Activity {
    private static final String PREFS = "omepikya_focus";
    private static final int BG = 0xFFF5F6FA;
    private static final int INK = 0xFF172642;
    private static final int MUTED = 0xFF78849A;
    private static final int ACCENT = 0xFF5268E8;
    private static final int LINE = 0xFFE4E8F0;
    private LinearLayout appList;
    private TextView status;
    private TextView selectionCount;
    private final List<ResolveInfo> apps = new ArrayList<>();
    private final Set<String> homePackages = new HashSet<>();
    private Set<String> selected = new HashSet<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        selected.addAll(getSharedPreferences(PREFS, MODE_PRIVATE)
                .getStringSet("blocked_apps", Collections.emptySet()));
        loadApps();
        buildUi();
    }

    @Override protected void onResume() {
        super.onResume();
        if (status != null) renderStatus();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        home.addCategory(Intent.CATEGORY_DEFAULT);
        for (ResolveInfo info : pm.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)) {
            if (info.activityInfo != null) homePackages.add(info.activityInfo.packageName);
        }

        Intent launcher = new Intent(Intent.ACTION_MAIN, null);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo info : pm.queryIntentActivities(launcher, 0)) {
            if (info.activityInfo == null) continue;
            String pkg = info.activityInfo.packageName;
            if (getPackageName().equals(pkg) || isProtected(pkg, info)) continue;
            apps.add(info);
        }
        Collections.sort(apps, (a, b) -> a.loadLabel(pm).toString()
                .compareToIgnoreCase(b.loadLabel(pm).toString()));
    }

    private boolean isProtected(String pkg, ResolveInfo info) {
        if (homePackages.contains(pkg)) return true;
        String p = pkg.toLowerCase(Locale.ROOT);
        if (p.equals("com.android.settings") || p.equals("com.android.systemui")
                || p.equals("com.android.phone") || p.equals("com.android.server.telecom")
                || p.equals("com.android.dialer") || p.equals("com.google.android.dialer")
                || p.equals("com.android.permissioncontroller")
                || p.equals("com.google.android.permissioncontroller")
                || p.equals("com.android.packageinstaller")
                || p.equals("com.google.android.packageinstaller")) return true;
        String label = info.loadLabel(getPackageManager()).toString().toLowerCase(Locale.ROOT);
        return label.equals("settings") || label.equals("phone") || label.equals("emergency");
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(18), dp(20), dp(28));
        scroll.addView(page);
        setContentView(scroll);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text("‹", 32, INK, Typeface.NORMAL);
        back.setGravity(Gravity.CENTER);
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        back.setOnClickListener(v -> finish());
        header.addView(text("DISTRACTION CONTROL", 11, INK, Typeface.BOLD),
                new LinearLayout.LayoutParams(0, -2, 1));
        page.addView(header);

        page.addView(text("Choose what can wait.", 27, INK, Typeface.BOLD), margins(24, 0));
        page.addView(text("Selected apps are paused only while an active Omepikya Focus timer is running.", 12, MUTED, Typeface.NORMAL), margins(7, 0));

        LinearLayout setup = card();
        setup.addView(text("FOCUS ACCESS", 9, ACCENT, Typeface.BOLD));
        status = text("", 13, INK, Typeface.BOLD);
        setup.addView(status, margins(7, 0));
        setup.addView(text("Android requires you to enable this optional service yourself. Omepikya reads only the foreground app package name; it does not inspect screen text, messages, passwords, or typed content.", 11, MUTED, Typeface.NORMAL), margins(6, 0));
        android.widget.Button settings = button("Open Accessibility settings", ACCENT, Color.WHITE);
        setup.addView(settings, margins(14, 0));
        settings.setOnClickListener(v -> {
            try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
            catch (Exception e) { Toast.makeText(this, "Accessibility settings are unavailable.", Toast.LENGTH_LONG).show(); }
        });
        page.addView(setup, margins(20, 0));

        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text("APPS TO PAUSE", 10, MUTED, Typeface.BOLD),
                new LinearLayout.LayoutParams(0, -2, 1));
        selectionCount = text("", 10, ACCENT, Typeface.BOLD);
        heading.addView(selectionCount);
        page.addView(heading, margins(24, 10));

        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        page.addView(appList);
        renderApps();

        page.addView(text("Core settings, the phone dialer, Android system UI, and your chosen home launchers stay available for safety.", 10, MUTED, Typeface.NORMAL), margins(14, 0));
    }

    private void renderStatus() {
        boolean enabled = isServiceEnabled();
        status.setText(enabled
                ? "Enabled · app limits will apply during active focus sessions"
                : "Not enabled · app limits are currently inactive");
        status.setTextColor(enabled ? 0xFF25835A : 0xFF9A6500);
    }

    private boolean isServiceEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        String expected = new ComponentName(this, FocusAccessService.class).flattenToString();
        for (String item : enabled.split(":")) {
            if (expected.equalsIgnoreCase(item)) return true;
        }
        return false;
    }

    private void renderApps() {
        appList.removeAllViews();
        PackageManager pm = getPackageManager();
        selectionCount.setText(selected.size() + " selected");
        if (apps.isEmpty()) {
            appList.addView(text("No compatible launchable apps found.", 12, MUTED, Typeface.NORMAL));
            return;
        }
        for (ResolveInfo info : apps) {
            String pkg = info.activityInfo.packageName;
            String label = info.loadLabel(pm).toString();
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(9), dp(12), dp(9));
            row.setBackground(shape(Color.WHITE, LINE, 15));

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(info.loadIcon(pm));
            row.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));

            CheckBox check = new CheckBox(this);
            check.setText(label);
            check.setTextSize(13);
            check.setTextColor(INK);
            check.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            check.setPadding(dp(10), 0, 0, 0);
            check.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));
            check.setChecked(selected.contains(pkg));
            row.addView(check, new LinearLayout.LayoutParams(0, -2, 1));
            check.setOnCheckedChangeListener((button, checked) -> {
                if (checked) selected.add(pkg); else selected.remove(pkg);
                saveSelection();
                selectionCount.setText(selected.size() + " selected");
            });
            row.setOnClickListener(v -> check.setChecked(!check.isChecked()));
            appList.addView(row, margins(0, 6));
        }
    }

    private void saveSelection() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putStringSet("blocked_apps", new HashSet<>(selected)).apply();
    }

    private LinearLayout card() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16), dp(15), dp(16), dp(15));
        v.setBackground(shape(Color.WHITE, LINE, 19));
        return v;
    }

    private GradientDrawable shape(int color, int border, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        bg.setStroke(dp(1), border);
        return bg;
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

    private android.widget.Button button(String value, int bg, int fg) {
        android.widget.Button b = new android.widget.Button(this);
        b.setText(value);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setMinHeight(dp(48));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(bg);
        shape.setCornerRadius(dp(14));
        b.setBackground(shape);
        return b;
    }

    private LinearLayout.LayoutParams margins(int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        p.bottomMargin = dp(bottom);
        return p;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
