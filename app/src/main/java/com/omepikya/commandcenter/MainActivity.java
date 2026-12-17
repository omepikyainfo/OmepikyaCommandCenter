package com.omepikya.commandcenter;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.webkit.WebViewAssetLoader;

import com.omepikya.commandcenter.automation.AutomationCore;
import com.omepikya.commandcenter.automation.ProactiveSettings;
import com.omepikya.commandcenter.automation.AutomationReceiver;
import com.omepikya.commandcenter.automation.AutomationTask;
import com.omepikya.commandcenter.automation.ProactiveAssistant;
import com.omepikya.commandcenter.core.CommandBrain;
import com.omepikya.commandcenter.core.CommandDataProvider;
import com.omepikya.commandcenter.core.CommandResult;
import com.omepikya.commandcenter.execution.ExecutionControlCenter;
import com.omepikya.commandcenter.execution.ExecutionEvent;
import com.omepikya.commandcenter.execution.ExecutionMonitor;
import com.omepikya.commandcenter.execution.ExecutionResult;
import com.omepikya.commandcenter.execution.ExecutionTrace;
import com.omepikya.commandcenter.planning.CommandPlan;
import com.omepikya.commandcenter.planning.CommandStep;
import com.omepikya.commandcenter.router.ActionRegistry;
import com.omepikya.commandcenter.router.AutomationAction;
import com.omepikya.commandcenter.router.CommunicationAction;
import com.omepikya.commandcenter.router.DeviceAction;
import com.omepikya.commandcenter.router.MediaAction;
import com.omepikya.commandcenter.router.NavigationAction;
import com.omepikya.commandcenter.router.OpenAppAction;
import com.omepikya.commandcenter.router.SystemSettingsAction;
import com.omepikya.commandcenter.router.WebSearchAction;
import com.omepikya.commandcenter.security.SafetyDecision;
import com.omepikya.commandcenter.security.SafetyGuard;
import com.omepikya.commandcenter.ui.command.CommandView;
import com.omepikya.commandcenter.voice.VoiceEngine;
import com.omepikya.commandcenter.launcher.FocusModeController;
import com.omepikya.commandcenter.launcher.FocusToolsController;
import com.omepikya.commandcenter.launcher.FocusSessionFormatter;
import com.omepikya.commandcenter.launcher.FocusScheduleCalculator;
import com.omepikya.commandcenter.launcher.ScreenTimeDataProvider;
import com.omepikya.commandcenter.TinyChatService;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONObject;

public class MainActivity
        extends AppCompatActivity
        implements CommandView.Listener,
        VoiceEngine.Listener {

    public static final String EXTRA_INITIAL_VIEW = "omepikya.initial_view";

    private static final int MICROPHONE_REQUEST_CODE =
            2001;

    private static final int CONTACTS_REQUEST_CODE =
            2002;

    private static final int TINY_SPEECH_REQUEST_CODE = 3101;

    private static final int FOCUS_NOTIFICATIONS_REQUEST_CODE = 42031;

    private CommandBrain commandBrain;

    private CommandView commandView;

    private WebView commandWebView;

    private WebViewAssetLoader webViewAssetLoader;

    private TinyChatService tinyChatService;

    private VoiceEngine voiceEngine;

    private AutomationCore automationCore;

    private ProactiveAssistant proactiveAssistant;

    private String pendingCommunicationCommand;

    private int pendingFocusStartMinutes = -1;
    private int pendingScheduleDaysMask = -1;
    private int pendingScheduleHour = -1;
    private int pendingScheduleMinute = -1;
    private int pendingScheduleDurationMinutes = -1;

    private ExecutionControlCenter executionControlCenter;

    private final SafetyGuard safetyGuard =
            new SafetyGuard();

    private String lastSubmittedCommand = "";

    private String lastSpokenMessage = "";

    private boolean textToSpeechActive = false;

    /*
     * TRUE when the current command originated from
     * the microphone.
     *
     * This lets the confirmation system automatically
     * start listening after the confirmation prompt.
     */
    private boolean lastCommandCameFromVoice = false;

    /*
     * TRUE only while we are waiting for the user to
     * answer a voice confirmation prompt.
     */
    private boolean waitingForVoiceConfirmation = false;

    private final Handler mainHandler =
            new Handler(
                    Looper.getMainLooper()
            );

    @Override
    protected void onCreate(
            Bundle savedInstanceState
    ) {

        super.onCreate(
                savedInstanceState
        );

        setTitle("OMEPIKYA");
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        getWindow().setStatusBarColor(0xFF080A0E);
        getWindow().setNavigationBarColor(0xFF080A0E);

        tinyChatService = new TinyChatService(getApplicationContext());
        setupCommandCenter();

        if (savedInstanceState != null) {

            String savedCommand =
                    savedInstanceState.getString(
                            "command_input",
                            ""
                    );

            if (commandView != null
                    && savedCommand != null) {

                commandView.setCommand(
                        savedCommand
                );
            }

            lastSubmittedCommand =
                    savedInstanceState.getString(
                            "last_submitted_command",
                            ""
                    );

            pendingCommunicationCommand =
                    savedInstanceState.getString(
                            "pending_communication_command",
                            null
                    );

            lastCommandCameFromVoice =
                    savedInstanceState.getBoolean(
                            "last_command_came_from_voice",
                            false
                    );

            waitingForVoiceConfirmation =
                    savedInstanceState.getBoolean(
                            "waiting_for_voice_confirmation",
                            false
                    );
        }

        handleAutomationIntent(
                getIntent()
        );
    }

    @Override
    protected void onNewIntent(
            Intent intent
    ) {

        super.onNewIntent(
                intent
        );

        setIntent(
                intent
        );

        loadUiForIntent(intent);

        handleAutomationIntent(
                intent
        );
    }

    private void setupCommandCenter() {

        ActionRegistry actionRegistry =
                new ActionRegistry();

        automationCore =
                new AutomationCore(
                        this
                );

        /*
         * Phase 1
         */
        actionRegistry.register(
                new OpenAppAction(
                        this
                )
        );

        actionRegistry.register(
                new SystemSettingsAction(
                        this
                )
        );

        /*
         * Phase 2
         */
        actionRegistry.register(
                new CommunicationAction(
                        this
                )
        );

        actionRegistry.register(
                new NavigationAction(
                        this
                )
        );

        actionRegistry.register(
                new MediaAction(
                        this
                )
        );

        actionRegistry.register(
                new WebSearchAction(
                        this
                )
        );

        actionRegistry.register(
                new DeviceAction(
                        this
                )
        );

        actionRegistry.register(
                new AutomationAction(
                        this
                )
        );

        /*
         * Phase 4B
         */
        commandBrain =
                new CommandBrain(
                        this,
                        actionRegistry
                );

        /*
         * Phase 5:
         *
         * Pass CommandBrain's existing ContextEngine.
         *
         * CommandBrain and ProactiveAssistant therefore
         * operate using one shared context instance.
         */
        proactiveAssistant =
                new ProactiveAssistant(
                        this,
                        commandBrain.getContextEngine(),
                        commandBrain.getMemoryManager()
                );

        executionControlCenter =
                new ExecutionControlCenter(
                        commandBrain.getExecutionCoordinator()
                );

        executionControlCenter.setListener(
                new ExecutionControlCenter.Listener() {

                    @Override
                    public void onExecutionEvent(
                            ExecutionEvent event
                    ) {

                        runOnUiThread(() -> {

                            commandView.addExecutionEvent(
                                    event
                            );

                            commandView.updateExecutionMonitor(
                                    executionControlCenter.getMonitor()
                            );
                            publishUiSnapshot();
                        });
                    }

                    @Override
                    public void onExecutionFinished(
                            ExecutionResult result,
                            ExecutionTrace trace
                    ) {

                        runOnUiThread(() -> {

                            commandView.setExecutionActive(
                                    false
                            );

                            commandView.updateExecutionMonitor(
                                    executionControlCenter.getMonitor()
                            );

                            if (result != null) {

                                commandView.setExecutionResultState(
                                        result.isSuccess(),
                                        result.getStatus()
                                                == com.omepikya.commandcenter.execution.ExecutionStatus.CANCELLED
                                );
                            }
                            publishUiSnapshot();
                        });
                    }
                }
        );

        commandView =
                new CommandView(
                        this,
                        this
                );

        LinearLayout root =
                new LinearLayout(
                        this
                );

        root.setOrientation(
                LinearLayout.VERTICAL
        );

        root.setLayoutParams(
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.MATCH_PARENT
                )
        );

        // The legacy CommandView remains instantiated as a compatibility adapter
        // for the existing Java command engine. Its visible replacement is Astryx.
        commandView.getView().setVisibility(View.GONE);
        root.addView(
                commandView.getView(),
                new LinearLayout.LayoutParams(0, 0)
        );

        webViewAssetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler(
                        "/assets/",
                        new WebViewAssetLoader.AssetsPathHandler(this)
                )
                .build();

        commandWebView = new WebView(this);
        commandWebView.setBackgroundColor(0xFF0B0D11);
        WebSettings webSettings = commandWebView.getSettings();
        webSettings.setJavaScriptEnabled(true);
        webSettings.setDomStorageEnabled(true);
        webSettings.setAllowFileAccess(false);
        webSettings.setAllowContentAccess(false);
        webSettings.setSupportZoom(false);
        webSettings.setDisplayZoomControls(false);
        webSettings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        commandWebView.setWebViewClient(new WebViewClient() {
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
                boolean localAsset = "https".equals(uri.getScheme())
                        && "appassets.androidplatform.net".equals(uri.getHost());
                return !localAsset;
            }
        });
        commandWebView.addJavascriptInterface(new AndroidBridge(), "OmepikyaAndroid");

        root.addView(
                commandWebView,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        0,
                        1.0f
                )
        );

        setContentView(
                root
        );

        loadUiForIntent(getIntent());

        proactiveAssistant.setListener(
                suggestion -> {

                    if (suggestion == null) {
                        return;
                    }

                    commandView.showProactiveSuggestion(
                            suggestion.getMessage(),
                            suggestion.getCommand(),
                            suggestion.getScore(),
                            suggestion.getType() == null
                                    ? "context"
                                    : suggestion.getType().name()
                    );
                }
        );

        try {

            voiceEngine =
                    new VoiceEngine(
                            this
                    );

            voiceEngine.setListener(
                    this
            );

        } catch (Exception e) {

            voiceEngine = null;

            commandView.setResult(
                    "Voice recognition is unavailable on this device."
            );
        }

        commandView.setBrainStatus(
                commandBrain != null
        );

        commandView.setRouterStatus(
                actionRegistry != null
        );

        commandView.setSystemBridgeStatus(
                true
        );

        commandView.setVoiceStatus(
                voiceEngine != null
        );

        if (voiceEngine != null) {
            boolean onDeviceAvailable =
                    VoiceEngine.isOnDeviceSpeechRecognitionAvailable(this);
            commandView.setVoiceRecognitionMode(
                    true,
                    onDeviceAvailable,
                    voiceEngine.isUsingOnDeviceSpeechRecognition()
            );
        }

        commandView.setAutomationStatus(
                automationCore != null
        );
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (commandWebView != null) {
            commandWebView.onResume();
        }

        FocusModeController.applyPendingIfGranted(this);

        /*
         * Restore scheduled alarms.
         */
        if (automationCore != null) {

            try {

                automationCore.restoreAlarms();

            } catch (Exception ignored) {
            }
        }

        /*
         * Tell the shared context which screen
         * the user is currently using.
         */
        if (proactiveAssistant != null) {

            proactiveAssistant.setCurrentScreen(
                    "Command Center"
            );

            proactiveAssistant.check();
        }

        publishUiSnapshot();
    }

    private void navigateAstryxTo(String screen) {
        if (screen == null) return;
        boolean allowed = "home".equals(screen)
                || "command".equals(screen)
                || "screenTime".equals(screen)
                || "focus".equals(screen)
                || "focusTimer".equals(screen)
                || "focusSchedule".equals(screen)
                || "history".equals(screen)
                || "automations".equals(screen)
                || "help".equals(screen)
                || "proactiveSettings".equals(screen)
                || "tiny".equals(screen)
                || "activity".equals(screen);
        if (!allowed) return;

        WebView view = commandWebView;
        if (view == null) return;
        String script = "window.omepikyaUi && window.omepikyaUi.navigateTo('"
                + screen + "');";
        view.post(() -> {
            if (commandWebView != null) {
                commandWebView.evaluateJavascript(script, null);
            }
        });
    }

    private JSONObject createUiSnapshot() {
        JSONObject snapshot = new JSONObject();
        try {
            ExecutionMonitor monitor = executionControlCenter == null
                    ? null
                    : executionControlCenter.getMonitor();
            ExecutionResult lastResult = commandBrain == null
                    ? null
                    : commandBrain.getLastExecutionResult();

            snapshot.put("brainReady", commandBrain != null);
            snapshot.put("routerReady", commandBrain != null);
            snapshot.put("bridgeReady", true);
            snapshot.put("voiceAvailable", voiceEngine != null);
            snapshot.put("automationReady", automationCore != null);
            snapshot.put("executionActive",
                    executionControlCenter != null && executionControlCenter.isActive());
            snapshot.put("awaitingConfirmation",
                    commandBrain != null && commandBrain.isAwaitingConfirmation());
            snapshot.put("executionState",
                    monitor == null ? "IDLE" : safeUiText(monitor.getState()));
            snapshot.put("lastCommand",
                    monitor != null && !safeUiText(monitor.getCommand()).isEmpty()
                            ? safeUiText(monitor.getCommand())
                            : safeUiText(lastSubmittedCommand));
            snapshot.put("currentStep",
                    monitor == null ? "" : safeUiText(monitor.getCurrentStep()));

            String monitorMessage = monitor == null ? "" : safeUiText(monitor.getLastMessage());
            String resultMessage = lastResult == null ? "" : safeUiText(lastResult.getMessage());
            snapshot.put("lastMessage",
                    !monitorMessage.isEmpty()
                            ? monitorMessage
                            : (!resultMessage.isEmpty() ? resultMessage : "Waiting for a command."));
            snapshot.put("lastResult", resultMessage);
            snapshot.put("lastResultSuccess",
                    lastResult == null ? JSONObject.NULL : lastResult.isSuccess());
            snapshot.put("focus", FocusModeController.snapshot(this));
            snapshot.put("focusTools", FocusToolsController.snapshot(this));
            snapshot.put("proactiveSettings", createProactiveSettingsSnapshot());
        } catch (Exception ignored) {
            // Return the fields collected so far; the Web UI remains usable.
        }
        return snapshot;
    }

    private String safeUiText(String value) {
        return value == null ? "" : value.trim();
    }

    private void publishUiSnapshot() {
        WebView view = commandWebView;
        if (view == null) {
            return;
        }

        String payload = createUiSnapshot().toString();
        String script = "window.omepikyaUi && window.omepikyaUi.handleNativeEvent("
                + payload + ");";
        view.post(() -> {
            if (commandWebView != null) {
                commandWebView.evaluateJavascript(script, null);
            }
        });
    }

    /**
     * Deliberately narrow JavaScript bridge. The UI can call existing app
     * features, but cannot create arbitrary Intents or invoke reflection.
     */
    public final class AndroidBridge {

        @JavascriptInterface
        public String getSnapshot() {
            return createUiSnapshot().toString();
        }

        @JavascriptInterface
        public void executeCommand(String command) {
            runOnUiThread(() -> {
                lastCommandCameFromVoice = false;
                waitingForVoiceConfirmation = false;
                if (commandView != null) {
                    commandView.setCommand(command);
                }
                onExecuteCommand(command);
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void planCommand(String command) {
            runOnUiThread(() -> {
                if (commandView != null) {
                    commandView.setCommand(command);
                }
                onPlanRequested(command);
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void startVoice() {
            runOnUiThread(() -> onVoiceRequested());
        }

        @JavascriptInterface
        public void cancelExecution() {
            runOnUiThread(() -> onCancelExecution());
        }

        @JavascriptInterface
        public void confirmPendingCommand(boolean accepted) {
            runOnUiThread(() -> {
                if (commandBrain == null || !commandBrain.isAwaitingConfirmation()) {
                    Toast.makeText(
                            MainActivity.this,
                            "There is no pending confirmation.",
                            Toast.LENGTH_SHORT
                    ).show();
                    publishUiSnapshot();
                    return;
                }
                if (accepted) {
                    onConfirmationAccepted();
                } else {
                    onConfirmationRejected();
                }
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void openTinyChat() {
            runOnUiThread(() -> onTinyChatRequested());
        }

        @JavascriptInterface
        public String getTinyConfig() {
            return tinyChatService == null
                    ? "{}"
                    : tinyChatService.getConfigSnapshot().toString();
        }

        @JavascriptInterface
        public String saveTinyConfig(String endpoint, String token) {
            return tinyChatService == null
                    ? "{}"
                    : tinyChatService.saveConfig(endpoint, token).toString();
        }

        @JavascriptInterface
        public void sendTinyMessage(String message, String sessionId, String requestId) {
            TinyChatService service = tinyChatService;
            if (service == null) {
                publishTinyResponse(requestId, "Tiny chat is unavailable.", sessionId,
                        "Tiny service unavailable", false);
                return;
            }
            service.send(message, sessionId, requestId,
                    (id, reply, nextSession, status, connected) ->
                            publishTinyResponse(id, reply, nextSession, status, connected));
        }

        @JavascriptInterface
        public void startTinyDictation() {
            runOnUiThread(() -> {
                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                );
                intent.putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE,
                        Locale.getDefault().toLanguageTag()
                );
                intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Tiny");
                try {
                    startActivityForResult(intent, TINY_SPEECH_REQUEST_CODE);
                } catch (Exception e) {
                    publishTinyDictationError("Speech recognition is unavailable on this device.");
                }
            });
        }

        @JavascriptInterface
        public void openScreenTime() {
            runOnUiThread(() -> onScreenTimeRequested());
        }

        @JavascriptInterface
        public String getScreenTimeSnapshot() {
            return ScreenTimeDataProvider.snapshot(MainActivity.this).toString();
        }

        @JavascriptInterface
        public void openUsageAccessSettings() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } catch (Exception e) {
                    Toast.makeText(
                            MainActivity.this,
                            "Open Android Settings → Special app access → Usage access.",
                            Toast.LENGTH_LONG
                    ).show();
                }
            });
        }

        @JavascriptInterface
        public String getFocusSnapshot() {
            return FocusModeController.snapshot(MainActivity.this).toString();
        }

        @JavascriptInterface
        public void setFocusMode(String modeId) {
            runOnUiThread(() -> {
                boolean applied = FocusModeController.activate(MainActivity.this, modeId);
                if (!applied && !FocusModeController.hasAccess(MainActivity.this)) {
                    openNotificationPolicySettings();
                } else if (!applied) {
                    Toast.makeText(
                            MainActivity.this,
                            "Android did not allow the focus mode change.",
                            Toast.LENGTH_LONG
                    ).show();
                }
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void turnOffFocusMode() {
            runOnUiThread(() -> {
                if (!FocusModeController.hasAccess(MainActivity.this)) {
                    openNotificationPolicySettings();
                    return;
                }
                if (!FocusModeController.deactivate(MainActivity.this)) {
                    Toast.makeText(
                            MainActivity.this,
                            "Android did not allow this change.",
                            Toast.LENGTH_LONG
                    ).show();
                }
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void openFocusAccessSettings() {
            runOnUiThread(() -> openNotificationPolicySettings());
        }

        @JavascriptInterface
        public void openFocusModes() {
            runOnUiThread(() -> onFocusRequested());
        }

        @JavascriptInterface
        public void openFocusTimer() {
            runOnUiThread(() -> navigateAstryxTo("focusTimer"));
        }

        @JavascriptInterface
        public void openFocusSchedule() {
            runOnUiThread(() -> navigateAstryxTo("focusSchedule"));
        }

        @JavascriptInterface
        public String getFocusToolsSnapshot() {
            return FocusToolsController.snapshot(MainActivity.this).toString();
        }

        @JavascriptInterface
        public void startFocusSession(int durationMinutes) {
            runOnUiThread(() -> requestOrStartFocusSession(durationMinutes));
        }

        @JavascriptInterface
        public void pauseFocusSession() {
            runOnUiThread(() -> {
                if (!FocusToolsController.pauseSession(MainActivity.this)) {
                    Toast.makeText(MainActivity.this,
                            "There is no running focus session to pause.",
                            Toast.LENGTH_SHORT).show();
                }
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void resumeFocusSession() {
            runOnUiThread(() -> {
                if (!FocusToolsController.resumeSession(MainActivity.this)) {
                    Toast.makeText(MainActivity.this,
                            "There is no paused focus session to resume.",
                            Toast.LENGTH_SHORT).show();
                }
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void finishFocusSession() {
            runOnUiThread(() -> {
                if (!FocusToolsController.finishSession(MainActivity.this)) {
                    Toast.makeText(MainActivity.this,
                            "There is no focus session to finish.",
                            Toast.LENGTH_SHORT).show();
                }
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void saveFocusSchedule(
                int daysMask,
                int hour,
                int minute,
                int durationMinutes
        ) {
            runOnUiThread(() -> requestOrSaveFocusSchedule(
                    daysMask, hour, minute, durationMinutes
            ));
        }

        @JavascriptInterface
        public void disableFocusSchedule() {
            runOnUiThread(() -> {
                FocusToolsController.disableSchedule(MainActivity.this);
                Toast.makeText(MainActivity.this,
                        "Weekly focus schedule turned off.",
                        Toast.LENGTH_SHORT).show();
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public String getHistorySnapshot() {
            return CommandDataProvider.historySnapshot(commandBrain).toString();
        }

        @JavascriptInterface
        public void clearCommandHistory() {
            runOnUiThread(() -> {
                if (commandBrain != null && commandBrain.getExecutionHistory() != null) {
                    commandBrain.getExecutionHistory().clear();
                    Toast.makeText(MainActivity.this, "Command history cleared.", Toast.LENGTH_SHORT).show();
                }
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public String getAutomationSnapshot() {
            return CommandDataProvider.automationSnapshot(automationCore).toString();
        }

        @JavascriptInterface
        public String getProactiveSettingsSnapshot() {
            return createProactiveSettingsSnapshot().toString();
        }

        @JavascriptInterface
        public void setProactiveSetting(String key, boolean enabled) {
            runOnUiThread(() -> {
                ProactiveSettings settings = new ProactiveSettings(MainActivity.this);
                if ("enabled".equals(key)) {
                    settings.setEnabled(enabled);
                } else if ("behavior".equals(key)) {
                    settings.setBehaviorSuggestionsEnabled(enabled);
                } else if ("context".equals(key)) {
                    settings.setContextSuggestionsEnabled(enabled);
                } else if ("automation".equals(key)) {
                    settings.setAutomationSuggestionsEnabled(enabled);
                } else if ("confirmSensitive".equals(key)) {
                    settings.setConfirmSensitiveActions(enabled);
                } else {
                    Toast.makeText(MainActivity.this,
                            "Unknown Proactive Intelligence setting.",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void resetProactiveSettings() {
            runOnUiThread(() -> {
                new ProactiveSettings(MainActivity.this).resetDefaults();
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void createAutomation(String name, String command, long triggerTime) {
            runOnUiThread(() -> {
                if (command == null || command.trim().isEmpty() || command.length() > 2000) {
                    Toast.makeText(MainActivity.this,
                            "Enter a command with fewer than 2,000 characters.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                String id = automationCore == null
                        ? null
                        : automationCore.createTask(name, command, triggerTime);
                if (id == null) {
                    Toast.makeText(MainActivity.this,
                            "Couldn't schedule this automation. Choose a future time and check Android alarm settings.",
                            Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(MainActivity.this, "Automation scheduled.", Toast.LENGTH_SHORT).show();
                }
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void cancelAutomation(String taskId) {
            runOnUiThread(() -> {
                boolean cancelled = automationCore != null
                        && automationCore.cancelTask(taskId);
                Toast.makeText(
                        MainActivity.this,
                        cancelled ? "Automation cancelled." : "Couldn't cancel that automation.",
                        Toast.LENGTH_SHORT
                ).show();
                publishUiSnapshot();
            });
        }

        @JavascriptInterface
        public void openHistory() {
            runOnUiThread(() -> onHistoryRequested());
        }

        @JavascriptInterface
        public void openAutomations() {
            runOnUiThread(() -> onAutomationsRequested());
        }

        @JavascriptInterface
        public void openHelp() {
            runOnUiThread(() -> onHelpRequested());
        }

        @JavascriptInterface
        public void openProactiveSettings() {
            runOnUiThread(() -> navigateAstryxTo("proactiveSettings"));
        }

        @JavascriptInterface
        public void openPhoneSettings() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                } catch (Exception e) {
                    Toast.makeText(
                            MainActivity.this,
                            "Unable to open Android Settings.",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });
        }
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != TINY_SPEECH_REQUEST_CODE || resultCode != RESULT_OK || data == null) {
            return;
        }

        ArrayList<String> results = data.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
        );
        if (results != null && !results.isEmpty()) {
            publishTinyDictation(results.get(0));
        }
    }

    private void publishTinyDictation(String transcript) {
        JSONObject event = new JSONObject();
        try {
            event.put("tinyDictation", transcript == null ? "" : transcript);
        } catch (Exception ignored) {
            return;
        }
        publishTinyEvent(event);
    }

    private void publishTinyDictationError(String message) {
        JSONObject event = new JSONObject();
        try {
            event.put("tinyDictationError", message);
        } catch (Exception ignored) {
            return;
        }
        publishTinyEvent(event);
    }

    private void publishTinyEvent(JSONObject event) {
        WebView view = commandWebView;
        if (view == null) return;
        String script = "window.omepikyaUi && window.omepikyaUi.handleNativeEvent("
                + event.toString() + ");";
        view.post(() -> {
            if (commandWebView != null) {
                commandWebView.evaluateJavascript(script, null);
            }
        });
    }

    private void publishTinyResponse(
            String requestId,
            String reply,
            String sessionId,
            String status,
            boolean connected
    ) {
        JSONObject event = new JSONObject();
        try {
            event.put("tinyReply", reply == null ? "" : reply);
            event.put("tinyRequestId", requestId == null ? "" : requestId);
            event.put("tinySessionId", sessionId == null ? "" : sessionId);
            event.put("tinyStatus", status == null ? "" : status);
            event.put("tinyConnected", connected);
        } catch (Exception ignored) {
            return;
        }

        WebView view = commandWebView;
        if (view == null) return;
        String script = "window.omepikyaUi && window.omepikyaUi.handleNativeEvent("
                + event.toString() + ");";
        view.post(() -> {
            if (commandWebView != null) {
                commandWebView.evaluateJavascript(script, null);
            }
        });
    }

    private JSONObject createProactiveSettingsSnapshot() {
        JSONObject result = new JSONObject();
        try {
            ProactiveSettings settings = new ProactiveSettings(this);
            result.put("enabled", settings.isEnabled());
            result.put("behavior", settings.isBehaviorSuggestionsEnabled());
            result.put("context", settings.isContextSuggestionsEnabled());
            result.put("automation", settings.isAutomationSuggestionsEnabled());
            result.put("confirmSensitive", settings.shouldConfirmSensitiveActions());
            result.put("cooldownMillis", settings.getCooldown());
        } catch (Exception ignored) {
            // An empty snapshot keeps the rest of the UI available.
        }
        return result;
    }

    private void loadUiForIntent(Intent intent) {
        if (commandWebView == null) return;
        String screen = intent == null ? "" : intent.getStringExtra(EXTRA_INITIAL_VIEW);
        if (screen == null) screen = "";

        boolean allowed = "home".equals(screen)
                || "command".equals(screen)
                || "screenTime".equals(screen)
                || "focus".equals(screen)
                || "focusTimer".equals(screen)
                || "focusSchedule".equals(screen)
                || "history".equals(screen)
                || "automations".equals(screen)
                || "help".equals(screen)
                || "proactiveSettings".equals(screen)
                || "tiny".equals(screen)
                || "activity".equals(screen);

        String url = "https://appassets.androidplatform.net/assets/astryx-ui/index.html";
        if (allowed) {
            url += "?screen=" + Uri.encode(screen);
        }
        commandWebView.loadUrl(url);
    }

    private void requestOrStartFocusSession(int durationMinutes) {
        if (!FocusSessionFormatter.isAllowedDuration(durationMinutes)) {
            Toast.makeText(this, "Choose a focus duration from 1 to 180 minutes.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            pendingFocusStartMinutes = durationMinutes;
            pendingScheduleDaysMask = -1;
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    FOCUS_NOTIFICATIONS_REQUEST_CODE
            );
            return;
        }

        startFocusSessionNow(durationMinutes, true);
    }

    private void startFocusSessionNow(int durationMinutes, boolean notificationsAllowed) {
        boolean started = FocusToolsController.startSession(this, durationMinutes);
        if (!started) {
            Toast.makeText(
                    this,
                    "A focus session may already be running, or the timer could not start.",
                    Toast.LENGTH_LONG
            ).show();
        } else if (!notificationsAllowed) {
            Toast.makeText(
                    this,
                    "Focus is running, but Android may hide the completion notification.",
                    Toast.LENGTH_LONG
            ).show();
        } else {
            Toast.makeText(this, "Focus session started.", Toast.LENGTH_SHORT).show();
        }
        publishUiSnapshot();
    }

    private void requestOrSaveFocusSchedule(
            int daysMask,
            int hour,
            int minute,
            int durationMinutes
    ) {
        if (!FocusScheduleCalculator.isValid(daysMask, hour, minute, durationMinutes)) {
            Toast.makeText(
                    this,
                    "Choose at least one day and a valid time and duration.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            pendingFocusStartMinutes = -1;
            pendingScheduleDaysMask = daysMask;
            pendingScheduleHour = hour;
            pendingScheduleMinute = minute;
            pendingScheduleDurationMinutes = durationMinutes;
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    FOCUS_NOTIFICATIONS_REQUEST_CODE
            );
            return;
        }

        saveFocusScheduleNow(daysMask, hour, minute, durationMinutes, true);
    }

    private void saveFocusScheduleNow(
            int daysMask,
            int hour,
            int minute,
            int durationMinutes,
            boolean notificationsAllowed
    ) {
        boolean saved = FocusToolsController.saveSchedule(
                this, daysMask, hour, minute, durationMinutes
        );
        if (!saved) {
            Toast.makeText(this, "Couldn't save the weekly focus schedule.",
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(
                    this,
                    notificationsAllowed
                            ? "Weekly focus schedule saved."
                            : "Schedule saved. Android may hide completion notifications.",
                    Toast.LENGTH_LONG
            ).show();
        }
        publishUiSnapshot();
    }

    private void openNotificationPolicySettings() {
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

    private void openHelp() {

        Intent intent =
                new Intent(
                        this,
                        HelpActivity.class
                );

        startActivity(
                intent
        );
    }

    private void handleAutomationIntent(
            Intent intent
    ) {

        if (intent == null) {
            return;
        }

        String command =
                intent.getStringExtra(
                        AutomationReceiver.EXTRA_COMMAND
                );

        if (command == null
                || command.trim().isEmpty()) {

            return;
        }

        commandView.setCommand(
                command
        );

        boolean autoExecute =
                intent.getBooleanExtra(
                        AutomationReceiver.EXTRA_AUTO_EXECUTE,
                        false
                );

        if (autoExecute) {

            /*
             * Scheduled commands are not voice commands.
             */
            lastCommandCameFromVoice = false;
            waitingForVoiceConfirmation = false;

            commandView.setResult(
                    "Scheduled command is executing..."
            );

            onExecuteCommand(
                    command
            );

        } else {

            commandView.setResult(
                    "Scheduled command ready."
            );
        }
    }

    @Override
    public void onTinyChatRequested() {
        navigateAstryxTo("tiny");
    }

    @Override
    public void onExecuteCommand(
            String command
    ) {

        if (command == null
                || command.trim().isEmpty()) {

            return;
        }

        /*
         * This callback normally comes from the text command
         * field / EXECUTE button.
         *
         * A microphone command uses onCommandReceived()
         * which explicitly marks the command as voice-originated.
         */
        if (!lastCommandCameFromVoice) {

            waitingForVoiceConfirmation = false;
        }

        SafetyDecision safetyDecision =
                safetyGuard.check(
                        command
                );

        if (!safetyDecision.isAllowed()) {

            commandView.setResult(
                    "Command blocked: "
                            + safetyDecision.getReason()
            );

            return;
        }

        if (safetyDecision.requiresConfirmation()) {

            showSafetyConfirmation(
                    command,
                    safetyDecision
            );

            return;
        }

        submitCommandAfterChecks(
                command
        );
    }

    private void submitCommandAfterChecks(
            String command
    ) {

        if (command == null
                || command.trim().isEmpty()) {

            return;
        }

        if (needsContactPermission(
                command
        )) {

            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_CONTACTS
            ) != PackageManager.PERMISSION_GRANTED) {

                pendingCommunicationCommand =
                        command;

                ActivityCompat.requestPermissions(
                        this,
                        new String[]{
                                Manifest.permission.READ_CONTACTS
                        },
                        CONTACTS_REQUEST_CODE
                );

                commandView.setResult(
                        "Contacts permission is required to find people by name."
                );

                return;
            }
        }

        executeCommand(
                command
        );
    }

    private void executeCommand(
            String command
    ) {

        if (command == null
                || command.trim().isEmpty()) {

            return;
        }

        final String originalCommand =
                command.trim();

        lastSubmittedCommand =
                originalCommand;

        commandView.setExecutionActive(
                true
        );

        commandView.resetExecutionPresentation();

        commandView.setResult(
                "Processing command..."
        );

        new Thread(() -> {

            String resolvedCommand =
                    originalCommand;

            CommandResult result = null;

            try {

                /*
                 * Confirmation replies must go directly to
                 * CommandBrain.
                 *
                 * Do not allow proactive/context follow-up
                 * resolution to rewrite YES/NO.
                 */
                boolean confirmationReply =
                        commandBrain.isAwaitingConfirmation()
                                && isConfirmationReply(
                                originalCommand
                        );

                if (!confirmationReply
                        && proactiveAssistant != null) {

                    resolvedCommand =
                            proactiveAssistant.resolveFollowUp(
                                    originalCommand
                            );
                }

                if (resolvedCommand == null
                        || resolvedCommand.trim().isEmpty()) {

                    resolvedCommand =
                            originalCommand;
                }

                final String commandForBrain =
                        resolvedCommand;

                result =
                        commandBrain.process(
                                commandForBrain
                        );

                final CommandResult finalResult =
                        result;

                final String finalCommand =
                        commandForBrain;

                runOnUiThread(() -> {

                    if (finalResult == null) {

                        commandView.setResult(
                                "No result returned."
                        );

                        return;
                    }

                    String message =
                            finalResult.getMessage();

                    if (message == null
                            || message.trim().isEmpty()) {

                        message =
                                finalResult.isSuccess()
                                        ? "Command completed."
                                        : "Command failed.";
                    }

                    boolean awaitingConfirmation =
                            commandBrain.isAwaitingConfirmation();

                    /*
                     * Do not record a command as a completed
                     * proactive interaction while the Brain is
                     * still waiting for confirmation.
                     */
                    if (proactiveAssistant != null
                            && !awaitingConfirmation) {

                        proactiveAssistant.recordCommand(
                                finalCommand,
                                commandBrain.getContextEngine()
                                        .getLastIntent(),
                                commandBrain.getContextEngine()
                                        .getLastAction(),
                                commandBrain.getContextEngine()
                                        .getLastEntity(),
                                finalResult.isSuccess(),
                                message
                        );
                    }

                    commandView.setResult(
                            message
                    );

                    commandView.clearCommandInput();

                    commandView.setConfirmationRequired(
                            awaitingConfirmation
                    );

                    lastSpokenMessage =
                            message;

                    try {

                        commandView.setInterpretation(
                                commandBrain.getContextEngine()
                                        .getLastIntent(),
                                commandBrain.getContextEngine()
                                        .getLastAction(),
                                commandBrain.getContextEngine()
                                        .getLastEntity()
                        );

                    } catch (Exception ignored) {
                    }

                    /*
                     * If the Brain is waiting for confirmation
                     * and the original command came from voice,
                     * remember that we must automatically listen
                     * after TTS finishes.
                     */
                    if (awaitingConfirmation
                            && lastCommandCameFromVoice) {

                        waitingForVoiceConfirmation =
                                true;

                    } else {

                        waitingForVoiceConfirmation =
                                false;
                    }

                    /*
                     * Speak the result.
                     */
                    if (voiceEngine != null
                            && voiceEngine.isTextToSpeechReady()) {

                        textToSpeechActive =
                                true;

                        voiceEngine.speak(
                                message
                        );

                    } else {

                        textToSpeechActive =
                                false;

                        /*
                         * If TTS isn't available, do not leave
                         * a voice confirmation waiting forever.
                         */
                        if (awaitingConfirmation
                                && lastCommandCameFromVoice) {

                            waitingForVoiceConfirmation =
                                    false;

                            startConfirmationListening();
                        }
                    }

                    mainHandler.postDelayed(
                            () -> {

                                if (proactiveAssistant != null
                                        && executionControlCenter != null
                                        && !executionControlCenter.isActive()) {

                                    proactiveAssistant.check();
                                }

                            },
                            1500L
                    );
                });

            } catch (Exception e) {

                final String error =
                        e.getMessage() == null
                                || e.getMessage()
                                .trim()
                                .isEmpty()
                                ? "Command execution failed."
                                : e.getMessage().trim();

                if (proactiveAssistant != null) {

                    proactiveAssistant.recordCommand(
                            resolvedCommand,
                            null,
                            null,
                            null,
                            false,
                            error
                    );
                }

                runOnUiThread(() ->
                        commandView.setResult(
                                error
                        )
                );

            } finally {

                final ExecutionResult latest =
                        commandBrain.getLastExecutionResult();

                final ExecutionTrace trace =
                        commandBrain.getLastExecutionTrace();

                boolean awaitingConfirmation =
                        commandBrain.isAwaitingConfirmation();

                if (!awaitingConfirmation
                        && executionControlCenter != null) {

                    executionControlCenter.complete(
                            latest,
                            trace
                    );

                } else if (!awaitingConfirmation) {

                    runOnUiThread(() ->
                            commandView.setExecutionActive(
                                    false
                            )
                    );
                }
            }

        }).start();
    }

    private boolean isConfirmationReply(
            String command
    ) {

        if (command == null) {
            return false;
        }

        String value =
                command.trim()
                        .toLowerCase(
                                Locale.getDefault()
                        );

        return value.equals("yes")
                || value.equals("yeah")
                || value.equals("yep")
                || value.equals("go ahead")
                || value.equals("do it")
                || value.equals("okay")
                || value.equals("ok")
                || value.equals("no")
                || value.equals("nope")
                || value.equals("don't")
                || value.equals("cancel")
                || value.equals("stop")
                || value.equals("never mind")
                || value.equals("nevermind");
    }

    private boolean needsContactPermission(
            String command
    ) {

        if (command == null) {

            return false;
        }

        String text =
                command.trim()
                        .toLowerCase();

        return text.startsWith("call ")
                || text.startsWith("phone ")
                || text.startsWith("dial ")
                || text.startsWith("ring ")
                || (
                text.startsWith("give ")
                        && text.contains(" a call")
        )
                || text.startsWith("message ")
                || text.startsWith("text ")
                || text.startsWith("sms ")
                || text.startsWith("send a message to ")
                || text.startsWith("send message to ")
                || text.startsWith("send an sms to ")
                || text.startsWith("send sms to ")
                || text.startsWith("send whatsapp message to ")
                || text.startsWith("send a whatsapp message to ")
                || text.startsWith("whatsapp ");
    }

    @Override
    public void onCancelExecution() {

        if (executionControlCenter == null
                || !executionControlCenter.isActive()) {

            commandView.setResult(
                    "No active execution to cancel."
            );

            return;
        }

        executionControlCenter.cancel();

        commandView.setResult(
                "Cancellation requested..."
        );
    }

    @Override
    public void onPlanRequested(
            String command
    ) {

        if (command == null
                || command.trim().isEmpty()) {

            return;
        }

        new Thread(() -> {

            CommandPlan plan = null;

            try {

                plan =
                        commandBrain
                                .getIntelligentPlanner()
                                .plan(command);

            } catch (Exception ignored) {
            }

            final CommandPlan finalPlan =
                    plan;

            runOnUiThread(() ->
                    showPlanPreview(
                            finalPlan,
                            command
                    )
            );

        }).start();
    }

    private void showPlanPreview(
            CommandPlan plan,
            String command
    ) {

        if (plan == null
                || plan.getSteps().isEmpty()) {

            new AlertDialog.Builder(this)
                    .setTitle(
                            "Plan Preview"
                    )
                    .setMessage(
                            "No multi-step plan was generated. "
                                    + "The command can still be executed normally."
                    )
                    .setPositiveButton(
                            "OK",
                            null
                    )
                    .show();

            return;
        }

        StringBuilder text =
                new StringBuilder();

        int index = 1;

        for (CommandStep step :
                plan.getSteps()) {

            if (step == null) {
                continue;
            }

            text.append(index++)
                    .append(". ")
                    .append(step.getCommand())
                    .append("\n");
        }

        new AlertDialog.Builder(this)
                .setTitle(
                        "Plan Preview"
                )
                .setMessage(
                        text.toString().trim()
                )
                .setNegativeButton(
                        "CLOSE",
                        null
                )
                .setPositiveButton(
                        "EXECUTE",
                        (dialog, which) ->
                                onExecuteCommand(
                                        command
                                )
                )
                .show();
    }

    @Override
    public void onExecutionDetailsRequested() {

        showExecutionDetails();
    }

    @Override
    public void onRetryRequested() {

        if (lastSubmittedCommand == null
                || lastSubmittedCommand
                .trim()
                .isEmpty()) {

            commandView.setResult(
                    "There is no command to retry."
            );

            return;
        }

        /*
         * Retry from the UI is a normal manual action.
         */
        lastCommandCameFromVoice =
                false;

        waitingForVoiceConfirmation =
                false;

        onExecuteCommand(
                lastSubmittedCommand
        );
    }

    @Override
    public void onConfirmationAccepted() {

        /*
         * The existing on-screen CONFIRM button.
         *
         * Keep the voice-origin flag intact because the
         * pending command may have originally come from voice.
         */
        commandView.setConfirmationRequired(
                false
        );

        commandView.setResult(
                "Confirmation accepted. Executing..."
        );

        waitingForVoiceConfirmation =
                false;

        executeCommand(
                "yes"
        );
    }

    @Override
    public void onConfirmationRejected() {

        /*
         * The existing on-screen CANCEL button.
         */
        commandView.setConfirmationRequired(
                false
        );

        commandView.setResult(
                "Confirmation rejected. Command cancelled."
        );

        waitingForVoiceConfirmation =
                false;

        executeCommand(
                "no"
        );
    }

    @Override
    public void onProactiveSuggestionAccepted(
            String command
    ) {

        if (proactiveAssistant != null) {

            proactiveAssistant.dismissSuggestion();
        }

        if (command == null
                || command.trim().isEmpty()) {

            commandView.setResult(
                    "This suggestion has no executable command."
            );

            return;
        }

        /*
         * Proactive suggestions are not microphone commands.
         */
        lastCommandCameFromVoice =
                false;

        waitingForVoiceConfirmation =
                false;

        commandView.setCommand(
                command
        );

        onExecuteCommand(
                command
        );
    }

    @Override
    public void onProactiveSuggestionDismissed() {

        if (proactiveAssistant != null) {

            proactiveAssistant.dismissSuggestion();
        }
    }

    @Override
    public void onProactiveSettingsRequested() {
        navigateAstryxTo("proactiveSettings");
    }

    private void showSafetyConfirmation(
            String command,
            SafetyDecision decision
    ) {

        String risk =
                decision.getRisk() == null
                        ? "ELEVATED"
                        : decision.getRisk().name();

        new AlertDialog.Builder(this)
                .setTitle(
                        "Confirmation Required"
                )
                .setMessage(
                        "Risk: "
                                + risk
                                + "\n\n"
                                + decision.getReason()
                                + "\n\nCommand:\n"
                                + command
                )
                .setNegativeButton(
                        "CANCEL",
                        (dialog, which) ->
                                commandView.setResult(
                                        "Command cancelled before execution."
                                )
                )
                .setPositiveButton(
                        "CONFIRM",
                        (dialog, which) ->
                                submitCommandAfterChecks(
                                        command
                                )
                )
                .show();
    }

    private void showExecutionDetails() {

        ExecutionTrace trace =
                commandBrain == null
                        ? null
                        : commandBrain.getLastExecutionTrace();

        ExecutionResult result =
                commandBrain == null
                        ? null
                        : commandBrain.getLastExecutionResult();

        if (trace == null) {

            new AlertDialog.Builder(this)
                    .setTitle(
                            "Execution Details"
                    )
                    .setMessage(
                            "No execution trace is available yet."
                    )
                    .setPositiveButton(
                            "CLOSE",
                            null
                    )
                    .show();

            return;
        }

        StringBuilder details =
                new StringBuilder();

        details.append(
                "Execution ID\n"
        )
                .append(
                        trace.getExecutionId()
                )
                .append("\n\n");

        details.append(
                "Command\n"
        )
                .append(
                        trace.getCommand()
                )
                .append("\n\n");

        details.append(
                "State\n"
        )
                .append(
                        trace.getState()
                )
                .append("\n\n");

        details.append(
                "Attempts\n"
        )
                .append(
                        trace.getAttemptCount()
                )
                .append("\n\n");

        details.append(
                "Duration\n"
        )
                .append(
                        trace.getDurationMs()
                )
                .append(
                        " ms\n\n"
                );

        if (result != null) {

            details.append(
                    "Result\n"
            )
                    .append(
                            result.getMessage()
                    )
                    .append("\n\n");
        }

        details.append(
                "Execution Trace\n"
        );

        List<String> events =
                trace.getEvents();

        if (events == null
                || events.isEmpty()) {

            details.append(
                    "No trace events."
            );

        } else {

            for (String event :
                    events) {

                details.append(
                        event
                )
                        .append("\n");
            }
        }

        new AlertDialog.Builder(this)
                .setTitle(
                        "Execution Details"
                )
                .setMessage(
                        details.toString()
                )
                .setPositiveButton(
                        "CLOSE",
                        null
                )
                .setNeutralButton(
                        "RETRY",
                        (dialog, which) ->
                                onRetryRequested()
                )
                .show();
    }

    @Override
    public void onHistoryRequested() {
        navigateAstryxTo("history");
    }

    @Override
    public void onAutomationsRequested() {
        navigateAstryxTo("automations");
    }

    @Override
    public void onHelpRequested() {
        navigateAstryxTo("help");
    }

    @Override
    public void onScreenTimeRequested() {
        navigateAstryxTo("screenTime");
    }

    @Override
    public void onFocusRequested() {
        navigateAstryxTo("focus");
    }

    private void showExecutionHistory() {

        if (commandBrain == null
                || commandBrain.getExecutionHistory()
                == null) {

            new AlertDialog.Builder(this)
                    .setTitle(
                            "Command History"
                    )
                    .setMessage(
                            "No command history is available yet."
                    )
                    .setPositiveButton(
                            "OK",
                            null
                    )
                    .show();

            return;
        }

        List<ExecutionResult> results =
                commandBrain
                        .getExecutionHistory()
                        .getRecent(20);

        if (results == null
                || results.isEmpty()) {

            new AlertDialog.Builder(this)
                    .setTitle(
                            "Command History"
                    )
                    .setMessage(
                            "No commands have been executed yet."
                    )
                    .setPositiveButton(
                            "OK",
                            null
                    )
                    .show();

            return;
        }

        StringBuilder text =
                new StringBuilder();

        DateFormat timeFormat =
                DateFormat.getDateTimeInstance(
                        DateFormat.SHORT,
                        DateFormat.SHORT,
                        Locale.getDefault()
                );

        for (
                int i = results.size() - 1;
                i >= 0;
                i--
        ) {

            ExecutionResult result =
                    results.get(i);

            if (result == null) {
                continue;
            }

            text.append(
                    result.isSuccess()
                            ? "✓ "
                            : "✕ "
            )
                    .append(
                            result.getCommand()
                    )
                    .append("\n")
                    .append(
                            timeFormat.format(
                                    result.getTimestamp()
                            )
                    )
                    .append(" — ")
                    .append(
                            result.getMessage() == null
                                    ? "No result"
                                    : result.getMessage()
                    )
                    .append("\n\n");
        }

        new AlertDialog.Builder(this)
                .setTitle(
                        "Recent Commands"
                )
                .setMessage(
                        text.toString().trim()
                )
                .setPositiveButton(
                        "CLOSE",
                        null
                )
                .show();
    }

    private void showAutomations() {

        if (automationCore == null) {

            new AlertDialog.Builder(this)
                    .setTitle(
                            "Automations"
                    )
                    .setMessage(
                            "Automation Core is unavailable."
                    )
                    .setPositiveButton(
                            "OK",
                            null
                    )
                    .show();

            return;
        }

        List<AutomationTask> tasks =
                automationCore.getTasks();

        if (tasks == null
                || tasks.isEmpty()) {

            new AlertDialog.Builder(this)
                    .setTitle(
                            "Automations"
                    )
                    .setMessage(
                            "No scheduled automations found."
                    )
                    .setPositiveButton(
                            "OK",
                            null
                    )
                    .show();

            return;
        }

        StringBuilder text =
                new StringBuilder();

        DateFormat timeFormat =
                DateFormat.getDateTimeInstance(
                        DateFormat.SHORT,
                        DateFormat.SHORT,
                        Locale.getDefault()
                );

        for (AutomationTask task :
                tasks) {

            if (task == null) {
                continue;
            }

            text.append(
                    task.isEnabled()
                            ? "● "
                            : "○ "
            )
                    .append(
                            task.getName()
                    )
                    .append("\n")
                    .append(
                            "Command: "
                    )
                    .append(
                            task.getCommand()
                    )
                    .append("\n")
                    .append(
                            "Status: "
                    )
                    .append(
                            task.getStatus()
                    )
                    .append("\n")
                    .append(
                            "Runs at: "
                    )
                    .append(
                            timeFormat.format(
                                    task.getTriggerTime()
                            )
                    )
                    .append("\n\n");
        }

        new AlertDialog.Builder(this)
                .setTitle(
                        "Scheduled Automations"
                )
                .setMessage(
                        text.toString().trim()
                )
                .setPositiveButton(
                        "CLOSE",
                        null
                )
                .show();
    }

    @Override
    public void onVoiceRequested() {

        if (voiceEngine == null) {

            commandView.setResult(
                    "Voice recognition is unavailable."
            );

            return;
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
        ) != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{
                            Manifest.permission.RECORD_AUDIO
                    },
                    MICROPHONE_REQUEST_CODE
            );

            return;
        }

        /*
         * This is an explicit microphone request from
         * the user, so reset the previous confirmation
         * state before starting a fresh recognition session.
         */
        waitingForVoiceConfirmation =
                false;

        startVoiceRecognition();
    }

    private void startVoiceRecognition() {

        if (voiceEngine == null) {
            return;
        }

        try {

            commandView.setResult(
                    "Listening..."
            );

            voiceEngine.startListening();

        } catch (Exception e) {

            commandView.setResult(
                    "Voice recognition is unavailable."
            );
        }
    }

    /**
     * Automatically starts microphone recognition for
     * a pending YES/NO confirmation.
     *
     * This is the missing link that caused the problem
     * shown in the screenshot.
     */
    private void startConfirmationListening() {

        if (voiceEngine == null) {
            return;
        }

        if (commandBrain == null
                || !commandBrain.isAwaitingConfirmation()) {

            return;
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
        ) != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{
                            Manifest.permission.RECORD_AUDIO
                    },
                    MICROPHONE_REQUEST_CODE
            );

            return;
        }

        /*
         * SpeechRecognizer operations are dispatched
         * on Android's main thread.
         */
        mainHandler.post(() -> {

            if (isFinishing()) {
                return;
            }

            if (commandBrain == null
                    || !commandBrain.isAwaitingConfirmation()) {

                return;
            }

            try {

                commandView.setResult(
                        "Listening for YES or NO..."
                );

                voiceEngine.startListening();

            } catch (Exception e) {

                commandView.setResult(
                        "I couldn't start confirmation listening. "
                                + "Please tap VOICE and say yes or no."
                );
            }
        });
    }

    @Override
    public void onListening() {

        /*
         * A new recognition session has started.
         * Therefore the TTS completion state is no
         * longer active.
         */
        textToSpeechActive =
                false;

        commandView.setResult(
                waitingForVoiceConfirmation
                        ? "Listening for YES or NO..."
                        : "Listening..."
        );
    }

    @Override
    public void onCommandReceived(
            String command
    ) {

        if (command == null
                || command.trim().isEmpty()) {

            return;
        }

        /*
         * CRITICAL:
         *
         * Mark this command as voice-originated BEFORE
         * passing it into the normal command pipeline.
         *
         * If the Brain requests confirmation, the TTS
         * completion callback will then automatically
         * start another recognition session.
         */
        lastCommandCameFromVoice =
                true;

        commandView.setCommand(
                command
        );

        onExecuteCommand(
                command
        );
    }

    @Override
    public void onSpeechError(
            String error
    ) {

        textToSpeechActive =
                false;

        /*
         * If the Brain is waiting for confirmation,
         * give a confirmation-specific recovery message.
         */
        if (commandBrain != null
                && commandBrain.isAwaitingConfirmation()) {

            waitingForVoiceConfirmation =
                    true;

            commandView.setResult(
                    "I didn't catch that. "
                            + "Please say YES or NO, or tap VOICE."
            );

            return;
        }

        if (error == null
                || error.trim().isEmpty()) {

            commandView.setResult(
                    "Voice recognition failed."
            );

            return;
        }

        commandView.setResult(
                error
        );
    }

    @Override
    public void onSpeaking() {

        textToSpeechActive =
                true;

        commandView.setVoiceSpeaking(
                true
        );
    }

    @Override
    public void onVoiceComplete() {

        /*
         * VoiceEngine uses this callback for both:
         *
         * 1. Speech-recognition completion
         * 2. Text-to-speech completion
         *
         * Only TTS completion should trigger the
         * automatic confirmation listener.
         */
        if (!textToSpeechActive) {

            return;
        }

        textToSpeechActive =
                false;

        if (lastSpokenMessage != null
                && !lastSpokenMessage.trim().isEmpty()) {

            commandView.setResult(
                    lastSpokenMessage
            );
        }

        /*
         * The confirmation prompt has finished speaking.
         *
         * Now automatically listen for YES/NO.
         */
        if (waitingForVoiceConfirmation
                && commandBrain != null
                && commandBrain.isAwaitingConfirmation()) {

            waitingForVoiceConfirmation =
                    false;

            startConfirmationListening();
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults
    ) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode
                == MICROPHONE_REQUEST_CODE) {

            if (grantResults.length > 0
                    && grantResults[0]
                    == PackageManager.PERMISSION_GRANTED) {

                /*
                 * If the permission was requested while
                 * waiting for YES/NO, resume confirmation
                 * listening. Otherwise start normal voice
                 * recognition.
                 */
                if (commandBrain != null
                        && commandBrain.isAwaitingConfirmation()) {

                    startConfirmationListening();

                } else {

                    startVoiceRecognition();
                }

            } else {

                Toast.makeText(
                        this,
                        "Microphone permission is required for voice commands.",
                        Toast.LENGTH_LONG
                ).show();

                commandView.setResult(
                        "Microphone permission denied."
                );

                waitingForVoiceConfirmation =
                        false;
            }

            return;
        }

        if (requestCode == FOCUS_NOTIFICATIONS_REQUEST_CODE) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (pendingFocusStartMinutes > 0) {
                int minutes = pendingFocusStartMinutes;
                pendingFocusStartMinutes = -1;
                startFocusSessionNow(minutes, granted);
            } else if (pendingScheduleDaysMask >= 0) {
                int days = pendingScheduleDaysMask;
                int hour = pendingScheduleHour;
                int minute = pendingScheduleMinute;
                int duration = pendingScheduleDurationMinutes;
                pendingScheduleDaysMask = -1;
                pendingScheduleHour = -1;
                pendingScheduleMinute = -1;
                pendingScheduleDurationMinutes = -1;
                saveFocusScheduleNow(days, hour, minute, duration, granted);
            }
            return;
        }

        if (requestCode
                == CONTACTS_REQUEST_CODE) {

            if (grantResults.length > 0
                    && grantResults[0]
                    == PackageManager.PERMISSION_GRANTED) {

                if (pendingCommunicationCommand
                        != null
                        && !pendingCommunicationCommand
                        .trim()
                        .isEmpty()) {

                    String command =
                            pendingCommunicationCommand;

                    pendingCommunicationCommand =
                            null;

                    commandView.setCommand(
                            command
                    );

                    executeCommand(
                            command
                    );
                }

            } else {

                pendingCommunicationCommand =
                        null;

                Toast.makeText(
                        this,
                        "Contacts permission is required to find people by name.",
                        Toast.LENGTH_LONG
                ).show();

                commandView.setResult(
                        "Contacts permission denied."
                );
            }
        }
    }

    @Override
    protected void onSaveInstanceState(
            @NonNull Bundle outState
    ) {

        super.onSaveInstanceState(
                outState
        );

        if (commandView != null) {

            outState.putString(
                    "command_input",
                    commandView.getCommand()
            );
        }

        outState.putString(
                "last_submitted_command",
                lastSubmittedCommand
        );

        outState.putString(
                "pending_communication_command",
                pendingCommunicationCommand
        );

        outState.putBoolean(
                "last_command_came_from_voice",
                lastCommandCameFromVoice
        );

        outState.putBoolean(
                "waiting_for_voice_confirmation",
                waitingForVoiceConfirmation
        );
    }

    @Override
    protected void onPause() {
        if (commandWebView != null) {
            commandWebView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {

        /*
         * Stop any pending confirmation-listening callback.
         */
        waitingForVoiceConfirmation =
                false;

        textToSpeechActive =
                false;

        mainHandler.removeCallbacksAndMessages(
                null
        );

        if (executionControlCenter != null) {

            executionControlCenter.destroy();

            executionControlCenter =
                    null;
        }

        if (voiceEngine != null) {

            voiceEngine.shutdown();

            voiceEngine =
                    null;
        }

        if (tinyChatService != null) {
            tinyChatService.shutdown();
            tinyChatService = null;
        }

        if (commandWebView != null) {
            commandWebView.removeJavascriptInterface("OmepikyaAndroid");
            commandWebView.stopLoading();
            if (commandWebView.getParent() instanceof ViewGroup) {
                ((ViewGroup) commandWebView.getParent()).removeView(commandWebView);
            }
            commandWebView.setWebViewClient(null);
            commandWebView.destroy();
            commandWebView = null;
        }
        webViewAssetLoader = null;

        super.onDestroy();
    }
}