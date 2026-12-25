package com.omepikya.commandcenter;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Completes a focus session even if the Focus screen is no longer in the foreground. */
public class FocusSessionAlarmReceiver extends BroadcastReceiver {
    public static final String EXTRA_SESSION_ID = "focus_session_id";

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        long sessionId = intent.getLongExtra(EXTRA_SESSION_ID, 0L);
        if (FocusSessionStats.completeIfDue(context, sessionId)) {
            android.content.SharedPreferences prefs =
                    context.getSharedPreferences("omepikya_focus", Context.MODE_PRIVATE);
            FocusSessionStats.postCompletionNotification(
                    context, prefs.getInt("minutes", 25));
        }
    }
}
