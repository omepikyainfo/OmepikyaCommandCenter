package com.omepikya.commandcenter;

import android.Manifest;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.omepikya.commandcenter.automation.AutomationCore;
import com.omepikya.commandcenter.automation.AutomationReceiver;
import com.omepikya.commandcenter.automation.AutomationTask;
import com.omepikya.commandcenter.automation.ProactiveAssistant;
import com.omepikya.commandcenter.core.CommandBrain;
import com.omepikya.commandcenter.core.CommandResult;
import com.omepikya.commandcenter.execution.ExecutionControlCenter;
import com.omepikya.commandcenter.execution.ExecutionEvent;
import com.omepikya.commandcenter.execution.ExecutionHistory;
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

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity
        extends AppCompatActivity
        implements CommandView.Listener,
        VoiceEngine.Listener {

    private static final int MICROPHONE_REQUEST_CODE =
            2001;

    private static final int CONTACTS_REQUEST_CODE =
            2002;

    private CommandBrain commandBrain;

    private CommandView commandView;

    private VoiceEngine voiceEngine;

    private AutomationCore automationCore;

    private ProactiveAssistant proactiveAssistant;

    private String pendingCommunicationCommand;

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

        root.addView(
                commandView.getView(),
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        0,
                        1.0f
                )
        );

        setContentView(
                root
        );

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
    public void onFocusRequested() {
        startActivity(new Intent(this, FocusActivity.class));
    }

    @Override
    public void onInsightsRequested() {
        startActivity(new Intent(this, InsightsActivity.class));
    }

    @Override
    public void onTinyChatRequested() {
        startActivity(new Intent(this, TinyChatActivity.class));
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

    private void showPlanPreview(CommandPlan plan, String command) {
        DialogPanel panel = createDialogPanel(
                "Plan preview",
                "Review the steps before the command runs."
        );
        if (plan == null || plan.getSteps() == null || plan.getSteps().isEmpty()) {
            addEmptyState(panel.body, "No multi-step plan",
                    "This command can still be executed normally. No separate step-by-step plan was needed.");
            return;
        }
        addInfoCard(panel.body, "COMMAND", safeText(command),
                "Review the original command before continuing.");
        addPanelSectionTitle(panel.body, "Execution steps",
                "The command will be processed in this order.");
        int index = 1;
        for (CommandStep step : plan.getSteps()) {
            if (step == null) continue;
            LinearLayout card = createPanelCard();
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            TextView number = panelText(String.format(Locale.getDefault(), "%02d", index++),
                    12, UI_ACCENT, Typeface.BOLD);
            number.setGravity(Gravity.CENTER);
            number.setBackground(roundShape(0xFFEAF0FF, dp(12)));
            card.addView(number, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView text = panelText(safeText(step.getCommand()), 14, UI_INK, Typeface.BOLD);
            text.setLineSpacing(dp(2), 1.05f);
            LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1);
            textParams.leftMargin = dp(12);
            card.addView(text, textParams);
            addPanelCard(panel.body, card);
        }
        Button execute = actionButton("Run this command", UI_ACCENT, Color.WHITE);
        panel.body.addView(execute, panelParams(12, 0));
        execute.setOnClickListener(v -> {
            panel.dialog.dismiss();
            onExecuteCommand(command);
        });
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

        Intent intent =
                new Intent(
                        this,
                        ProactiveSettingsActivity.class
                );

        startActivity(
                intent
        );
    }

    private void showSafetyConfirmation(
            String command,
            SafetyDecision decision
    ) {
        String risk = decision.getRisk() == null
                ? "ELEVATED"
                : decision.getRisk().name();

        DialogPanel panel = createDialogPanel(
                "Confirmation required",
                "Omepikya is pausing before a sensitive action."
        );

        LinearLayout warning = createPanelCard();
        warning.setBackground(roundShapeWithBorder(0xFFFFF5E8, 0xFFF4D8AE, dp(17)));
        TextView riskLabel = panelText("RISK LEVEL  ·  " + risk, 10, 0xFF9A5A00, Typeface.BOLD);
        riskLabel.setLetterSpacing(0.09f);
        warning.addView(riskLabel);

        TextView reason = panelText(
                safeText(decision.getReason()),
                14,
                0xFF6F4B21,
                Typeface.BOLD
        );
        reason.setLineSpacing(dp(2), 1.05f);
        warning.addView(reason, panelParams(7, 0));
        addPanelCard(panel.body, warning);

        addInfoCard(
                panel.body,
                "COMMAND REQUESTED",
                safeText(command),
                "Nothing has been executed yet."
        );

        TextView note = panelText(
                "Only continue if you understand and intend this action. You can cancel without changing anything.",
                12,
                UI_MUTED,
                Typeface.NORMAL
        );
        note.setLineSpacing(dp(2), 1.05f);
        panel.body.addView(note, panelParams(10, 0));

        Button cancel = actionButton("Cancel action", 0xFFF0F3F8, UI_INK);
        Button confirm = actionButton("Confirm and continue", UI_ACCENT, Color.WHITE);
        panel.body.addView(cancel, panelParams(16, 0));
        panel.body.addView(confirm, panelParams(8, 0));

        cancel.setOnClickListener(v -> {
            panel.dialog.dismiss();
            commandView.setResult("Command cancelled before execution.");
        });
        confirm.setOnClickListener(v -> {
            panel.dialog.dismiss();
            submitCommandAfterChecks(command);
        });
    }

    private void showExecutionDetails() {
        ExecutionTrace trace = commandBrain == null ? null : commandBrain.getLastExecutionTrace();
        ExecutionResult result = commandBrain == null ? null : commandBrain.getLastExecutionResult();
        DialogPanel panel = createDialogPanel(
                "Execution details",
                "A transparent view of the most recent command."
        );
        if (trace == null) {
            addEmptyState(panel.body, "No execution yet",
                    "Run a command from the home screen. Its state, attempts, duration and event timeline will appear here.");
            return;
        }

        String state = trace.getState() == null ? "UNKNOWN" : trace.getState().name();
        addMetricsRow(panel.body, new String[][]{
                {"STATE", state},
                {"ATTEMPTS", String.valueOf(trace.getAttemptCount())},
                {"DURATION", formatDuration(trace.getDurationMs())}
        });
        addInfoCard(panel.body, "COMMAND", safeText(trace.getCommand()),
                "Execution ID: " + safeText(trace.getExecutionId()));
        if (result != null) {
            addInfoCard(panel.body,
                    result.isSuccess() ? "RESULT · SUCCESS" : "RESULT · NEEDS ATTENTION",
                    safeText(result.getMessage()),
                    "Recorded " + formatTimestamp(result.getTimestamp()));
        }

        Button copyId = actionButton("Copy execution ID", 0xFFEAF0FF, UI_ACCENT);
        panel.body.addView(copyId, panelParams(10, 0));
        copyId.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("Execution ID", trace.getExecutionId()));
                Toast.makeText(this, "Execution ID copied.", Toast.LENGTH_SHORT).show();
            }
        });

        addPanelSectionTitle(panel.body, "Execution timeline",
                "Events are shown in the order they were recorded.");
        List<String> events = trace.getEvents();
        if (events == null || events.isEmpty()) {
            addEmptyState(panel.body, "No trace events", "No event details were recorded.");
        } else {
            for (int i = 0; i < events.size(); i++) {
                LinearLayout card = createPanelCard();
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.TOP);
                TextView dot = panelText("•", 22,
                        i == events.size() - 1 ? UI_ACCENT : 0xFF91A0B8, Typeface.BOLD);
                card.addView(dot, new LinearLayout.LayoutParams(dp(22), -2));
                TextView event = panelText(safeText(events.get(i)), 12, 0xFF465875, Typeface.NORMAL);
                event.setLineSpacing(dp(2), 1.05f);
                LinearLayout.LayoutParams eventParams = new LinearLayout.LayoutParams(0, -2, 1);
                eventParams.leftMargin = dp(6);
                card.addView(event, eventParams);
                addPanelCard(panel.body, card);
            }
        }

        Button retry = actionButton("Retry last command", 0xFF172642, Color.WHITE);
        panel.body.addView(retry, panelParams(14, 0));
        retry.setEnabled(lastSubmittedCommand != null && !lastSubmittedCommand.trim().isEmpty());
        retry.setOnClickListener(v -> {
            panel.dialog.dismiss();
            onRetryRequested();
        });
    }

    @Override
    public void onHistoryRequested() {

        showExecutionHistory();
    }

    @Override
    public void onAutomationsRequested() {

        showAutomations();
    }

    @Override
    public void onHelpRequested() {

        openHelp();
    }

    private void showExecutionHistory() {
        ExecutionHistory history = commandBrain == null ? null : commandBrain.getExecutionHistory();
        DialogPanel panel = createDialogPanel(
                "Command history",
                "Your recent activity, saved on this device."
        );
        if (history == null) {
            addEmptyState(panel.body, "History unavailable",
                    "The execution history service is not ready.");
            return;
        }

        addMetricsRow(panel.body, new String[][]{
                {"RECORDED", String.valueOf(history.size())},
                {"SUCCEEDED", String.valueOf(history.getSuccessfulCount())},
                {"NEEDS ATTENTION", String.valueOf(history.getFailedCount())}
        });

        EditText search = panelInput("Search commands or results…");
        panel.body.addView(search, panelParams(14, 0));

        HorizontalScrollView filterScroll = new HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filters = new LinearLayout(this);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        filterScroll.addView(filters);
        panel.body.addView(filterScroll, panelParams(10, 0));

        LinearLayout entries = new LinearLayout(this);
        entries.setOrientation(LinearLayout.VERTICAL);
        panel.body.addView(entries, panelParams(10, 0));

        String[] selected = new String[]{"ALL"};
        String[] values = new String[]{"ALL", "SUCCEEDED", "FAILED"};
        Button[] chips = new Button[values.length];
        String[] labels = new String[]{"All", "Succeeded", "Needs attention"};
        for (int i = 0; i < values.length; i++) {
            final String filter = values[i];
            Button chip = actionButton(labels[i], 0xFFF0F3F8, 0xFF52617A);
            chips[i] = chip;
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(-2, dp(44));
            chipParams.rightMargin = dp(7);
            filters.addView(chip, chipParams);
            chip.setOnClickListener(v -> {
                selected[0] = filter;
                updateHistoryFilterButtons(chips, selected[0]);
                renderHistoryEntries(entries, history, search.getText().toString(), selected[0]);
            });
        }
        updateHistoryFilterButtons(chips, selected[0]);
        renderHistoryEntries(entries, history, "", selected[0]);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderHistoryEntries(entries, history, s == null ? "" : s.toString(), selected[0]);
            }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void updateHistoryFilterButtons(Button[] buttons, String selected) {
        String[] values = new String[]{"ALL", "SUCCEEDED", "FAILED"};
        for (int i = 0; i < buttons.length; i++) {
            boolean active = values[i].equals(selected);
            buttons[i].setBackground(roundShape(active ? 0xFFEAF0FF : 0xFFF0F3F8, dp(14)));
            buttons[i].setTextColor(active ? UI_ACCENT : 0xFF52617A);
            buttons[i].setContentDescription((active ? "Selected filter: " : "Filter by ") + values[i]);
        }
    }

    private void renderHistoryEntries(
            LinearLayout target,
            ExecutionHistory history,
            String query,
            String filter
    ) {
        target.removeAllViews();
        List<ExecutionResult> recent = history.getRecent(100);
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        int shown = 0;

        if (recent != null) {
            for (int i = recent.size() - 1; i >= 0; i--) {
                ExecutionResult result = recent.get(i);
                if (result == null) continue;
                if ("SUCCEEDED".equals(filter) && !result.isSuccess()) continue;
                if ("FAILED".equals(filter) && result.isSuccess()) continue;

                String command = safeText(result.getCommand());
                String message = safeText(result.getMessage());
                String id = safeText(result.getExecutionId());
                if (!needle.isEmpty()
                        && !command.toLowerCase(Locale.ROOT).contains(needle)
                        && !message.toLowerCase(Locale.ROOT).contains(needle)
                        && !id.toLowerCase(Locale.ROOT).contains(needle)) {
                    continue;
                }

                LinearLayout card = createPanelCard();
                LinearLayout top = new LinearLayout(this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);
                TextView title = panelText(command, 14, UI_INK, Typeface.BOLD);
                title.setMaxLines(2);
                title.setContentDescription("Command: " + command);
                top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

                TextView status = panelText(result.isSuccess() ? "SUCCESS" : "FAILED",
                        10, result.isSuccess() ? 0xFF16745E : 0xFFB3261E, Typeface.BOLD);
                status.setPadding(dp(8), dp(5), dp(8), dp(5));
                status.setBackground(roundShape(result.isSuccess() ? 0xFFE8F6F1 : 0xFFFFECEC, dp(12)));
                top.addView(status);
                card.addView(top);

                TextView detail = panelText(message, 12, UI_MUTED, Typeface.NORMAL);
                detail.setMaxLines(3);
                detail.setLineSpacing(dp(2), 1.05f);
                card.addView(detail, panelParams(7, 0));

                TextView meta = panelText(
                        formatTimestamp(result.getTimestamp()) + "  ·  "
                                + result.getAttemptCount() + " attempt(s)",
                        10, 0xFF8A97AB, Typeface.NORMAL);
                card.addView(meta, panelParams(8, 0));
                addPanelCard(target, card);
                shown++;
            }
        }

        if (shown == 0) {
            addEmptyState(target,
                    needle.isEmpty() ? "No commands here yet" : "No matching commands",
                    needle.isEmpty()
                            ? "Commands you run will appear here automatically."
                            : "Try a shorter search or choose a different status filter.");
        }
    }

    private void showAutomations() {
        if (automationCore == null) {
            DialogPanel panel = createDialogPanel("Automations", "Scheduled actions on this device.");
            addEmptyState(panel.body, "Automation service unavailable",
                    "Omepikya could not access the local automation manager.");
            return;
        }
        DialogPanel panel = createDialogPanel(
                "Automations",
                "Schedule supported commands to run once in the future."
        );
        renderAutomations(panel);
    }

    private void renderAutomations(DialogPanel panel) {
        if (panel == null || panel.body == null) return;
        panel.body.removeAllViews();
        List<AutomationTask> tasks = automationCore == null ? null : automationCore.getTasks();
        int total = tasks == null ? 0 : tasks.size();
        int active = 0;
        if (tasks != null) {
            for (AutomationTask task : tasks) {
                if (task != null && task.isEnabled()) active++;
            }
        }
        addMetricsRow(panel.body, new String[][]{
                {"SCHEDULED", String.valueOf(total)},
                {"ACTIVE", String.valueOf(active)},
                {"COMPLETED", String.valueOf(Math.max(0, total - active))}
        });

        Button add = actionButton("+  Schedule an automation", UI_ACCENT, Color.WHITE);
        panel.body.addView(add, panelParams(14, 0));
        add.setOnClickListener(v -> showCreateAutomationDialog(panel));

        addPanelSectionTitle(panel.body, "Your schedule",
                "One-time automations are stored locally on this phone.");
        if (tasks == null || tasks.isEmpty()) {
            addEmptyState(panel.body, "Nothing scheduled",
                    "Create your first automation. Choose a command, date and time; Omepikya will notify you when it is due.");
            return;
        }

        for (AutomationTask task : tasks) {
            if (task == null) continue;
            LinearLayout card = createPanelCard();
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView name = panelText(safeText(task.getName()), 15, UI_INK, Typeface.BOLD);
            top.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            boolean enabled = task.isEnabled();
            TextView status = panelText(safeText(task.getStatus()), 10,
                    enabled ? 0xFF16745E : UI_MUTED, Typeface.BOLD);
            status.setPadding(dp(8), dp(5), dp(8), dp(5));
            status.setBackground(roundShape(enabled ? 0xFFE8F6F1 : 0xFFF0F3F8, dp(12)));
            top.addView(status);
            card.addView(top);

            TextView command = panelText(safeText(task.getCommand()), 13, 0xFF52617A, Typeface.NORMAL);
            command.setLineSpacing(dp(2), 1.05f);
            card.addView(command, panelParams(8, 0));
            card.addView(panelText("Runs " + formatTimestamp(task.getTriggerTime()),
                    11, UI_MUTED, Typeface.NORMAL), panelParams(8, 0));

            String lastError = task.getLastError();
            String attempts = task.getAttemptCount() + " attempt(s)"
                    + (lastError == null || lastError.trim().isEmpty() ? "" : "  ·  " + lastError);
            TextView meta = panelText(attempts, 10, 0xFF8A97AB, Typeface.NORMAL);
            meta.setMaxLines(3);
            card.addView(meta, panelParams(5, 0));

            if (enabled) {
                Button cancel = actionButton("Cancel automation", 0xFFFFECEC, 0xFFB3261E);
                card.addView(cancel, panelParams(10, 0));
                cancel.setOnClickListener(v -> new AlertDialog.Builder(this)
                        .setTitle("Cancel this automation?")
                        .setMessage("“" + safeText(task.getName()) + "” will be removed from the schedule.")
                        .setNegativeButton("Keep it", null)
                        .setPositiveButton("Cancel automation", (dialog, which) -> {
                            boolean cancelled = automationCore.cancelTask(task.getId());
                            Toast.makeText(this,
                                    cancelled ? "Automation cancelled." : "Could not cancel this automation.",
                                    Toast.LENGTH_SHORT).show();
                            renderAutomations(panel);
                        })
                        .show());
            }
            addPanelCard(panel.body, card);
        }
    }

    private void showCreateAutomationDialog(DialogPanel panel) {
        Calendar scheduled = Calendar.getInstance();
        scheduled.add(Calendar.HOUR_OF_DAY, 1);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(8), dp(6), dp(8), dp(2));
        EditText name = panelInput("Name (e.g. Morning reminder)");
        name.setContentDescription("Automation name");
        form.addView(name);
        EditText command = panelInput("Command to run (e.g. Open YouTube)");
        command.setContentDescription("Automation command");
        form.addView(command, panelParams(10, 0));

        LinearLayout pickers = new LinearLayout(this);
        pickers.setOrientation(LinearLayout.HORIZONTAL);
        Button dateButton = actionButton("Choose date", 0xFFEAF0FF, UI_ACCENT);
        Button timeButton = actionButton("Choose time", 0xFFEAF0FF, UI_ACCENT);
        pickers.addView(dateButton, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(0, dp(48), 1);
        timeParams.leftMargin = dp(8);
        pickers.addView(timeButton, timeParams);
        form.addView(pickers, panelParams(12, 0));

        TextView note = panelText(
                "This creates a one-time local schedule. Android notification and alarm permissions may affect delivery.",
                11, UI_MUTED, Typeface.NORMAL);
        note.setLineSpacing(dp(2), 1.05f);
        form.addView(note, panelParams(10, 0));

        Runnable updateLabels = () -> {
            dateButton.setText(new java.text.SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault())
                    .format(scheduled.getTime()));
            timeButton.setText(DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault())
                    .format(scheduled.getTime()));
        };
        updateLabels.run();

        dateButton.setOnClickListener(v -> {
            DatePickerDialog picker = new DatePickerDialog(
                    this,
                    (view, year, month, day) -> {
                        scheduled.set(Calendar.YEAR, year);
                        scheduled.set(Calendar.MONTH, month);
                        scheduled.set(Calendar.DAY_OF_MONTH, day);
                        updateLabels.run();
                    },
                    scheduled.get(Calendar.YEAR),
                    scheduled.get(Calendar.MONTH),
                    scheduled.get(Calendar.DAY_OF_MONTH));
            picker.getDatePicker().setMinDate(System.currentTimeMillis());
            picker.show();
        });

        timeButton.setOnClickListener(v -> new TimePickerDialog(
                this,
                (view, hour, minute) -> {
                    scheduled.set(Calendar.HOUR_OF_DAY, hour);
                    scheduled.set(Calendar.MINUTE, minute);
                    scheduled.set(Calendar.SECOND, 0);
                    scheduled.set(Calendar.MILLISECOND, 0);
                    updateLabels.run();
                },
                scheduled.get(Calendar.HOUR_OF_DAY),
                scheduled.get(Calendar.MINUTE),
                android.text.format.DateFormat.is24HourFormat(this)).show());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("New automation")
                .setView(form)
                .setNegativeButton("Not now", null)
                .setPositiveButton("Schedule", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String taskName = name.getText().toString().trim();
                    String taskCommand = command.getText().toString().trim();
                    if (taskCommand.isEmpty()) {
                        command.setError("Enter a command to schedule.");
                        command.requestFocus();
                        return;
                    }
                    if (scheduled.getTimeInMillis() <= System.currentTimeMillis()) {
                        Toast.makeText(this, "Choose a future date and time.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String id = automationCore.createTask(taskName, taskCommand, scheduled.getTimeInMillis());
                    if (id == null) {
                        Toast.makeText(this,
                                "Could not schedule this automation. Check the time and Android alarm access.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    dialog.dismiss();
                    Toast.makeText(this, "Automation scheduled.", Toast.LENGTH_SHORT).show();
                    renderAutomations(panel);
                }));
        dialog.show();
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

    private static final int UI_CANVAS = 0xFFF4F6FB;
    private static final int UI_SURFACE = 0xFFFFFFFF;
    private static final int UI_INK = 0xFF172642;
    private static final int UI_MUTED = 0xFF71809A;
    private static final int UI_ACCENT = 0xFF5268E8;
    private static final int UI_BORDER = 0xFFE2E8F2;

    private final class DialogPanel {
        final Dialog dialog;
        final LinearLayout body;
        DialogPanel(Dialog dialog, LinearLayout body) {
            this.dialog = dialog;
            this.body = body;
        }
    }

    private DialogPanel createDialogPanel(String title, String subtitle) {
        Dialog dialog = new Dialog(this);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(18));
        root.setBackground(roundShape(UI_CANVAS, dp(26)));
        root.setFocusableInTouchMode(true);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(panelText(title, 22, UI_INK, Typeface.BOLD));
        TextView subheading = panelText(subtitle, 12, UI_MUTED, Typeface.NORMAL);
        subheading.setLineSpacing(dp(2), 1.05f);
        titles.addView(subheading, panelParams(4, 0));
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));

        Button close = actionButton("×", UI_SURFACE, UI_INK);
        close.setTextSize(22);
        close.setContentDescription("Close " + title);
        close.setOnClickListener(v -> dialog.dismiss());
        header.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(UI_BORDER);
        root.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(14), 0, dp(8));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        dialog.setContentView(root);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = getResources().getDisplayMetrics().widthPixels - dp(24);
            int height = getResources().getDisplayMetrics().heightPixels - dp(72);
            window.setLayout(width, height);
            window.setGravity(Gravity.CENTER);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return new DialogPanel(dialog, body);
    }

    private void addPanelSectionTitle(LinearLayout parent, String title, String subtitle) {
        parent.addView(panelText(title, 14, UI_INK, Typeface.BOLD), panelParams(18, 0));
        if (subtitle != null && !subtitle.trim().isEmpty()) {
            parent.addView(panelText(subtitle, 11, UI_MUTED, Typeface.NORMAL), panelParams(3, 8));
        }
    }

    private void addEmptyState(LinearLayout parent, String title, String message) {
        LinearLayout card = createPanelCard();
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(20), dp(24), dp(20), dp(24));
        TextView mark = panelText("✦", 25, UI_ACCENT, Typeface.BOLD);
        mark.setGravity(Gravity.CENTER);
        card.addView(mark, new LinearLayout.LayoutParams(-1, dp(34)));
        TextView heading = panelText(title, 16, UI_INK, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);
        card.addView(heading, panelParams(8, 0));
        TextView detail = panelText(message, 12, UI_MUTED, Typeface.NORMAL);
        detail.setGravity(Gravity.CENTER);
        detail.setLineSpacing(dp(2), 1.08f);
        card.addView(detail, panelParams(5, 0));
        addPanelCard(parent, card);
    }

    private void addInfoCard(LinearLayout parent, String eyebrow, String value, String detail) {
        LinearLayout card = createPanelCard();
        TextView label = panelText(eyebrow, 10, UI_ACCENT, Typeface.BOLD);
        label.setLetterSpacing(0.10f);
        TextView main = panelText(value, 14, UI_INK, Typeface.BOLD);
        main.setLineSpacing(dp(2), 1.05f);
        main.setTextIsSelectable(true);
        TextView caption = panelText(detail, 11, UI_MUTED, Typeface.NORMAL);
        caption.setLineSpacing(dp(2), 1.05f);
        card.addView(label);
        card.addView(main, panelParams(7, 0));
        card.addView(caption, panelParams(6, 0));
        addPanelCard(parent, card);
    }

    private void addMetricsRow(LinearLayout parent, String[][] metrics) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < metrics.length; i++) {
            LinearLayout metric = createPanelCard();
            metric.setPadding(dp(11), dp(12), dp(11), dp(12));
            TextView label = panelText(metrics[i][0], 9, UI_MUTED, Typeface.BOLD);
            TextView value = panelText(metrics[i][1], 18, UI_INK, Typeface.BOLD);
            value.setMaxLines(2);
            metric.addView(label);
            metric.addView(value, panelParams(6, 0));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(76), 1);
            if (i > 0) params.leftMargin = dp(7);
            row.addView(metric, params);
        }
        parent.addView(row, panelParams(4, 0));
    }

    private LinearLayout createPanelCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        card.setBackground(roundShapeWithBorder(UI_SURFACE, UI_BORDER, dp(17)));
        card.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        return card;
    }

    private void addPanelCard(LinearLayout parent, View card) {
        parent.addView(card, panelParams(8, 0));
    }

    private TextView panelText(String value, float size, int color, int style) {
        TextView view = new TextView(this);
        view.setText(value == null ? "" : value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, style);
        view.setIncludeFontPadding(true);
        return view;
    }

    private EditText panelInput(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setTextSize(14);
        input.setTextColor(UI_INK);
        input.setHintTextColor(0xFF94A1B5);
        input.setPadding(dp(13), dp(11), dp(13), dp(11));
        input.setBackground(roundShapeWithBorder(UI_SURFACE, UI_BORDER, dp(13)));
        input.setMinHeight(dp(48));
        input.setSingleLine(true);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        input.setContentDescription(hint);
        return input;
    }

    private Button actionButton(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(12);
        button.setTextColor(foreground);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setPadding(dp(12), dp(7), dp(12), dp(7));
        button.setBackground(roundShape(background, dp(13)));
        button.setElevation(0);
        button.setContentDescription(label);
        return button;
    }

    private GradientDrawable roundShape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }

    private GradientDrawable roundShapeWithBorder(int color, int border, int radius) {
        GradientDrawable shape = roundShape(color, radius);
        shape.setStroke(dp(1), border);
        return shape;
    }

    private LinearLayout.LayoutParams panelParams(int top, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(top);
        params.bottomMargin = dp(bottom);
        return params;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String formatTimestamp(long timestamp) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
                .format(new Date(timestamp));
    }

    private String formatDuration(long milliseconds) {
        long totalSeconds = Math.max(0L, milliseconds / 1000L);
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return minutes > 0
                ? String.format(Locale.getDefault(), "%dm %02ds", minutes, seconds)
                : String.format(Locale.getDefault(), "%ds", seconds);
    }

    private String safeText(String value) {
        return value == null || value.trim().isEmpty() ? "—" : value.trim();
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

        super.onDestroy();
    }
}