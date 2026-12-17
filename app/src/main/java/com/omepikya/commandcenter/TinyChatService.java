package com.omepikya.commandcenter;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.omepikya.commandcenter.offline.OfflineCommandRouter;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Native Tiny chat transport and offline fallback used by the Astryx chat screen. */
public final class TinyChatService {

    public interface Listener {
        void onComplete(
                String requestId,
                String reply,
                String sessionId,
                String status,
                boolean connected
        );
    }

    private static final String PREFS = "TinyChatActivity_preferences";
    private static final String API_BASE = "api_base";
    private static final String API_TOKEN = "api_token";
    private static final String LOCAL_NOTE = "tiny_local_note";
    private static final String PERSONAL_NAME = "tiny_personal_name";
    private static final int MAX_RESPONSE_CHARS = 65536;

    private final Context appContext;
    private final SharedPreferences preferences;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public TinyChatService(Context context) {
        appContext = context.getApplicationContext();
        preferences = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public JSONObject getConfigSnapshot() {
        JSONObject result = new JSONObject();
        try {
            String endpoint = getApiBase();
            result.put("endpoint", endpoint);
            result.put("cloudConfigured", !endpoint.isEmpty());
            result.put("tokenConfigured", !preferences.getString(API_TOKEN, "").trim().isEmpty());
            result.put("status", endpoint.isEmpty()
                    ? "Offline mode · basic local replies"
                    : "Cloud endpoint configured");
        } catch (Exception ignored) {
            // Return the partial object.
        }
        return result;
    }

    public JSONObject saveConfig(String endpointValue, String tokenValue) {
        JSONObject result = new JSONObject();
        String endpoint = endpointValue == null
                ? ""
                : endpointValue.trim().replaceAll("/+$", "");
        String token = tokenValue == null ? "" : tokenValue.trim();

        if (!endpoint.isEmpty() && !validBaseUrl(endpoint)) {
            try {
                result.put("ok", false);
                result.put("message", "Use HTTPS, or HTTP only for localhost. Leave the URL empty for offline mode.");
            } catch (Exception ignored) {
                // Keep the empty fallback.
            }
            return result;
        }

        SharedPreferences.Editor editor = preferences.edit().putString(API_BASE, endpoint);
        if (!token.isEmpty()) {
            editor.putString(API_TOKEN, token);
        }
        editor.apply();

        try {
            result.put("ok", true);
            result.put("message", endpoint.isEmpty()
                    ? "Tiny is using basic offline replies."
                    : "Tiny cloud endpoint saved.");
            result.put("config", getConfigSnapshot());
        } catch (Exception ignored) {
            // Keep the successful response best-effort.
        }
        return result;
    }

    public void send(
            String rawMessage,
            String sessionId,
            String requestId,
            Listener listener
    ) {
        final String message = rawMessage == null ? "" : rawMessage.trim();
        final String safeSession = sessionId == null || sessionId.trim().isEmpty()
                ? java.util.UUID.randomUUID().toString()
                : sessionId.trim();
        if (message.isEmpty()) {
            deliver(listener, requestId, "Enter a message first.", safeSession,
                    "No message was sent.", false);
            return;
        }

        executor.execute(() -> {
            String endpoint = getApiBase();
            if (!endpoint.isEmpty() && !validBaseUrl(endpoint)) {
                deliver(listener, requestId, "The saved Tiny endpoint is invalid. Update it in Tiny settings.",
                        safeSession, "Invalid endpoint", false);
                return;
            }

            if (endpoint.isEmpty()) {
                String reply = createLocalReply(message);
                deliver(listener, requestId, reply, safeSession,
                        "Offline mode · local reply", true);
                return;
            }

            HttpURLConnection connection = null;
            try {
                JSONObject body = new JSONObject();
                body.put("message", message);
                body.put("sessionId", safeSession);

                URL url = new URL(endpoint + "/api/tiny/chat");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(25000);
                connection.setDoOutput(true);
                connection.setRequestProperty(
                        "Content-Type",
                        "application/json; charset=utf-8"
                );
                String apiToken = preferences.getString(API_TOKEN, "").trim();
                if (!apiToken.isEmpty()) {
                    connection.setRequestProperty("Authorization", "Bearer " + apiToken);
                }

                byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setFixedLengthStreamingMode(payload.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload);
                }

                int statusCode = connection.getResponseCode();
                InputStream stream = statusCode >= 200 && statusCode < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();
                JSONObject response = new JSONObject(readFully(stream));
                if (statusCode < 200 || statusCode >= 300) {
                    throw new IllegalStateException(response.optString(
                            "error",
                            "Tiny service returned HTTP " + statusCode
                    ));
                }

                String reply = response.optString("reply", "").trim();
                if (reply.isEmpty()) {
                    throw new IllegalStateException("Tiny service returned an empty reply.");
                }
                String returnedSession = response.optString("sessionId", safeSession);
                deliver(listener, requestId, reply, returnedSession,
                        "Tiny is connected", true);
            } catch (Exception error) {
                String reason = error.getMessage() == null ? "Request failed." : error.getMessage();
                deliver(
                        listener,
                        requestId,
                        "I couldn't reach Tiny. " + reason
                                + "\n\nCheck the API URL, server health, and server configuration.",
                        safeSession,
                        "Tiny API unavailable · check settings",
                        false
                );
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private void deliver(
            Listener listener,
            String requestId,
            String reply,
            String sessionId,
            String status,
            boolean connected
    ) {
        if (listener == null) return;
        mainHandler.post(() -> listener.onComplete(
                requestId,
                reply,
                sessionId,
                status,
                connected
        ));
    }

    private String getApiBase() {
        return preferences.getString(API_BASE, "").trim();
    }

    private boolean validBaseUrl(String value) {
        try {
            URL url = new URL(value);
            String protocol = url.getProtocol();
            String host = url.getHost();
            boolean local = "localhost".equalsIgnoreCase(host)
                    || "127.0.0.1".equals(host)
                    || "::1".equals(host);
            return ("https".equalsIgnoreCase(protocol)
                    || (local && "http".equalsIgnoreCase(protocol)))
                    && !host.isEmpty()
                    && url.getUserInfo() == null
                    && url.getQuery() == null
                    && url.getRef() == null;
        } catch (Exception ignored) {
            return false;
        }
    }

    private String readFully(InputStream stream) throws Exception {
        if (stream == null) return "{}";
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder result = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line);
                if (result.length() > MAX_RESPONSE_CHARS) {
                    throw new IllegalStateException("Tiny response exceeded the size limit.");
                }
            }
            return result.toString();
        }
    }

    private String createLocalReply(String rawMessage) {
        String message = rawMessage == null ? "" : rawMessage.trim();
        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.matches(".*\\b(hi|hello|hey|namaste)\\b.*")) {
            return "Hello! I'm Tiny, running in basic offline mode. I can answer a few built-in prompts without internet, but a local language model is needed for open-ended AI conversations.";
        }
        if (OfflineCommandRouter.isTimeQuestion(message)) {
            return OfflineCommandRouter.timeReply(new java.util.Date());
        }

        String calculation = OfflineCommandRouter.tryCalculate(message);
        if (calculation != null) return calculation;

        String personalMemoryReply = OfflineCommandRouter.handlePersonalMemoryCommand(
                message,
                new OfflineCommandRouter.NoteStore() {
                    @Override
                    public String read() {
                        return preferences.getString(PERSONAL_NAME, "");
                    }

                    @Override
                    public void save(String value) {
                        preferences.edit().putString(PERSONAL_NAME, value).apply();
                    }

                    @Override
                    public void clear() {
                        preferences.edit().remove(PERSONAL_NAME).apply();
                    }
                }
        );
        if (personalMemoryReply != null) return personalMemoryReply;

        if (lower.startsWith("remember that ")) {
            String note = message.substring("remember that ".length()).trim();
            if (!note.isEmpty()) {
                preferences.edit().putString(LOCAL_NOTE, note).apply();
                return "Saved privately on this phone: " + note;
            }
        }
        if (lower.contains("what do you remember")
                || lower.contains("what did i ask you to remember")) {
            String note = preferences.getString(LOCAL_NOTE, "");
            return note.isEmpty()
                    ? "I don't have a saved note yet. Say: remember that [your note]."
                    : "Your saved note on this phone is: " + note;
        }
        if (lower.contains("forget what i asked you to remember") || lower.equals("forget that")) {
            preferences.edit().remove(LOCAL_NOTE).apply();
            return "I've cleared the saved Tiny note from this phone.";
        }
        if (OfflineCommandRouter.isDateQuestion(message)) {
            return OfflineCommandRouter.dateReply(new java.util.Date());
        }
        if (lower.contains("offline") || lower.contains("internet") || lower.contains("render")) {
            return "Tiny is currently using on-device basic replies. No Render server or internet connection is required for this fallback. Rich, open-ended conversation still needs an embedded on-device language model, which is not installed yet.";
        }
        String routedHelp = OfflineCommandRouter.helpReply(message);
        if (routedHelp != null) return routedHelp;
        if (lower.contains("help") || lower.contains("what can you do")) {
            return "Offline Tiny can respond to greetings, date/time questions, and explain its current mode. For broader questions, we need to integrate and install a compatible on-device language model.";
        }
        return "I received: \"" + message + "\". I'm running without a server, but this build only has basic offline responses—not a full local AI model yet. The next step is adding an on-device model compatible with your phone.";
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
