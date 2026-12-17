package com.omepikya.commandcenter.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Delivers focus-session completion alarms and restores timers after reboot. */
public final class FocusSessionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;

        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)) {
            FocusSessionManager.restoreAfterBoot(context);
            return;
        }

        if (FocusSessionManager.ACTION_COMPLETE.equals(action)) {
            FocusSessionManager.completeIfDue(context);
        }
    }
}
