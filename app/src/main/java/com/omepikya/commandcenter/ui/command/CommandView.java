package com.omepikya.commandcenter.ui.command;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.omepikya.commandcenter.execution.ExecutionEvent;
import com.omepikya.commandcenter.execution.ExecutionMonitor;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CommandView {

    private static final int CANVAS = 0xFFF4F6FB;
    private static final int SURFACE = 0xFFFFFFFF;
    private static final int INK = 0xFF172642;
    private static final int MUTED = 0xFF71809A;
    private static final int ACCENT = 0xFF5268E8;
    private static final int ACCENT_SOFT = 0xFFEAF0FF;
    private static final int BORDER = 0xFFE2E8F2;

    public interface Listener {

        void onExecuteCommand(String command);
        void onVoiceRequested();
        void onTinyChatRequested();
        void onHistoryRequested();
        void onAutomationsRequested();
        void onHelpRequested();
        void onCancelExecution();
        void onPlanRequested(String command);
        void onExecutionDetailsRequested();
        void onRetryRequested();
        void onConfirmationAccepted();
        void onConfirmationRejected();
        void onProactiveSuggestionAccepted(String command);
        void onProactiveSuggestionDismissed();
        void onProactiveSettingsRequested();
    }

    private final Context context;
    private final Listener listener;

    private EditText commandInput;
    private TextView resultText;
    private TextView consoleText;
    private TextView executionStateText;
    private TextView executionMetaText;
    private TextView brainStatus;
    private TextView routerStatus;
    private TextView bridgeStatus;
    private TextView voiceStatus;
    private TextView automationStatus;
    private Button cancelButton;
    private Button detailsButton;
    private Button retryButton;
    private LinearLayout confirmationRow;
    private TextView progressText;
    private LinearLayout progressBarContainer;
    private TextView interpretationText;
    private LinearLayout proactiveCard;
    private TextView proactiveMessage;
    private TextView proactiveMeta;
    private Button proactiveAcceptButton;
    private TextView systemReadinessText;

    private boolean brainReady;
    private boolean routerReady;
    private boolean bridgeReady;

    private LinearLayout root;
    private LinearLayout statusContainer;
    private LinearLayout consoleContainer;
    private ScrollView scrollView;
    private ScrollView consoleScrollView;

    private boolean statusExpanded = true;
    private boolean consoleExpanded = true;

    private final List<String> consoleEntries =
            new ArrayList<>();

    private final SimpleDateFormat timeFormat =
            new SimpleDateFormat("HH:mm:ss", Locale.getDefault());

    public CommandView(
            Context context,
            Listener listener) {

        if (context == null) {
            throw new IllegalArgumentException(
                    "Context cannot be null");
        }

        this.context = context;
        this.listener = listener;
        buildView();
    }

    private void buildView() {

        scrollView = new ScrollView(context);
        scrollView.setFillViewport(true);
        scrollView.setClipToPadding(false);
        scrollView.setVerticalScrollBarEnabled(false);

        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(30));
        root.setBackgroundColor(CANVAS);

        scrollView.addView(
                root,
                new ScrollView.LayoutParams(
                        ScrollView.LayoutParams.MATCH_PARENT,
                        ScrollView.LayoutParams.WRAP_CONTENT));

        // Brand header
        LinearLayout brandRow = new LinearLayout(context);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView brandMark = textView("✦", 23, 0xFFFFFFFF, Typeface.BOLD);
        brandMark.setGravity(Gravity.CENTER);
        brandMark.setBackground(roundBackground(INK, dp(15)));
        brandRow.addView(brandMark, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout brandText = new LinearLayout(context);
        brandText.setOrientation(LinearLayout.VERTICAL);
        brandText.setPadding(dp(11), 0, 0, 0);

        TextView brandName = textView("OMEPIKYA", 14, INK, Typeface.BOLD);
        brandName.setLetterSpacing(0.11f);
        TextView brandSub = textView("COMMAND CENTER", 9, MUTED, Typeface.BOLD);
        brandSub.setLetterSpacing(0.13f);
        brandText.addView(brandName, matchWrap());
        LinearLayout.LayoutParams brandSubParams = matchWrap();
        brandSubParams.topMargin = dp(2);
        brandText.addView(brandSub, brandSubParams);
        brandRow.addView(
                brandText,
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        systemReadinessText = textView("●  CHECK SYSTEMS", 10, 0xFF9A6700, Typeface.BOLD);
        systemReadinessText.setLetterSpacing(0.03f);
        systemReadinessText.setPadding(dp(10), dp(8), dp(10), dp(8));
        systemReadinessText.setBackground(roundBackground(0xFFFFF3D8, dp(20)));
        brandRow.addView(systemReadinessText, wrapWrap());
        root.addView(brandRow, matchWrap());

        // Main introduction
        TextView headline = textView(
                "Command the everyday.",
                29,
                INK,
                Typeface.BOLD);
        headline.setLetterSpacing(-0.025f);
        LinearLayout.LayoutParams headlineParams = matchWrap();
        headlineParams.topMargin = dp(27);
        root.addView(headline, headlineParams);

        TextView intro = textView(
                "Tell Omepikya what you need. Review every action before it runs.",
                14,
                MUTED,
                Typeface.NORMAL);
        intro.setLineSpacing(dp(3), 1.08f);
        LinearLayout.LayoutParams introParams = matchWrap();
        introParams.topMargin = dp(7);
        introParams.bottomMargin = dp(18);
        root.addView(intro, introParams);

        // Command composer
        LinearLayout composerCard = new LinearLayout(context);
        composerCard.setOrientation(LinearLayout.VERTICAL);
        composerCard.setPadding(dp(16), dp(16), dp(16), dp(14));
        composerCard.setBackground(cardBackground(SURFACE, BORDER, dp(20)));
        composerCard.setElevation(dp(2));

        TextView commandLabel = textView("NEW COMMAND", 10, MUTED, Typeface.BOLD);
        commandLabel.setLetterSpacing(0.12f);
        composerCard.addView(commandLabel, matchWrap());

        commandInput = new EditText(context);
        commandInput.setHint("e.g. Open YouTube or turn on Wi-Fi");
        commandInput.setContentDescription("Enter a command for Omepikya");
        commandInput.setSingleLine(true);
        commandInput.setTextSize(15);
        commandInput.setTextColor(INK);
        commandInput.setHintTextColor(0xFF9AA6B8);
        commandInput.setPadding(dp(14), dp(13), dp(14), dp(13));
        commandInput.setBackground(roundBackground(CANVAS, dp(13)));
        LinearLayout.LayoutParams inputParams = matchWrap();
        inputParams.topMargin = dp(9);
        composerCard.addView(commandInput, inputParams);

        LinearLayout buttonRow = new LinearLayout(context);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.CENTER_VERTICAL);

        Button executeButton = new Button(context);
        executeButton.setText("Run command");
        executeButton.setContentDescription("Run the entered command");
        styleButton(executeButton, ACCENT, 0xFFFFFFFF, dp(13));

        Button planButton = new Button(context);
        planButton.setText("Preview");
        planButton.setContentDescription("Preview the command plan without executing it");
        styleButton(planButton, ACCENT_SOFT, ACCENT, dp(13));

        Button voiceButton = new Button(context);
        voiceButton.setText("Voice");
        voiceButton.setContentDescription("Start voice command input");
        styleButton(voiceButton, INK, 0xFFFFFFFF, dp(13));

        buttonRow.addView(executeButton, weightedButtonParams());
        buttonRow.addView(planButton, weightedButtonParams());
        buttonRow.addView(voiceButton, weightedButtonParams());

        LinearLayout.LayoutParams actionParams = matchWrap();
        actionParams.topMargin = dp(10);
        composerCard.addView(buttonRow, actionParams);

        Button tinyChatButton = new Button(context);
        tinyChatButton.setText("✦   Chat with Tiny");
        styleButton(tinyChatButton, 0xFFEAF7F5, 0xFF117F73, dp(13));
        LinearLayout.LayoutParams tinyChatParams = matchWrap();
        tinyChatParams.topMargin = dp(8);
        composerCard.addView(tinyChatButton, tinyChatParams);
        tinyChatButton.setOnClickListener(v -> {
            if (listener != null) listener.onTinyChatRequested();
        });

        LinearLayout.LayoutParams composerParams = matchWrap();
        composerParams.topMargin = dp(2);
        root.addView(composerCard, composerParams);

        // Quick commands
        TextView quickLabel = textView("QUICK ACTIONS", 11, MUTED, Typeface.BOLD);
        quickLabel.setLetterSpacing(0.10f);
        LinearLayout.LayoutParams quickLabelParams = matchWrap();
        quickLabelParams.topMargin = dp(23);
        quickLabelParams.bottomMargin = dp(8);
        root.addView(quickLabel, quickLabelParams);

        HorizontalScrollView quickScroll = new HorizontalScrollView(context);
        quickScroll.setHorizontalScrollBarEnabled(false);
        quickScroll.setFillViewport(false);

        LinearLayout quickRow = new LinearLayout(context);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        addQuickButton(quickRow, "Open Settings", "open settings");
        addQuickButton(quickRow, "Wi-Fi", "turn on wifi");
        addQuickButton(quickRow, "Bluetooth", "turn on bluetooth");
        addQuickButton(quickRow, "YouTube", "open youtube");
        addQuickButton(quickRow, "What's the time?", "what time is it");

        quickScroll.addView(
                quickRow,
                new HorizontalScrollView.LayoutParams(
                        HorizontalScrollView.LayoutParams.WRAP_CONTENT,
                        HorizontalScrollView.LayoutParams.WRAP_CONTENT));
        root.addView(quickScroll, matchWrap());

        buildProactiveSuggestionCard();

        // System readiness
        LinearLayout statusHeader = headerRow("SYSTEMS", "⌄");
        statusHeader.setOnClickListener(v -> toggleStatus());
        LinearLayout.LayoutParams statusHeaderParams = matchWrap();
        statusHeaderParams.topMargin = dp(24);
        root.addView(statusHeader, statusHeaderParams);

        statusContainer = new LinearLayout(context);
        statusContainer.setOrientation(LinearLayout.VERTICAL);
        brainStatus = addStatusRow(statusContainer, "Command Brain", "ONLINE");
        routerStatus = addStatusRow(statusContainer, "Action Router", "READY");
        bridgeStatus = addStatusRow(statusContainer, "Android System Bridge", "READY");
        voiceStatus = addStatusRow(statusContainer, "Voice Engine", "READY");
        automationStatus = addStatusRow(statusContainer, "Automation Core", "READY");
        root.addView(statusContainer, matchWrap());

        // Execution monitor
        LinearLayout consoleHeader = headerRow("LIVE EXECUTION", "⌄");
        LinearLayout.LayoutParams consoleHeaderParams = matchWrap();
        consoleHeaderParams.topMargin = dp(22);
        root.addView(consoleHeader, consoleHeaderParams);
        consoleHeader.setOnClickListener(v -> toggleConsole());

        consoleContainer = new LinearLayout(context);
        consoleContainer.setOrientation(LinearLayout.VERTICAL);
        consoleContainer.setPadding(dp(16), dp(16), dp(16), dp(14));
        consoleContainer.setBackground(roundBackground(INK, dp(20)));

        executionStateText = textView("READY", 11, 0xFF72E0C2, Typeface.BOLD);
        executionStateText.setLetterSpacing(0.10f);
        consoleContainer.addView(executionStateText, matchWrap());

        executionMetaText = textView("Waiting for your first command.", 12, 0xFFB5C2D8, Typeface.NORMAL);
        executionMetaText.setLineSpacing(dp(2), 1.05f);
        LinearLayout.LayoutParams metaParams = matchWrap();
        metaParams.topMargin = dp(5);
        consoleContainer.addView(executionMetaText, metaParams);

        interpretationText = textView("UNDERSTANDING\nWaiting for command.", 12, 0xFFE0E7F2, Typeface.NORMAL);
        interpretationText.setLineSpacing(dp(2), 1.05f);
        interpretationText.setPadding(0, dp(12), 0, 0);
        consoleContainer.addView(interpretationText, matchWrap());

        progressText = textView("Progress: idle", 11, 0xFFB5C2D8, Typeface.NORMAL);
        LinearLayout.LayoutParams progressTextParams = matchWrap();
        progressTextParams.topMargin = dp(12);
        consoleContainer.addView(progressText, progressTextParams);

        progressBarContainer = new LinearLayout(context);
        progressBarContainer.setOrientation(LinearLayout.HORIZONTAL);
        progressBarContainer.setPadding(0, dp(8), 0, dp(5));
        for (int i = 0; i < 10; i++) {
            TextView segment = textView(" ", 1, 0xFFFFFFFF, Typeface.NORMAL);
            segment.setBackground(roundBackground(0xFF35445F, dp(3)));
            LinearLayout.LayoutParams segmentParams =
                    new LinearLayout.LayoutParams(0, dp(5), 1);
            if (i < 9) segmentParams.rightMargin = dp(4);
            progressBarContainer.addView(segment, segmentParams);
        }
        consoleContainer.addView(progressBarContainer, matchWrap());

        consoleText = textView("No activity yet.", 12, 0xFFD5DEEC, Typeface.NORMAL);
        consoleText.setGravity(Gravity.START);
        consoleText.setLineSpacing(dp(3), 1.05f);
        consoleScrollView = new ScrollView(context);
        consoleScrollView.setFillViewport(false);
        consoleScrollView.setVerticalScrollBarEnabled(false);
        consoleScrollView.setBackgroundColor(0x00000000);
        consoleScrollView.addView(
                consoleText,
                new ScrollView.LayoutParams(
                        ScrollView.LayoutParams.MATCH_PARENT,
                        ScrollView.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams consoleScrollParams = matchWrap();
        consoleScrollParams.topMargin = dp(10);
        consoleScrollParams.height = dp(145);
        consoleContainer.addView(consoleScrollView, consoleScrollParams);

        resultText = textView("Ready when you are.", 14, 0xFFFFFFFF, Typeface.BOLD);
        resultText.setPadding(0, dp(12), 0, 0);
        consoleContainer.addView(resultText, matchWrap());

        LinearLayout controlRow = new LinearLayout(context);
        controlRow.setOrientation(LinearLayout.HORIZONTAL);
        controlRow.setGravity(Gravity.CENTER_VERTICAL);

        cancelButton = new Button(context);
        cancelButton.setText("Cancel");
        cancelButton.setEnabled(false);
        styleButton(cancelButton, 0xFF33425C, 0xFFFFFFFF, dp(12));

        detailsButton = new Button(context);
        detailsButton.setText("Details");
        styleButton(detailsButton, 0xFFE5ECFA, INK, dp(12));

        retryButton = new Button(context);
        retryButton.setText("Retry");
        retryButton.setEnabled(false);
        styleButton(retryButton, 0xFF33425C, 0xFFFFFFFF, dp(12));

        controlRow.addView(cancelButton, weightedButtonParams());
        controlRow.addView(detailsButton, weightedButtonParams());
        controlRow.addView(retryButton, weightedButtonParams());

        cancelButton.setOnClickListener(v -> {
            if (listener != null) listener.onCancelExecution();
        });
        detailsButton.setOnClickListener(v -> {
            if (listener != null) listener.onExecutionDetailsRequested();
        });
        retryButton.setOnClickListener(v -> {
            if (listener != null) listener.onRetryRequested();
        });

        confirmationRow = new LinearLayout(context);
        confirmationRow.setOrientation(LinearLayout.HORIZONTAL);
        confirmationRow.setGravity(Gravity.CENTER_VERTICAL);
        confirmationRow.setVisibility(View.GONE);

        Button confirmButton = new Button(context);
        confirmButton.setText("Confirm action");
        styleButton(confirmButton, 0xFF167F70, 0xFFFFFFFF, dp(12));

        Button rejectButton = new Button(context);
        rejectButton.setText("Don't run");
        styleButton(rejectButton, 0xFF33425C, 0xFFFFFFFF, dp(12));

        confirmationRow.addView(confirmButton, weightedButtonParams());
        confirmationRow.addView(rejectButton, weightedButtonParams());
        confirmButton.setOnClickListener(v -> {
            if (listener != null) listener.onConfirmationAccepted();
        });
        rejectButton.setOnClickListener(v -> {
            if (listener != null) listener.onConfirmationRejected();
        });

        LinearLayout.LayoutParams confirmationParams = matchWrap();
        confirmationParams.topMargin = dp(8);
        consoleContainer.addView(confirmationRow, confirmationParams);
        LinearLayout.LayoutParams controlParams = matchWrap();
        controlParams.topMargin = dp(8);
        consoleContainer.addView(controlRow, controlParams);

        root.addView(consoleContainer, matchWrap());

        // Activity shortcuts
        TextView activityLabel = textView("YOUR ACTIVITY", 11, MUTED, Typeface.BOLD);
        activityLabel.setLetterSpacing(0.10f);
        LinearLayout.LayoutParams activityLabelParams = matchWrap();
        activityLabelParams.topMargin = dp(24);
        activityLabelParams.bottomMargin = dp(8);
        root.addView(activityLabel, activityLabelParams);

        LinearLayout activityRow = new LinearLayout(context);
        activityRow.setOrientation(LinearLayout.HORIZONTAL);

        Button historyButton = new Button(context);
        historyButton.setText("History");
        styleButton(historyButton, SURFACE, INK, dp(13));

        Button automationButton = new Button(context);
        automationButton.setText("Automations");
        styleButton(automationButton, SURFACE, INK, dp(13));

        activityRow.addView(historyButton, weightedButtonParams());
        activityRow.addView(automationButton, weightedButtonParams());
        root.addView(activityRow, matchWrap());

        Button helpButton = new Button(context);
        helpButton.setText("Help & supported commands");
        styleButton(helpButton, ACCENT_SOFT, ACCENT, dp(13));
        LinearLayout.LayoutParams helpParams = matchWrap();
        helpParams.topMargin = dp(8);
        root.addView(helpButton, helpParams);

        executeButton.setOnClickListener(v -> executeCommand());
        planButton.setOnClickListener(v -> {
            String command = getCommand();
            if (command.isEmpty()) {
                setResult("Enter a command to preview its plan.");
                return;
            }
            if (listener != null) listener.onPlanRequested(command);
        });
        voiceButton.setOnClickListener(v -> {
            if (listener != null) listener.onVoiceRequested();
        });
        historyButton.setOnClickListener(v -> {
            if (listener != null) listener.onHistoryRequested();
        });
        automationButton.setOnClickListener(v -> {
            if (listener != null) listener.onAutomationsRequested();
        });
        helpButton.setOnClickListener(v -> {
            if (listener != null) listener.onHelpRequested();
        });
    }

    private void buildProactiveSuggestionCard() {

        proactiveCard = new LinearLayout(context);
        proactiveCard.setOrientation(LinearLayout.VERTICAL);
        proactiveCard.setPadding(dp(15), dp(14), dp(15), dp(14));
        proactiveCard.setBackground(cardBackground(0xFFEAF0FF, 0xFFDCE5FF, dp(17)));
        proactiveCard.setVisibility(View.GONE);

        TextView header = textView("A THOUGHT FROM OMEPIKYA", 10, ACCENT, Typeface.BOLD);
        header.setLetterSpacing(0.11f);
        proactiveCard.addView(header, matchWrap());

        proactiveMessage = textView("", 15, INK, Typeface.BOLD);
        proactiveMessage.setLineSpacing(dp(2), 1.05f);
        LinearLayout.LayoutParams messageParams = matchWrap();
        messageParams.topMargin = dp(5);
        proactiveCard.addView(proactiveMessage, messageParams);

        proactiveMeta = textView("", 11, MUTED, Typeface.NORMAL);
        LinearLayout.LayoutParams metaParams = matchWrap();
        metaParams.topMargin = dp(4);
        proactiveCard.addView(proactiveMeta, metaParams);

        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER_VERTICAL);

        proactiveAcceptButton = new Button(context);
        proactiveAcceptButton.setText("Use suggestion");
        styleButton(proactiveAcceptButton, ACCENT, 0xFFFFFFFF, dp(12));

        Button dismiss = new Button(context);
        dismiss.setText("Dismiss");
        styleButton(dismiss, 0xFFFFFFFF, INK, dp(12));

        Button settings = new Button(context);
        settings.setText("Settings");
        styleButton(settings, 0xFFE0E8FF, ACCENT, dp(12));

        buttons.addView(proactiveAcceptButton, weightedButtonParams());
        buttons.addView(dismiss, weightedButtonParams());
        buttons.addView(settings, weightedButtonParams());

        LinearLayout.LayoutParams buttonsParams = matchWrap();
        buttonsParams.topMargin = dp(10);
        proactiveCard.addView(buttons, buttonsParams);

        proactiveAcceptButton.setOnClickListener(v -> {
            String command = (String) proactiveAcceptButton.getTag();
            if (listener != null && command != null && !command.trim().isEmpty()) {
                hideProactiveSuggestion();
                listener.onProactiveSuggestionAccepted(command);
            }
        });

        dismiss.setOnClickListener(v -> {
            hideProactiveSuggestion();
            if (listener != null) listener.onProactiveSuggestionDismissed();
        });

        settings.setOnClickListener(v -> {
            if (listener != null) listener.onProactiveSettingsRequested();
        });

        LinearLayout.LayoutParams cardParams = matchWrap();
        cardParams.topMargin = dp(14);
        root.addView(proactiveCard, cardParams);
    }

    public void showProactiveSuggestion(
            String message,
            String command,
            double score,
            String type) {

        if (proactiveCard == null) {
            return;
        }

        if (message == null || message.trim().isEmpty()) {
            hideProactiveSuggestion();
            return;
        }

        proactiveMessage.setText(message);

        String confidence = String.format(
                Locale.getDefault(),
                "Source: %s  •  Confidence: %d%%",
                type == null || type.trim().isEmpty() ? "context" : type,
                Math.max(0, Math.min(100, Math.round((float) (score * 100.0)) )));

        proactiveMeta.setText(confidence);
        proactiveAcceptButton.setTag(command);
        proactiveAcceptButton.setEnabled(
                command != null && !command.trim().isEmpty());
        proactiveCard.setVisibility(View.VISIBLE);
    }

    public void hideProactiveSuggestion() {
        if (proactiveCard != null) {
            proactiveCard.setVisibility(View.GONE);
        }
    }

    private LinearLayout headerRow(
            String label,
            String arrow) {

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(7));

        TextView title = textView(label, 11, INK, Typeface.BOLD);
        title.setLetterSpacing(0.11f);

        TextView icon = textView(arrow, 16, MUTED, Typeface.BOLD);
        icon.setGravity(Gravity.END);

        row.addView(title,
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1));
        row.addView(icon, wrapWrap());
        return row;
    }

    private void toggleStatus() {
        statusExpanded = !statusExpanded;
        statusContainer.setVisibility(
                statusExpanded ? View.VISIBLE : View.GONE);
    }

    private void toggleConsole() {
        consoleExpanded = !consoleExpanded;
        consoleContainer.setVisibility(
                consoleExpanded ? View.VISIBLE : View.GONE);
    }

    private void addQuickButton(
            LinearLayout parent,
            String label,
            String command) {

        Button button = new Button(context);
        button.setText(label);
        styleButton(button, SURFACE, INK, dp(14));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        dp(48));
        params.rightMargin = dp(7);
        parent.addView(button, params);

        button.setOnClickListener(v -> {
            setCommand(command);
            if (listener != null) listener.onExecuteCommand(command);
        });
    }

    private TextView addStatusRow(
            LinearLayout parent,
            String label,
            String status) {

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(13), dp(12), dp(13), dp(12));
        row.setBackground(cardBackground(SURFACE, BORDER, dp(13)));

        TextView name = textView(label, 13, INK, Typeface.BOLD);
        TextView value = textView(status, 10, 0xFF16745E, Typeface.BOLD);
        value.setLetterSpacing(0.07f);
        value.setGravity(Gravity.END);
        value.setPadding(dp(8), dp(5), dp(8), dp(5));
        value.setBackground(roundBackground(0xFFE8F6F1, dp(12)));

        row.addView(name,
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1));
        row.addView(value, wrapWrap());

        LinearLayout.LayoutParams params = matchWrap();
        params.bottomMargin = dp(7);
        parent.addView(row, params);
        value.setContentDescription(label + " status: " + status);
        return value;
    }

    private TextView textView(
            String text,
            float size,
            int color,
            int style) {

        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, style);
        return view;
    }

    private void styleButton(
            Button button,
            int background,
            int textColor,
            int radius) {

        button.setAllCaps(false);
        button.setTextColor(textColor);
        button.setTextSize(12);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setMinHeight(dp(48));
        button.setPadding(dp(8), dp(7), dp(8), dp(7));
        button.setBackground(roundBackground(background, radius));
        button.setElevation(0);
    }

    private GradientDrawable cardBackground(
            int color,
            int strokeColor,
            int radius) {

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private GradientDrawable roundBackground(
            int color,
            int radius) {

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private void executeCommand() {

        String command = getCommand();
        if (command.isEmpty()) {
            setResult("Please enter a command.");
            return;
        }

        if (listener != null) {
            listener.onExecuteCommand(command);
        }
    }

    public void setCommand(String command) {
        if (command == null) {
            return;
        }
        commandInput.setText(command);
        commandInput.setSelection(commandInput.length());
    }

    public String getCommand() {
        return commandInput.getText().toString().trim();
    }

    public void clearCommandInput() {
        commandInput.setText("");
    }

    public void setConfirmationRequired(boolean required) {
        if (confirmationRow != null) {
            confirmationRow.setVisibility(
                    required ? View.VISIBLE : View.GONE);
        }

        if (required) {
            cancelButton.setEnabled(false);
            retryButton.setEnabled(false);
            setExecutionActive(false);
        }
    }

    public void setResult(String result) {
        if (result == null || result.trim().isEmpty()) {
            result = "Ready.";
        }
        resultText.setText(result);
    }

    public void setExecutionActive(boolean active) {
        cancelButton.setEnabled(active);
        commandInput.setEnabled(!active);
    }

    public void setRetryAvailable(boolean available) {
        if (retryButton != null) {
            retryButton.setEnabled(available);
        }
    }

    public void setInterpretation(
            String intent,
            String action,
            String entity) {

        StringBuilder builder = new StringBuilder();
        builder.append("UNDERSTANDING");

        if (intent != null && !intent.trim().isEmpty()) {
            builder.append("\nIntent: ").append(intent);
        }
        if (action != null && !action.trim().isEmpty()) {
            builder.append("\nAction: ").append(action);
        }
        if (entity != null && !entity.trim().isEmpty()) {
            builder.append("\nEntity: ").append(entity);
        }

        interpretationText.setText(builder.toString());
    }

    public void updateProgress(
            int currentStep,
            int totalSteps,
            long elapsedMs) {

        if (totalSteps <= 0) {
            progressText.setText(
                    "Progress: running  •  "
                            + formatElapsed(elapsedMs));
            setProgressSegments(0);
            return;
        }

        int completed = Math.max(0,
                Math.min(totalSteps, currentStep));
        int percent =
                (int) ((completed * 100.0f) / totalSteps);

        progressText.setText(
                "Progress: "
                        + percent
                        + "%  •  Step "
                        + Math.min(totalSteps, currentStep + 1)
                        + "/"
                        + totalSteps
                        + "  •  "
                        + formatElapsed(elapsedMs));

        setProgressSegments(
                Math.round(
                        percent / 10.0f));
    }

    private void setProgressSegments(int filled) {
        if (progressBarContainer == null) {
            return;
        }

        int count = progressBarContainer.getChildCount();

        for (int i = 0; i < count; i++) {
            TextView segment =
                    (TextView) progressBarContainer.getChildAt(i);

            boolean on = i < filled;

            segment.setBackground(
                    roundBackground(
                            on
                                    ? 0xFF167F70
                                    : 0xFF35445F,
                            dp(3)));
        }
    }

    private String formatElapsed(long milliseconds) {
        long seconds = Math.max(0L, milliseconds / 1000L);
        long minutes = seconds / 60L;
        seconds %= 60L;

        return String.format(
                Locale.getDefault(),
                "%02d:%02d",
                minutes,
                seconds);
    }

    public void resetExecutionPresentation() {
        setConfirmationRequired(false);
        setRetryAvailable(false);
        progressText.setText("Progress: idle");
        setProgressSegments(0);
        executionStateText.setText("READY");
        executionMetaText.setText("Waiting for a command.");
        interpretationText.setText(
                "UNDERSTANDING\nWaiting for command.");
    }

    public void setExecutionResultState(
            boolean success,
            boolean cancelled) {

        String state = cancelled
                ? "CANCELLED"
                : (success ? "SUCCESS" : "FAILED");

        executionStateText.setText(state);
        executionStateText.setTextColor(
                cancelled
                        ? 0xFF9A6700
                        : (success
                        ? 0xFF167F70
                        : 0xFFB3261E));
    }

    public void addExecutionEvent(ExecutionEvent event) {
        if (event == null) {
            return;
        }

        String line = timeFormat.format(
                new Date(event.getTimestamp()))
                + "  "
                + event.getType()
                + "  "
                + event.getMessage();

        if ("RECEIVED".equals(event.getType())) {
            consoleEntries.clear();
        }

        consoleEntries.add(line);
        while (consoleEntries.size() > 12) {
            consoleEntries.remove(0);
        }

        StringBuilder builder = new StringBuilder();
        for (String entry : consoleEntries) {
            builder.append(entry).append('\n');
        }
        consoleText.setText(builder.toString().trim());
        if (consoleScrollView != null) {
            consoleScrollView.post(() ->
                    consoleScrollView.fullScroll(View.FOCUS_DOWN));
        }

        String state = mapEventState(event.getType());
        executionStateText.setText(state);
        executionMetaText.setText(
                "Execution: "
                        + safe(event.getExecutionId())
                        + "\n"
                        + safe(event.getMessage()));

        if ("SUCCESS".equals(state)) {
            executionStateText.setTextColor(0xFF167F70);
        } else if ("FAILED".equals(state)
                || "CANCELLED".equals(state)
                || "TIMEOUT".equals(state)) {
            executionStateText.setTextColor(0xFFB3261E);
        } else if ("RECOVERING".equals(state)) {
            executionStateText.setTextColor(0xFF9A6700);
        } else {
            executionStateText.setTextColor(0xFF5268E8);
        }
    }

    public void updateExecutionMonitor(
            ExecutionMonitor monitor) {

        if (monitor == null) {
            return;
        }

        executionStateText.setText(
                safe(monitor.getState()));

        String step = monitor.getCurrentStep();
        String progress =
                monitor.getTotalSteps() > 0
                        ? "\nStep "
                        + (monitor.getCurrentStepIndex() + 1)
                        + "/"
                        + monitor.getTotalSteps()
                        : "";

        executionMetaText.setText(
                "Execution: "
                        + safe(monitor.getExecutionId())
                        + progress
                        + "\nAttempts: "
                        + monitor.getAttempts()
                        + "  Recovery: "
                        + monitor.getRecoveryAttempts()
                        + (step == null || step.isEmpty()
                        ? ""
                        : "\nCurrent: " + step));

        String monitorState = monitor.getState();
        boolean finished =
                "SUCCESS".equals(monitorState)
                        || "FAILED".equals(monitorState)
                        || "CANCELLED".equals(monitorState)
                        || "TIMEOUT".equals(monitorState);

        if (finished) {
            progressText.setText(
                    "Completed • "
                            + formatElapsed(monitor.getElapsedMs()));
            setProgressSegments(10);
        } else {
            updateProgress(
                    monitor.getCurrentStepIndex(),
                    monitor.getTotalSteps(),
                    monitor.getElapsedMs());
        }

        setRetryAvailable(finished);
    }

    private String mapEventState(String type) {
        if (type == null) return "UNKNOWN";
        if ("SUCCESS".equals(type)
                || "COMPLETED".equals(type)
                || "EXECUTION_COMPLETED".equals(type)) return "SUCCESS";
        if ("FAILED".equals(type)
                || "EXECUTION_FAILED".equals(type)) return "FAILED";
        if ("CANCELLED".equals(type)) return "CANCELLED";
        if ("TIMEOUT".equals(type)) return "TIMEOUT";
        if ("RECOVERY_START".equals(type)
                || "RECOVERY_STARTED".equals(type)) return "RECOVERING";
        if ("RUNNING".equals(type)
                || "EXECUTION_START".equals(type)) return "EXECUTING";
        return type;
    }

    private String safe(String value) {
        return value == null || value.trim().isEmpty()
                ? "—"
                : value;
    }

    public void setVoiceSpeaking(boolean speaking) {
        if (speaking) {
            setResult("Speaking...");
        }
    }

    public void setVoiceStatus(boolean ready) {
        setStatus(voiceStatus, ready ? "READY" : "UNAVAILABLE", ready);
        updateSystemReadinessLabel();
    }

    /**
     * Shows the actual recognition mode so users can tell whether
     * voice input is local or may rely on the system's network service.
     */
    public void setVoiceRecognitionMode(
            boolean ready,
            boolean onDeviceAvailable,
            boolean usingOnDevice) {
        if (!ready) {
            setStatus(voiceStatus, "UNAVAILABLE", false);
        } else if (usingOnDevice) {
            setStatus(voiceStatus, "ON-DEVICE", true);
        } else {
            setStatus(voiceStatus, "OFFLINE NOT GUARANTEED", false);
        }
        updateSystemReadinessLabel();
    }

    public void setAutomationStatus(boolean ready) {
        setStatus(automationStatus, ready ? "READY" : "UNAVAILABLE", ready);
        updateSystemReadinessLabel();
    }

    public void setSystemBridgeStatus(boolean ready) {
        bridgeReady = ready;
        setStatus(bridgeStatus, ready ? "READY" : "UNAVAILABLE", ready);
        updateSystemReadinessLabel();
    }

    public void setRouterStatus(boolean ready) {
        routerReady = ready;
        setStatus(routerStatus, ready ? "READY" : "UNAVAILABLE", ready);
        updateSystemReadinessLabel();
    }

    public void setBrainStatus(boolean ready) {
        brainReady = ready;
        setStatus(brainStatus, ready ? "ONLINE" : "OFFLINE", ready);
        updateSystemReadinessLabel();
    }

    private void updateSystemReadinessLabel() {
        if (systemReadinessText == null) return;
        boolean coreReady = brainReady && routerReady && bridgeReady;
        systemReadinessText.setText(coreReady ? "●  CORE ONLINE" : "●  CHECK SYSTEMS");
        systemReadinessText.setTextColor(coreReady ? 0xFF16745E : 0xFF9A6700);
        systemReadinessText.setBackground(roundBackground(
                coreReady ? 0xFFE8F6F1 : 0xFFFFF3D8,
                dp(20)));
        systemReadinessText.setContentDescription(
                coreReady
                        ? "Core command systems are online"
                        : "One or more core command systems need attention");
    }

    private void setStatus(TextView view, String text, boolean good) {
        if (view != null) {
            view.setText(text);
            boolean warning = "OFFLINE NOT GUARANTEED".equals(text);
            int foreground = good ? 0xFF16745E : (warning ? 0xFF9A6700 : 0xFFB3261E);
            int background = good ? 0xFFE8F6F1 : (warning ? 0xFFFFF3D8 : 0xFFFFECEC);
            view.setTextColor(foreground);
            view.setBackground(roundBackground(background, dp(12)));
            view.setPadding(dp(8), dp(5), dp(8), dp(5));
            view.setContentDescription(text + (good ? "" : (warning ? ", network fallback" : ", unavailable")));
        }
    }

    public View getView() {
        return scrollView;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams weightedButtonParams() {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1);
        params.rightMargin = dp(3);
        return params;
    }

    private int dp(int value) {
        return (int) (
                value * context.getResources()
                        .getDisplayMetrics().density
                        + 0.5f);
    }
}
