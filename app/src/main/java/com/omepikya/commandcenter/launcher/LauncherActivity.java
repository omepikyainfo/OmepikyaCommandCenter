package com.omepikya.commandcenter.launcher;

import android.app.role.RoleManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewAssetLoader;

import org.json.JSONArray;
import org.json.JSONObject;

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

    private static final int BG = Color.rgb(11, 13, 17);
    private static final int SURFACE = Color.rgb(23, 27, 35);
    private static final int SURFACE_HIGH = Color.rgb(37, 42, 52);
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
    private volatile boolean appsLoaded;
    private volatile boolean appLoadFailed;
    private WebView launcherWebView;
    private WebViewAssetLoader webViewAssetLoader;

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

        buildAstryxLauncher();
        refreshHomeStatus();
        loadInstalledApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (launcherWebView != null) launcherWebView.onResume();
        // Rebuild persisted alarms when the user returns to the app after a force-stop.
        FocusSessionManager.restoreAfterBoot(this);
        FocusScheduleManager.restore(this);
        refreshHomeStatus();
        publishLauncherSnapshot();
    }

    private void buildAstryxLauncher() {
        launcherWebView = new WebView(this);
        launcherWebView.setBackgroundColor(BG);
        WebSettings settings = launcherWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setSupportZoom(false);
        settings.setDisplayZoomControls(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        webViewAssetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();
        launcherWebView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(
                    WebView view,
                    WebResourceRequest request
            ) {
                return webViewAssetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(
                    WebView view,
                    WebResourceRequest request
            ) {
                Uri uri = request.getUrl();
                return !("https".equals(uri.getScheme())
                        && "appassets.androidplatform.net".equals(uri.getHost()));
            }
        });
        launcherWebView.addJavascriptInterface(new LauncherBridge(), "OmepikyaLauncherAndroid");
        setContentView(launcherWebView);
        launcherWebView.loadUrl(
                "https://appassets.androidplatform.net/assets/astryx-ui/index.html?screen=launcher"
        );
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

        addShortcut(shortcuts, "Command Center", "Commands & voice",
                () -> startActivity(new Intent(this, com.omepikya.commandcenter.MainActivity.class)));
        View shortcutGap = new View(this);
        shortcuts.addView(shortcutGap, new LinearLayout.LayoutParams(dp(10), 1));
        addShortcut(shortcuts, "Screen time", "Your app usage",
                () -> startActivity(new Intent(this, com.omepikya.commandcenter.MainActivity.class)
                        .putExtra(com.omepikya.commandcenter.MainActivity.EXTRA_INITIAL_VIEW, "screenTime")));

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

        focusText.addView(text("Focus modes", 14, TEXT, true));
        TextView focusSubtitle = text("Do Not Disturb, Sleep, Work & timer", 11, MUTED, false);
        LinearLayout.LayoutParams focusSubtitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        focusSubtitleParams.topMargin = dp(3);
        focusText.addView(focusSubtitle, focusSubtitleParams);

        focusCard.addView(text("→", 20, ACCENT, true));
        focusCard.setOnClickListener(v ->
                startActivity(new Intent(this, com.omepikya.commandcenter.MainActivity.class)
                        .putExtra(com.omepikya.commandcenter.MainActivity.EXTRA_INITIAL_VIEW, "focus")));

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
        if (appCount != null) appCount.setText("Loading…");
        try {
            appLoader.execute(() -> {
                try {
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
                        loaded.add(new AppEntry(appName, packageName, info.activityInfo.name));
                    }

                    Collator collator = Collator.getInstance();
                    Collections.sort(loaded, (a, b) -> collator.compare(a.name, b.name));

                    mainHandler.post(() -> {
                        if (activityDestroyed) return;
                        synchronized (installedApps) {
                            installedApps.clear();
                            installedApps.addAll(loaded);
                        }
                        appsLoaded = true;
                        appLoadFailed = false;
                        if (appList != null && searchField != null) {
                            renderApps(searchField.getText().toString());
                        }
                        publishLauncherSnapshot();
                    });
                } catch (Exception error) {
                    mainHandler.post(() -> {
                        if (activityDestroyed) return;
                        appsLoaded = true;
                        appLoadFailed = true;
                        synchronized (installedApps) {
                            installedApps.clear();
                        }
                        publishLauncherSnapshot();
                    });
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // The Activity is already shutting down.
        }
    }

    private JSONObject createLauncherSnapshot() {
        JSONObject result = new JSONObject();
        JSONArray apps = new JSONArray();
        try {
            boolean defaultHome = isDefaultHome();
            result.put("defaultHome", defaultHome);
            result.put("homeStatus", defaultHome ? "Default home screen" : "Not the default home screen");
            synchronized (installedApps) {
                for (AppEntry entry : installedApps) {
                    JSONObject app = new JSONObject();
                    app.put("name", entry.name);
                    app.put("packageName", entry.packageName);
                    apps.put(app);
                }
                result.put("appCount", installedApps.size());
            }
            result.put("apps", apps);
            result.put("loaded", appsLoaded);
            result.put("loadFailed", appLoadFailed);
        } catch (Exception ignored) {
            // Return a partial snapshot rather than interrupting launcher startup.
        }
        return result;
    }

    private void publishLauncherSnapshot() {
        WebView view = launcherWebView;
        if (view == null) return;
        String payload = createLauncherSnapshot().toString();
        String script = "window.omepikyaLauncherUi && window.omepikyaLauncherUi.handleLauncherEvent("
                + payload + ");";
        view.post(() -> {
            if (launcherWebView != null) {
                launcherWebView.evaluateJavascript(script, null);
            }
        });
    }

    private AppEntry findInstalledApp(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return null;
        synchronized (installedApps) {
            for (AppEntry entry : installedApps) {
                if (packageName.equals(entry.packageName)) return entry;
            }
        }
        return null;
    }

    public final class LauncherBridge {
        @JavascriptInterface
        public String getSnapshot() {
            return createLauncherSnapshot().toString();
        }

        @JavascriptInterface
        public void launchApp(String packageName) {
            runOnUiThread(() -> {
                AppEntry entry = findInstalledApp(packageName);
                if (entry == null) {
                    Toast.makeText(LauncherActivity.this,
                            "That app is no longer available.", Toast.LENGTH_SHORT).show();
                    loadInstalledApps();
                    return;
                }
                LauncherActivity.this.launchApp(entry);
            });
        }

        @JavascriptInterface
        public void openAppInfo(String packageName) {
            runOnUiThread(() -> {
                if (findInstalledApp(packageName) == null) {
                    Toast.makeText(LauncherActivity.this,
                            "That app is no longer available.", Toast.LENGTH_SHORT).show();
                    return;
                }
                LauncherActivity.this.openAppInfo(packageName);
            });
        }

        @JavascriptInterface
        public void requestHomeRole() {
            runOnUiThread(() -> LauncherActivity.this.requestHomeRole());
        }

        @JavascriptInterface
        public void openPhoneSettings() {
            runOnUiThread(() -> LauncherActivity.this.openPhoneSettings());
        }

        @JavascriptInterface
        public void openCommandCenter() {
            openMainScreen("home");
        }

        @JavascriptInterface
        public void openScreenTime() {
            openMainScreen("screenTime");
        }

        @JavascriptInterface
        public void openFocusModes() {
            openMainScreen("focus");
        }

        @JavascriptInterface
        public void openFocusTimer() {
            openMainScreen("focusTimer");
        }

        @JavascriptInterface
        public void openFocusSchedule() {
            openMainScreen("focusSchedule");
        }

        private void openMainScreen(String screen) {
            runOnUiThread(() -> {
                Intent intent = new Intent(
                        LauncherActivity.this,
                        com.omepikya.commandcenter.MainActivity.class
                );
                intent.putExtra(
                        com.omepikya.commandcenter.MainActivity.EXTRA_INITIAL_VIEW,
                        screen
                );
                startActivity(intent);
            });
        }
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

    /**
     * Minimal text-first app list inspired by the reference launcher.
     * The full app identity remains available through App Info on long press.
     */
    private void addAppRow(LinearLayout parent, AppEntry app) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.setPadding(dp(12), dp(6), dp(12), dp(6));
        row.setBackground(background(BG, dp(10)));

        TextView name = text(app.name, 16, TEXT, true);
        name.setGravity(Gravity.CENTER);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(name, new LinearLayout.LayoutParams(-1, -1));

        row.setOnClickListener(v -> launchApp(app));
        row.setOnLongClickListener(v -> {
            openAppInfo(app.packageName);
            return true;
        });

        parent.addView(row, new LinearLayout.LayoutParams(-1, dp(52)));

        View divider = new View(this);
        divider.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams dividerParams =
                new LinearLayout.LayoutParams(-1, dp(1));
        dividerParams.leftMargin = dp(12);
        dividerParams.rightMargin = dp(12);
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

    private boolean isDefaultHome() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager roleManager = getSystemService(RoleManager.class);
            return roleManager != null
                    && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)
                    && roleManager.isRoleHeld(RoleManager.ROLE_HOME);
        }

        Intent homeIntent = new Intent(Intent.ACTION_MAIN);
        homeIntent.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo resolvedHome;
        if (Build.VERSION.SDK_INT >= 33) {
            resolvedHome = getPackageManager().resolveActivity(
                    homeIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY)
            );
        } else {
            //noinspection deprecation
            resolvedHome = getPackageManager().resolveActivity(
                    homeIntent,
                    PackageManager.MATCH_DEFAULT_ONLY
            );
        }
        return resolvedHome != null
                && resolvedHome.activityInfo != null
                && getPackageName().equals(resolvedHome.activityInfo.packageName);
    }

    private void refreshHomeStatus() {
        final boolean isDefault = isDefaultHome();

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
        publishLauncherSnapshot();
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
    protected void onPause() {
        if (launcherWebView != null) launcherWebView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        activityDestroyed = true;
        mainHandler.removeCallbacksAndMessages(null);
        appLoader.shutdownNow();
        if (launcherWebView != null) {
            launcherWebView.removeJavascriptInterface("OmepikyaLauncherAndroid");
            launcherWebView.stopLoading();
            if (launcherWebView.getParent() instanceof ViewGroup) {
                ((ViewGroup) launcherWebView.getParent()).removeView(launcherWebView);
            }
            launcherWebView.setWebViewClient(null);
            launcherWebView.destroy();
            launcherWebView = null;
        }
        webViewAssetLoader = null;
        super.onDestroy();
    }

    private static final class AppEntry {
        final String name;
        final String packageName;
        final String activityName;

        AppEntry(String name, String packageName, String activityName) {
            this.name = name;
            this.packageName = packageName;
            this.activityName = activityName;
        }
    }
}
