package com.omepikya.commandcenter;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.text.Editable;
import android.text.TextWatcher;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;

/**
 * Optional minimalist Android home screen. The user explicitly chooses it
 * in Android's Home app picker; it never silently replaces the system launcher.
 */
public class HomeActivity extends Activity {
    private static final int BG = 0xFFF5F6FA;
    private static final int INK = 0xFF172642;
    private static final int MUTED = 0xFF78849A;
    private static final int ACCENT = 0xFF5268E8;
    private static final int LINE = 0xFFE4E8F0;
    private final List<ResolveInfo> allApps = new ArrayList<>();
    private LinearLayout appList;
    private LinearLayout pinnedList;
    private final Set<String> pinnedPackages = new HashSet<>();
    private EditText search;
    private PackageManager packageManager;
    private TextView dateText;
    private TextView clockText;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            updateClock();
            clockHandler.postDelayed(this, 30_000L);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        packageManager = getPackageManager();
        pinnedPackages.addAll(getSharedPreferences("omepikya_home", MODE_PRIVATE)
                .getStringSet("pinned_apps", Collections.emptySet()));
        loadApps();
        buildUi();
    }

    @Override protected void onResume() {
        super.onResume();
        updateClock();
        clockHandler.removeCallbacks(clockTick);
        clockHandler.post(clockTick);
        if (appList != null) renderApps(search == null ? "" : search.getText().toString());
    }

    @Override protected void onPause() {
        clockHandler.removeCallbacks(clockTick);
        super.onPause();
    }

    private void updateClock() {
        Date now = new Date();
        if (dateText != null) {
            dateText.setText(new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
                    .format(now).toUpperCase(Locale.getDefault()));
        }
        if (clockText != null) {
            String pattern = DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm";
            clockText.setText(new SimpleDateFormat(pattern, Locale.getDefault()).format(now));
        }
    }

    private void loadApps() {
        Intent query = new Intent(Intent.ACTION_MAIN, null);
        query.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = packageManager.queryIntentActivities(query, 0);
        allApps.clear();
        for (ResolveInfo info : found) {
            if (info.activityInfo == null || getPackageName().equals(info.activityInfo.packageName)) continue;
            allApps.add(info);
        }
        Collections.sort(allApps, (a,b) -> a.loadLabel(packageManager).toString()
                .compareToIgnoreCase(b.loadLabel(packageManager).toString()));
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(28), dp(22), dp(30));
        scroll.addView(page);
        setContentView(scroll);

        dateText = text("", 10, MUTED, Typeface.BOLD);
        dateText.setLetterSpacing(.13f);
        page.addView(dateText);
        clockText = text("", 48, INK, Typeface.BOLD);
        page.addView(clockText, params(5, 0));
        updateClock();
        page.addView(text("A little less scrolling. A little more living.", 12, MUTED, Typeface.NORMAL), params(2, 0));

        LinearLayout setup = card();
        setup.addView(text("OPTIONAL HOME SCREEN", 9, ACCENT, Typeface.BOLD));
        setup.addView(text("Make Omepikya your home.", 15, INK, Typeface.BOLD), params(5, 0));
        setup.addView(text("Choose it as your Android Home app to see this quiet screen whenever you press Home. You can switch back in Android Settings.", 11, MUTED, Typeface.NORMAL), params(4, 0));
        Button setHome = new Button(this);
        setHome.setText("Set as default Home app");
        setHome.setAllCaps(false);
        setHome.setTextSize(12);
        setHome.setTextColor(Color.WHITE);
        setHome.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        setHome.setMinHeight(dp(46));
        GradientDrawable setHomeShape = shape(ACCENT, 0x00FFFFFF, 13);
        setHome.setBackground(setHomeShape);
        setup.addView(setHome, params(12, 0));
        setHome.setOnClickListener(v -> requestHomeRole());
        page.addView(setup, params(18, 0));


        LinearLayout focus = card();
        focus.setOrientation(LinearLayout.HORIZONTAL);
        focus.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout focusCopy = new LinearLayout(this);
        focusCopy.setOrientation(LinearLayout.VERTICAL);
        focusCopy.addView(text("FOCUS MODE", 9, ACCENT, Typeface.BOLD));
        focusCopy.addView(text("Make time for what matters", 15, INK, Typeface.BOLD), params(5, 0));
        focusCopy.addView(text("Start a quiet session", 11, MUTED, Typeface.NORMAL), params(3, 0));
        focus.addView(focusCopy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = text("→", 24, ACCENT, Typeface.BOLD);
        focus.addView(arrow);
        focus.setOnClickListener(v -> startActivity(new Intent(this, FocusActivity.class)));
        page.addView(focus, params(24, 0));
        LinearLayout insights = card();
        insights.setOrientation(LinearLayout.HORIZONTAL);
        insights.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout insightCopy = new LinearLayout(this);
        insightCopy.setOrientation(LinearLayout.VERTICAL);
        insightCopy.addView(text("YOUR DIGITAL DAY", 9, ACCENT, Typeface.BOLD));
        insightCopy.addView(text("Screen time & focus insights", 14, INK, Typeface.BOLD), params(5, 0));
        insightCopy.addView(text("See where your time goes", 11, MUTED, Typeface.NORMAL), params(3, 0));
        insights.addView(insightCopy, new LinearLayout.LayoutParams(0, -2, 1));
        insights.addView(text("→", 24, ACCENT, Typeface.BOLD));
        insights.setOnClickListener(v -> startActivity(new Intent(this, InsightsActivity.class)));
        page.addView(insights, params(10, 0));
        LinearLayout assistant = card();
        assistant.setOrientation(LinearLayout.HORIZONTAL);
        assistant.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout assistantCopy = new LinearLayout(this);
        assistantCopy.setOrientation(LinearLayout.VERTICAL);
        assistantCopy.addView(text("OMEPIKYA ASSISTANT", 9, ACCENT, Typeface.BOLD));
        assistantCopy.addView(text("Commands, plans & automations", 14, INK, Typeface.BOLD), params(5, 0));
        assistantCopy.addView(text("Open your command center", 11, MUTED, Typeface.NORMAL), params(3, 0));
        assistant.addView(assistantCopy, new LinearLayout.LayoutParams(0, -2, 1));
        assistant.addView(text("↗", 22, ACCENT, Typeface.BOLD));
        assistant.setOnClickListener(v -> startActivity(new Intent(this, MainActivity.class)));
        page.addView(assistant, params(10, 0));



        page.addView(text("YOUR APPS", 10, MUTED, Typeface.BOLD), params(28, 10));
        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setTextColor(INK);
        search.setHintTextColor(0xFF9AA5B6);
        search.setHint("Search apps");
        search.setPadding(dp(15), dp(11), dp(15), dp(11));
        search.setBackground(shape(Color.WHITE, LINE, 15));
        page.addView(search, params(0, 12));

        page.addView(text("PINNED", 10, MUTED, Typeface.BOLD), params(4, 8));
        pinnedList = new LinearLayout(this);
        pinnedList.setOrientation(LinearLayout.VERTICAL);
        page.addView(pinnedList, params(0, 12));

        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        page.addView(appList);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int st,int count,int after) {}
            @Override public void onTextChanged(CharSequence s,int st,int before,int count) { renderApps(s.toString()); }
            @Override public void afterTextChanged(Editable e) {}
        });
        renderApps("");
        TextView footer = text("Long press an app icon on your device's normal launcher to manage it. Omepikya Home is optional.", 10, MUTED, Typeface.NORMAL);
        footer.setGravity(Gravity.CENTER);
        page.addView(footer, params(24, 0));
    }


    private void requestHomeRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager roleManager = (RoleManager) getSystemService(ROLE_SERVICE);
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
                    android.widget.Toast.makeText(this, "Omepikya is already your Home app.", android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    startActivityForResult(
                            roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME), 4170);
                    return;
                } catch (RuntimeException ignored) { }
            }
        }
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (RuntimeException exception) {
            android.widget.Toast.makeText(this,
                    "Open Android Settings and choose Omepikya under Default apps > Home app.",
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void renderApps(String filter) {
        if (appList == null) return;
        appList.removeAllViews();
        pinnedList.removeAllViews();
        String q = filter == null ? "" : filter.trim().toLowerCase(Locale.getDefault());
        int pinnedShown = 0;
        Set<String> renderedPinned = new HashSet<>();
        for (ResolveInfo info : allApps) {
            String pkg = info.activityInfo.packageName;
            if (!pinnedPackages.contains(pkg) || !renderedPinned.add(pkg)) continue;
            String label = info.loadLabel(packageManager).toString();
            if (!label.toLowerCase(Locale.getDefault()).contains(q)) continue;
            addAppRow(pinnedList, info, label, true);
            pinnedShown++;
        }
        if (pinnedShown == 0) {
            TextView emptyPinned = text("Long-press any app below to pin it here.", 10, MUTED, Typeface.NORMAL);
            pinnedList.addView(emptyPinned, params(0, 6));
        }

        int shown = 0;
        for (ResolveInfo info : allApps) {
            String label = info.loadLabel(packageManager).toString();
            if (!label.toLowerCase(Locale.getDefault()).contains(q)) continue;
            addAppRow(appList, info, label, pinnedPackages.contains(info.activityInfo.packageName));
            shown++;
        }
        if (shown == 0) {
            TextView empty = text("No matching apps", 12, MUTED, Typeface.NORMAL);
            empty.setGravity(Gravity.CENTER);
            appList.addView(empty, params(18, 18));
        }
    }

    private void addAppRow(LinearLayout parent, ResolveInfo info, String label, boolean pinned) {
        String packageName = info.activityInfo.packageName;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(12), dp(9));
        row.setBackground(shape(Color.WHITE, 0x00FFFFFF, 15));
        Drawable icon = info.loadIcon(packageManager);
        if (icon != null) {
            android.widget.ImageView image = new android.widget.ImageView(this);
            image.setImageDrawable(icon);
            row.addView(image, new LinearLayout.LayoutParams(dp(38), dp(38)));
        }
        TextView name = text(label, 14, INK, Typeface.BOLD);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -2, 1);
        nameParams.leftMargin = dp(13);
        row.addView(name, nameParams);
        TextView pin = text(pinned ? "★" : "☆", 19, ACCENT, Typeface.BOLD);
        pin.setContentDescription(pinned ? "Pinned app" : "Not pinned");
        row.addView(pin);
        row.setOnClickListener(v -> {
            Intent launch = packageManager.getLaunchIntentForPackage(packageName);
            if (launch != null) startActivity(launch);
        });
        row.setOnLongClickListener(v -> {
            if (pinnedPackages.contains(packageName)) pinnedPackages.remove(packageName);
            else pinnedPackages.add(packageName);
            getSharedPreferences("omepikya_home", MODE_PRIVATE).edit()
                    .putStringSet("pinned_apps", new HashSet<>(pinnedPackages)).apply();
            renderApps(search == null ? "" : search.getText().toString());
            android.widget.Toast.makeText(this,
                    pinnedPackages.contains(packageName) ? label + " pinned" : label + " unpinned",
                    android.widget.Toast.LENGTH_SHORT).show();
            return true;
        });
        parent.addView(row, params(0, 5));
    }

    private LinearLayout card() {
        LinearLayout view = new LinearLayout(this);
        view.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable bg = shape(Color.WHITE, 0xFFE4E8F0, 20);
        view.setBackground(bg);
        return view;
    }

    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        if ((stroke >>> 24) != 0) bg.setStroke(dp(1), stroke);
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
