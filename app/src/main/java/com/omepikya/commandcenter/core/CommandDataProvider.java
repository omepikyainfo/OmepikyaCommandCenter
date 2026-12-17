package com.omepikya.commandcenter.core;

import com.omepikya.commandcenter.automation.AutomationCore;
import com.omepikya.commandcenter.automation.AutomationTask;
import com.omepikya.commandcenter.execution.ExecutionHistory;
import com.omepikya.commandcenter.execution.ExecutionResult;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** JSON snapshots for the Astryx History and Automations screens. */
public final class CommandDataProvider {

    private CommandDataProvider() {
    }

    public static JSONObject historySnapshot(CommandBrain brain) {
        JSONObject result = new JSONObject();
        JSONArray items = new JSONArray();
        try {
            ExecutionHistory history = brain == null ? null : brain.getExecutionHistory();
            result.put("items", items);
            result.put("total", history == null ? 0 : history.size());
            result.put("successful", history == null ? 0 : history.getSuccessfulCount());
            result.put("failed", history == null ? 0 : history.getFailedCount());
            result.put("successRate", history == null ? 0 : history.getSuccessRate());

            if (history == null) {
                result.put("message", "Command history is unavailable.");
                return result;
            }

            List<ExecutionResult> recent = history.getRecent(50);
            DateFormat dateFormat = DateFormat.getDateTimeInstance(
                    DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault()
            );
            for (int i = recent.size() - 1; i >= 0; i--) {
                ExecutionResult entry = recent.get(i);
                if (entry == null) continue;

                JSONObject item = new JSONObject();
                item.put("id", safe(entry.getExecutionId()));
                item.put("command", safe(entry.getCommand()));
                item.put("success", entry.isSuccess());
                item.put("status", entry.getStatus() == null
                        ? "UNKNOWN" : entry.getStatus().name());
                item.put("message", safe(entry.getMessage()));
                item.put("timestamp", entry.getTimestamp());
                item.put("timeLabel", dateFormat.format(new Date(entry.getTimestamp())));
                item.put("attemptCount", entry.getAttemptCount());
                items.put(item);
            }

            result.put("message", items.length() == 0
                    ? "Commands you execute will appear here."
                    : "Showing your latest " + items.length() + " commands.");
        } catch (Exception error) {
            try {
                result.put("error", true);
                result.put("message", "Unable to read command history.");
            } catch (Exception ignored) {
                // Return the best-effort snapshot.
            }
        }
        return result;
    }

    public static JSONObject automationSnapshot(AutomationCore core) {
        JSONObject result = new JSONObject();
        JSONArray items = new JSONArray();
        try {
            result.put("items", items);
            if (core == null) {
                result.put("total", 0);
                result.put("active", 0);
                result.put("message", "Automation service is unavailable.");
                return result;
            }

            List<AutomationTask> tasks = core.getTasks();
            if (tasks == null) tasks = Collections.emptyList();
            List<AutomationTask> sorted = new ArrayList<>(tasks);
            Collections.sort(sorted, Comparator.comparingLong(AutomationTask::getTriggerTime));

            DateFormat dateFormat = DateFormat.getDateTimeInstance(
                    DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault()
            );
            int active = 0;
            for (AutomationTask task : sorted) {
                if (task == null) continue;
                boolean enabled = task.isEnabled() && !task.isTerminal();
                if (enabled) active++;

                JSONObject item = new JSONObject();
                item.put("id", safe(task.getId()));
                item.put("name", safe(task.getName()));
                item.put("command", safe(task.getCommand()));
                item.put("triggerTime", task.getTriggerTime());
                item.put("triggerLabel", dateFormat.format(new Date(task.getTriggerTime())));
                item.put("createdTime", task.getCreatedTime());
                item.put("enabled", enabled);
                item.put("status", safe(task.getStatus()));
                item.put("attemptCount", task.getAttemptCount());
                item.put("lastError", safe(task.getLastError()));
                item.put("canCancel", enabled);
                items.put(item);
            }

            result.put("total", items.length());
            result.put("active", active);
            result.put("message", items.length() == 0
                    ? "Your scheduled automations will appear here."
                    : active + " active of " + items.length() + " automations.");
        } catch (Exception error) {
            try {
                result.put("error", true);
                result.put("message", "Unable to read scheduled automations.");
            } catch (Exception ignored) {
                // Return the best-effort snapshot.
            }
        }
        return result;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
