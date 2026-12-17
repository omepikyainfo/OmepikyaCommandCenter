# Omepikya Command Center

Omepikya Command Center is an Android command-and-control assistant that accepts natural-language text and voice commands and routes them through a safety-aware execution pipeline. The Android app now also includes the first foundation of **Omepikya Home**, a minimalist launcher that can be selected through Android's Home role.

## Current architecture

The current codebase is a unified Phase 9 command-center baseline with a separate launcher entry point.

**Command pipeline**

Input → normalization → alias/context resolution → intent intelligence → confidence gate → safety gate → planning/workflow → execution coordinator → verification/recovery → learning/context update.

**Launcher pipeline**

Android Home role → Omepikya Home → installed launchable-app discovery → app search → app launch / app-info settings.

### Major subsystems

- `core` — command orchestration and command results
- `nlp` — intent parsing and entity extraction
- `intelligence` — normalization, confidence, learning, entity resolution and proactive behavior
- `context` — short-lived command context
- `memory` — persistent memory, conversation memory and preferences
- `planning` — multi-step command planning
- `execution` — execution coordination, history, tracing and recovery
- `router` — action registration and dispatch
- `bridge` — Android/system integration
- `security` — confirmation and sensitive-action protection
- `autonomous` — autonomous goals, execution and replanning
- `automation` — workflows and scheduled automation foundations
- `plugins` — plugin runtime and event bus
- `voice` — speech recognition/result handling and text-to-speech integration
- `ui` — command, voice and settings screens
- `launcher` — separate minimalist Android Home activity and app drawer

## Omepikya Home — current scope

The first launcher foundation includes:

- An independent Android `HOME` / `DEFAULT` activity; the existing Command Center remains the normal app-icon entry point.
- A minimalist dark home screen with a live clock and date.
- Discovery of launchable apps using Android package visibility declarations.
- Alphabetical app list, text search and tap-to-launch.
- Long-press app rows to open that app's Android App Info screen.
- A user-initiated Android Home-role request on Android 10+ and the Home settings fallback on older Android versions.
- A Screen time dashboard that reads today's app foreground-time totals and a seven-day usage chart from Android Usage Events after the user explicitly enables Usage Access in Settings.
- Focus sessions with 25/45/60/90-minute presets, pause/resume, early finish, a persistent alarm-backed timer, reboot restoration and an end-of-session notification.\n- Weekly focus schedules with selectable weekdays, a local start time and a 25/45/60/90-minute session; the next occurrence is restored after reboot and device time/time-zone changes.\n- Focus modes for Do Not Disturb, Sleep (alarms only), Reduce Interruptions and Work, backed by Android's Notification Policy access. The user must grant access in Android Settings; Omepikya stores and restores the previous interruption filter when the mode is turned off.

Focus sessions and weekly schedules are timers only: they continue while the user switches apps, but this version does not block apps or track what the user does during a focus block. A scheduled occurrence is skipped rather than interrupting a session that is already running or paused. When exact-alarm access is unavailable, Android may deliver a scheduled start later than its selected time. App usage limits, blocking, widgets, folders, gestures and deep theme customization remain future phases and must follow Android platform rules and explicit user consent.

## Astryx UI integration

The Command Center screen is being migrated to Meta's Astryx design system in `ui/`:

- React 19 + published `@astryxdesign/core` and the matching `@astryxdesign/theme-neutral` package.
- Vite builds a local, bundled UI into `app/src/main/assets/astryx-ui`; the Android app does not fetch UI code or fonts from a CDN at runtime.
- `MainActivity` hosts the bundle with AndroidX WebKit's `WebViewAssetLoader`.
- A narrow `OmepikyaAndroid` JavaScript bridge calls the existing command, voice, history, focus and screen-time entry points. It does not expose arbitrary Intent creation, reflection, filesystem access or generic command execution.
- The Java command engine, safety checks, runtime permissions, launcher, usage access, alarms and notification-policy controls remain native Android code.

**Build prerequisite:** Node.js 20.19+ (or 22.12+) and npm. Gradle runs the `ui` npm install and Vite production build before Android asset packaging. For a UI-only preview, run `npm install` and `npm run dev` from `ui/`.

## Omepikya UI/UX direction

The app is moving to one consistent, dark, text-first interface across its launcher and command tools:

- **Home:** minimalist searchable app list, live clock/date, and direct entry points to Command Center and wellbeing controls.
- **Command Center:** clear command composer, quick actions, execution status/console, history, automations and help, with direct Screen time and Focus navigation.
- **Screen time:** today's usage total, seven-day usage chart and per-app breakdown.
- **Focus:** interruption profiles, one-off focus timer and recurring weekly schedules.
- **Tiny chat and Help:** dark surfaces and shared type/color treatment.

Focus profiles change Android's system interruption filter only after the user grants Notification Policy access. They do not block apps or selectively mute a person inside every third-party app. App limits and app blocking are not implemented in this release.

## Supported command categories

The current intent layer includes support for application opening/closing, Android settings navigation, media, communication, automation, navigation, device actions and information requests, with additional entities and actions implemented by the router.

Examples:

- `Open YouTube`
- `Open Wi-Fi settings`
- `Open Bluetooth settings`
- `Open display settings`
- `Send a WhatsApp message to Rahul saying hello`
- `Call Rahul`
- `Run workflow morning routine`

Availability of an action still depends on Android permissions, platform restrictions and the implementation of the corresponding action.

## Safety model

Sensitive operations are not intended to run silently. The command pipeline includes confidence and safety gates, confirmation handling, execution tracing and bounded recovery. Android platform restrictions are respected rather than bypassed.

## Build requirements

- Android Gradle Plugin `7.4.2`
- Gradle `7.5`
- compile/target SDK `34`
- Minimum SDK `23`
- AndroidX + Material dependencies
- Java 8 source/target compatibility

AGP 7.4.2 itself requires a modern JDK (JDK 11 is the supported runtime). Java 8 remains the source/target language level for compatibility with the existing codebase.

## Verification

Run the standard checks from the project root:

    ./gradlew test
    ./gradlew assembleDebug

For release validation, also run:

    ./gradlew assembleRelease

## Refactoring direction

`CommandBrain` remains the orchestration boundary, but reusable parsing/formatting/context helper logic has been extracted to `CommandBrainSupport`. New command capabilities should be implemented in their subsystem rather than adding action-specific logic to the brain itself.

Keep the command dependency direction clear:

UI/Voice → CommandBrain → Intelligence/Planning/Safety → ExecutionCoordinator → ActionRouter → Actions/SystemBridge.

Keep the launcher independent of command execution:

LauncherActivity → Android PackageManager / Home role → installed app launch intents.

Autonomous execution should continue to route generated steps through `CommandBrain` so the same safety, confidence and execution lifecycle applies to both direct and autonomous commands.
