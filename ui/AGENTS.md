# Omepikya Astryx UI

This directory contains the React 19 UI bundle used by the Android WebView.

## Required design system

- Use `@astryxdesign/core` components for standard controls and surfaces.
- Use the pinned `@astryxdesign/theme-neutral` package and wrap the app in Astryx `Theme`.
- The Omepikya brand overrides are CSS custom properties in `src/styles.css`; do not fork Astryx component source for basic theming.
- Keep all WebView UI usable on narrow Android phone widths and with the system keyboard visible.
- Add accessible labels and visible focus states to custom controls.

## Native boundary

Only call methods on `window.OmepikyaAndroid`. The Android implementation is the source of truth for commands, permissions, app usage, alarms, and notification filters. Never implement privileged Android behavior in JavaScript.

The bridge exposes a narrow allowlist of actions. Do not add generic reflection, arbitrary Intent launching, filesystem access, or arbitrary command execution to the bridge.

## Build

Run `npm install` and `npm run build` in this directory. Vite writes the production bundle to `app/src/main/assets/astryx-ui`, which Gradle packages into the APK.
