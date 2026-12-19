# Omepikya Focus Mode

Omepikya's focus features are optional additions to the existing command assistant. They do not replace Android, and they do not lock the device into a kiosk mode.

## 1. Use the minimalist Home screen

1. Install and open Omepikya.
2. Open Android Settings and find **Default apps** (the exact menu name varies by device).
3. Open **Home app** and select **Omepikya Home**.
4. To switch back, return to the same Android setting and choose your previous launcher.

Omepikya Home contains a clock, an app search/list, Focus, Insights, and a shortcut back to the command center.

## 2. Start a focus session

1. Open **Focus Mode** from Omepikya Home or the command center menu.
2. Enter the task you want to work on.
3. Select 15, 25, or 50 minutes.
4. Tap **Start focus**. You can pause, resume, or reset the timer.

A completed session is counted in the local daily totals. The finish notification requires notification permission on Android 13 and newer. On Android 12 and newer, Android's **Alarms & reminders** special access allows a more precise finish alert. Without that access, Omepikya uses an inexact alarm fallback, which Android may deliver later.

## 3. Enable optional app interruption

1. In Focus Space, tap **Choose apps to block during focus**.
2. Select the apps you want paused. Android settings, the dialer, system UI, and detected Home launchers are excluded from the picker.
3. Tap **Open Accessibility settings**.
4. Find **Omepikya Focus Access** under downloaded/installed accessibility services and enable it.
5. Return to Omepikya and start a focus session.

When a selected app is opened during an active session, Omepikya displays a focus screen with options to return home or pause the session. Pausing the timer also stops the app interruption.

### What the Accessibility service reads

The service listens for foreground-window state changes and checks the event's app package name against the user's selected list. Its service configuration sets `canRetrieveWindowContent=false`; it does not read screen text, messages, passwords, or typed content.

This is an opt-in distraction aid, not a tamper-proof application lock. The user can pause the session, change the selected apps, or disable the Accessibility service from Android Settings. Manufacturer-specific Android behavior may also differ.

## 4. Enable screen-time insights

1. Open **Insights** from Omepikya Home or the command center menu.
2. Tap **Open Usage Access settings**.
3. Select Omepikya and enable **Usage access**.
4. Return to Insights.

Insights displays aggregate foreground time and the most-used launchable apps for the current day, plus Omepikya's completed focus totals and adjustable daily target. Usage data is read on-device and is not uploaded by this feature.

You can revoke Usage Access at any time in Android Settings.

## 5. Privacy and control

- Omepikya Home is optional; selecting it is an Android system choice.
- Accessibility access is optional and is used only for the app interruption feature.
- Usage Access is optional and is used only for local screen-time summaries.
- Notification and Alarms & reminders access are optional; without them, session tracking still works, but the finish alert may be absent or delayed.
- You can turn off any special access from Android Settings.

## Current limitations

Omepikya is still a regular Android application, not a custom operating system or device-owner controller. It cannot guarantee that a determined user cannot bypass app interruption or disable its permissions. Physical-device testing across Android manufacturers is still required before describing app blocking as fully reliable.
