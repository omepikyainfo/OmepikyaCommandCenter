package com.omepikya.commandcenter.launcher;

import android.app.role.RoleManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A lightweight, user-selectable Android home screen.
 *
 * This first launcher release deliberately focuses on dependable basics:
 * show installed launchable apps, search them, open them, and expose Android's
 * supported Home-role flow. Digital-wellbeing tools are exposed as separate, opt-in screens; the launcher
 * does not pretend to block apps.
 */
public final class LauncherActivity extends AppCompatActivity {

    private static final int BG = Color.rgb(15, 17, 21);
    private static final int SURFACE = Color.rgb(25, 28, 34);
    private static final int SURFACE_HIGH = Color.rgb(34, 38, 45);
    private static final int TEXT = Color.rgb(245, 246, 248);
    private static final int MUTED = Color.rgb(157, 164, 176);
    private static final int ACCENT = Color.rgb(178, 197, 255);
    private static final int DIVIDER = Color.rgb(48, 53, 62);

    private final ExecutorService appLoader = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<AppEntry> installedApps = new ArrayList<>();

    private LinearLayout appList;
    private TextView appCount;
    private TextView homeStatus;
    private TextView setHomeButton;
    private EditText searchField;
    private boolean activityDestroyed;

    private final ActivityResultLauncher<Intent> homeRoleLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> refreshHomeStatus()
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        window.setStatusBarColor(BG);
        window.setNavigationBarColor(BG);
        window.getDecorView().setSystemUiVisibility(0);

        buildScreen();
        refreshHomeStatus();
        loadInstalledApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Rebuild persisted alarms when the user returns to the app after a force-stop.
        FocusSessionManager.restoreAfterBoot(this);
        FocusScheduleManager.restore(this);
        refreshHomeStatus();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(22), dp(22), dp(30));
        scroll.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("OMEPIKYA", 13, ACCENT, true);
        brand.setLetterSpacing(0.18f);
        brandRow.addView(brand, new LinearLayout.LayoutParams(0, dp(30), 1));

        TextView settings = text("PHONE SETTINGS  ↗", 10, MUTED, true);
        settings.setGravity(Gravity.CENTER_VERTICAL);
        settings.setPadding(dp(10), 0, 0, 0);
        settings.setOnClickListener(v -> openPhoneSettings());
        brandRow.addView(settings);
        page.addView(brandRow);

        TextView greeting = text(getGreeting(), 27, TEXT, true);
        LinearLayout.LayoutParams greetingParams =
                new LinearLayout.LayoutParams(-1, -2);
        greetingParams.topMargin = dp(30);
        page.addView(greeting, greetingParams);

        TextView subtitle = text("Make room for what matters.", 14, MUTED, false);
        LinearLayout.LayoutParams subtitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(4);
        page.addView(subtitle, subtitleParams);

        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextColor(TEXT);
        clock.setTextSize(48);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        LinearLayout.LayoutParams clockParams =
                new LinearLayout.LayoutParams(-1, -2);
        clockParams.topMargin = dp(22);
        page.addView(clock, clockParams);

        TextView date = text(
                new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(new Date()),
                13, MUTED, false
        );
        LinearLayout.LayoutParams dateParams =
                new LinearLayout.LayoutParams(-1, -2);
        dateParams.topMargin = dp(1);
        page.addView(date, dateParams);

        LinearLayout homeCard = new LinearLayout(this);
        homeCard.setOrientation(LinearLayout.VERTICAL);
        homeCard.setPadding(dp(17), dp(15), dp(17), dp(15));
        homeCard.setBackground(background(SURFACE, dp(18)));

        LinearLayout.LayoutParams homeCardParams =
                new LinearLayout.LayoutParams(-1, -2);
        homeCardParams.topMargin = dp(26);
        page.addView(homeCard, homeCardParams);

        homeStatus = text("YOUR HOME SCREEN", 11, ACCENT, true);
        homeStatus.setLetterSpacing(0.08f);
        homeCard.addView(homeStatus);

        TextView homeDescription = text(
                "Use Omepikya as your phone's home screen. You can change this any time in Android settings.",
                13, MUTED, false
        );
        LinearLayout.LayoutParams descriptionParams =
                new LinearLayout.LayoutParams(-1, -2);
        descriptionParams.topMargin = dp(6);
        homeCard.addView(homeDescription, descriptionParams);

        setHomeButton = text("Set as default home  →", 14, TEXT, true);
        setHomeButton.setGravity(Gravity.CENTER);
        setHomeButton.setPadding(dp(12), 0, dp(12), 0);
        setHomeButton.setBackground(background(SURFACE_HIGH, dp(12)));
        LinearLayout.LayoutParams setHomeParams =
                new LinearLayout.LayoutParams(-1, dp(46));
        setHomeParams.topMargin = dp(14);
        homeCard.addView(setHomeButton, setHomeParams);
        setHomeButton.setOnClickListener(v -> requestHomeRole());

        LinearLayout shortcuts = new LinearLayout(this);
        shortcuts.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams shortcutsParams =
                new LinearLayout.LayoutParams(-1, dp(72));
        shortcutsParams.topMargin = dp(18);
        page.addView(shortcuts, shortcutsParams);

        addShortcut(shortcuts, "Command assistant", "Voice & actions",
                () -> startActivity(new Intent(this, com.omepikya.commandcenter.MainActivity.class)));
        View shortcutGap = new View(this);
        shortcuts.addView(shortcutGap, new LinearLayout.LayoutParams(dp(10), 1));
        addShortcut(shortcuts, "System settings", "Device controls",
                this::openPhoneSettings);

        LinearLayout screenTimeCard = new LinearLayout(this);
        screenTimeCard.setGravity(Gravity.CENTER_VERTICAL);
        screenTimeCard.setPadding(dp(15), dp(12), dp(15), dp(12));
        screenTimeCard.setBackground(background(SURFACE_HIGH, dp(14)));
        LinearLayout.LayoutParams screenTimeParams =
                new LinearLayout.LayoutParams(-1, dp(64));
        screenTimeParams.topMargin = dp(10);
        page.addView(screenTimeCard, screenTimeParams);

        LinearLayout screenTimeText = new LinearLayout(this);
        screenTimeText.setOrientation(LinearLayout.VERTICAL);
        screenTimeCard.addView(screenTimeText,
                new LinearLayout.LayoutParams(0, -2, 1));

        screenTimeText.addView(text("Screen time & focus", 14, TEXT, true));
        TextView screenTimeSubtitle = text("See your app usage today", 11, MUTED, false);
        LinearLayout.LayoutParams screenTimeSubtitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        screenTimeSubtitleParams.topMargin = dp(3);
        screenTimeText.addView(screenTimeSubtitle, screenTimeSubtitleParams);

        TextView screenTimeArrow = text("→", 20, ACCENT, true);
        screenTimeCard.addView(screenTimeArrow);
        screenTimeCard.setOnClickListener(v ->
                startActivity(new Intent(this, ScreenTimeActivity.class)));

        LinearLayout focusCard = new LinearLayout(this);
        focusCard.setGravity(Gravity.CENTER_VERTICAL);
        focusCard.setPadding(dp(15), dp(12), dp(15), dp(12));
        focusCard.setBackground(background(SURFACE, dp(14)));
        LinearLayout.LayoutParams focusParams =
                new LinearLayout.LayoutParams(-1, dp(64));
        focusParams.topMargin = dp(10);
        page.addView(focusCard, focusParams);

        LinearLayout focusText = new LinearLayout(this);
        focusText.setOrientation(LinearLayout.VERTICAL);
        focusCard.addView(focusText, new LinearLayout.LayoutParams(0, -2, 1));

        focusText.addView(text("Focus session", 14, TEXT, true));
        TextView focusSubtitle = text("Timer, screen time & weekly schedule", 11, MUTED, false);
        LinearLayout.LayoutParams focusSubtitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        focusSubtitleParams.topMargin = dp(3);
        focusText.addView(focusSubtitle, focusSubtitleParams);

        focusCard.addView(text("→", 20, ACCENT, true));
        focusCard.setOnClickListener(v ->
                startActivity(new Intent(this, FocusSessionActivity.class)));

        LinearLayout sectionHeader = new LinearLayout(this);
        sectionHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams sectionParams =
                new LinearLayout.LayoutParams(-1, -2);
        sectionParams.topMargin = dp(30);
        page.addView(sectionHeader, sectionParams);

        TextView appsTitle = text("YOUR APPS", 11, MUTED, true);
        appsTitle.setLetterSpacing(0.12f);
        sectionHeader.addView(appsTitle, new LinearLayout.LayoutParams(0, -2, 1));

        appCount = text("Loading…", 11, MUTED, false);
        sectionHeader.addView(appCount);

        searchField = new EditText(this);
        searchField.setSingleLine(true);
        searchField.setTextSize(14);
        searchField.setTextColor(TEXT);
        searchField.setHintTextColor(MUTED);
        searchField.setHint("Search installed apps");
        searchField.setPadding(dp(15), 0, dp(15), 0);
        searchField.setBackground(background(SURFACE, dp(13)));
        searchField.setCompoundDrawablePadding(dp(8));
        searchField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        LinearLayout.LayoutParams searchParams =
                new LinearLayout.LayoutParams(-1, dp(48));
        searchParams.topMargin = dp(13);
        page.addView(searchField, searchParams);

        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listParams =
                new LinearLayout.LayoutParams(-1, -2);
        listParams.topMargin = dp(10);
        page.addView(appList, listParams);

        searchField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderApps(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        setContentView(scroll);
    }

    private void addShortcut(LinearLayout parent, String title, String detail, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(13), dp(8), dp(8), dp(8));
        card.setBackground(background(SURFACE, dp(14)));
        card.setOnClickListener(v -> action.run());

        TextView titleView = text(title, 13, TEXT, true);
        TextView detailView = text(detail, 11, MUTED, false);
        LinearLayout.LayoutParams detailParams =
                new LinearLayout.LayoutParams(-1, -2);
        detailParams.topMargin = dp(3);
        card.addView(titleView);
        card.addView(detailView, detailParams);

        parent.addView(card, new LinearLayout.LayoutParams(0, -1, 1));
    }

    private void loadInstalledApps() {
        appCount.setText("Loading…");
        appLoader.execute(() -> {
            PackageManager pm = getPackageManager();
            Intent query = new Intent(Intent.ACTION_MAIN);
            query.addCategory(Intent.CATEGORY_LAUNCHER);

            List<ResolveInfo> matches;
            if (Build.VERSION.SDK_INT >= 33) {
                matches = pm.queryIntentActivities(
                        query,
                        PackageManager.ResolveInfoFlags.of(0)
                );
            } else {
                //noinspection deprecation
                matches = pm.queryIntentActivities(query, 0);
            }

            List<AppEntry> loaded = new ArrayList<>();
            java.util.HashSet<String> seenPackages = new java.util.HashSet<>();

            for (ResolveInfo info : matches) {
                if (info.activityInfo == null) continue;
                String packageName = info.activityInfo.packageName;
                if (packageName == null || !seenPackages.add(packageName)) continue;

                CharSequence label = info.loadLabel(pm);
                String appName = label == null ? packageName : label.toString();
                Drawable icon = info.loadIcon(pm);
                loaded.add(new AppEntry(
                        appName,
                        packageName,
                        info.activityInfo.name,
                        icon
                ));
            }

            Collator collator = Collator.getInstance();
            Collections.sort(loaded, (a, b) -> collator.compare(a.name, b.name));

            mainHandler.post(() -> {
                if (activityDestroyed) return;
                installedApps.clear();
                installedApps.addAll(loaded);
                renderApps(searchField == null ? "" : searchField.getText().toString());
            });
        });
    }

    private void renderApps(@NonNull String rawQuery) {
        if (appList == null || appCount == null) return;

        String query = rawQuery.trim().toLowerCase(Locale.getDefault());
        appList.removeAllViews();

        int shown = 0;
        for (AppEntry app : installedApps) {
            if (!query.isEmpty()
                    && !app.name.toLowerCase(Locale.getDefault()).contains(query)
                    && !app.packageName.toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }

            addAppRow(appList, app);
            shown++;
        }

        appCount.setText(shown + (shown == 1 ? " APP" : " APPS"));

        if (shown == 0) {
            TextView empty = text(
                    installedApps.isEmpty()
                            ? "No launchable apps were found."
                            : "No apps match that search.",
                    13, MUTED, false
            );
            empty.setPadding(dp(4), dp(20), dp(4), dp(20));
            appList.addView(empty);
        }
    }

    private void addAppRow(LinearLayout parent, AppEntry app) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(7), dp(10), dp(7));
        row.setBackground(background(BG, dp(12)));

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(app.icon);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(dp(40), dp(40));
        iconParams.rightMargin = dp(13);
        row.addView(icon, iconParams);

        TextView name = text(app.name, 14, TEXT, false);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));

        TextView launch = text("↗", 18, MUTED, false);
        launch.setGravity(Gravity.CENTER);
        row.addView(launch, new LinearLayout.LayoutParams(dp(32), dp(40)));

        row.setOnClickListener(v -> launchApp(app));
        row.setOnLongClickListener(v -> {
            openAppInfo(app.packageName);
            return true;
        });

        parent.addView(row, new LinearLayout.LayoutParams(-1, dp(54)));

        View divider = new View(this);
        divider.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams dividerParams =
                new LinearLayout.LayoutParams(-1, dp(1));
        dividerParams.leftMargin = dp(60);
        parent.addView(divider, dividerParams);
    }

    private void launchApp(AppEntry app) {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(app.packageName);
            if (launch == null) {
                launch = new Intent(Intent.ACTION_MAIN);
                launch.addCategory(Intent.CATEGORY_LAUNCHER);
                launch.setClassName(app.packageName, app.activityName);
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(launch);
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't open " + app.name, Toast.LENGTH_SHORT).show();
        }
    }

    private void openAppInfo(String packageName) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + packageName));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "App settings are unavailable.", Toast.LENGTH_SHORT).show();
        }
    }

    private void requestHomeRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager roleManager = getSystemService(RoleManager.class);
            if (roleManager != null
                    && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)
                    && !roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
                homeRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME));
                return;
            }
        }

        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Exception e) {
            Toast.makeText(this,
                    "Open Android Settings → Apps → Default apps → Home app.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void refreshHomeStatus() {
        boolean defaultHome = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager roleManager = getSystemService(RoleManager.class);
            defaultHome = roleManager != null
                    && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)
                    && roleManager.isRoleHeld(RoleManager.ROLE_HOME);
        }
        final boolean isDefault = defaultHome;

        if (homeStatus != null) {
            homeStatus.setText(isDefault ? "✓  DEFAULT HOME SCREEN" : "YOUR HOME SCREEN");
        }
        if (setHomeButton != null) {
            setHomeButton.setText(isDefault
                    ? "Manage default home app  →"
                    : "Set as default home  →");
            setHomeButton.setOnClickListener(v -> {
                if (isDefault) {
                    try {
                        startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
                    } catch (Exception ignored) {
                        requestHomeRole();
                    }
                } else {
                    requestHomeRole();
                }
            });
        }
    }

    private void openPhoneSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (Exception e) {
            Toast.makeText(this, "Android Settings couldn't be opened.", Toast.LENGTH_SHORT).show();
        }
    }

    private String getGreeting() {
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Good morning.";
        if (hour < 17) return "Good afternoon.";
        return "Good evening.";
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

    @Override
    protected void onDestroy() {
        activityDestroyed = true;
        mainHandler.removeCallbacksAndMessages(null);
        appLoader.shutdownNow();
        super.onDestroy();
    }

    private static final class AppEntry {
        final String name;
        final String packageName;
        final String activityName;
        final Drawable icon;

        AppEntry(String name, String packageName, String activityName, Drawable icon) {
            this.name = name;
            this.packageName = packageName;
            this.activityName = activityName;
            this.icon = icon;
        }
    }
}
