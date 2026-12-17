package com.omepikya.commandcenter.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Delivers focus alarms and restores session/schedule timers after system changes. */
public final class FocusSessionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;

        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            FocusSessionManager.restoreAfterBoot(context);
            FocusScheduleManager.restore(context);
            return;
        }

        if (FocusSessionManager.ACTION_COMPLETE.equals(action)) {
            FocusSessionManager.completeIfDue(context);
            return;
        }

        if (FocusScheduleManager.ACTION_SCHEDULE_START.equals(action)) {
            FocusScheduleManager.onScheduledStart(context);
        }
    }
}
