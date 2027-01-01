# 2. Architecture

- Language/UI: Kotlin + Jetpack Compose (Material 3), minSdk 26, targetSdk 34
- Build: Gradle on GitHub Actions (no local tooling needed)
- Storage: SharedPreferences (settings, daily counters, per-day history "h_YYYY-MM-DD" = minutes,scrolls,opens)
- No network, no INTERNET permission, no database server

## Components
- `GuardService` (AccessibilityService): listens to window-change and scroll events. Starts PauseActivity when a guarded app opens, tracks session time, counts scrolls, enforces limits every 15 s.
- `PauseActivity`: pause / block screen. Continue starts a session; Close sends the user Home.
- `MainActivity`: setup, stats, settings, app picker.
- `Prefs`: all storage plus the daily rollover (saves yesterday, clears counters).
- `Logic`: pure functions (delay, quiet hours, streak, brain state) covered by unit tests.

## Decision order when a guarded app opens
1. Quiet hours -> block
2. Daily time used >= limit -> block
3. Opens today >= open limit -> block
4. Scrolls today >= scroll cap -> block
5. Otherwise show the pause with delay = base + step * (opens so far), max 120 s

## Permissions
Only the Accessibility Service (user-enabled, with an in-app disclosure). `queries` for launchable apps instead of QUERY_ALL_PACKAGES.

## Known limits
- Scroll count is "swipes in a guarded app", not only reels
- Some phone brands kill background services; users may need to allow autostart
- Time is counted from foreground events, so it can differ slightly from Digital Wellbeing
