# Contributing to Clock

Clock is free software under the GNU GPL v3.0 or later; by contributing you agree your work is released under it.

## Getting started
1. Install JDK 17, the Android SDK (platform 35) and Gradle 8.10.2.
2. `gradle :app:testDebugUnitTest` must pass before you open a pull request.
3. Test alarm changes on a real phone, including with the screen locked.

## Guidelines
- Keep logic in small pure Kotlin files (`NextTrigger`, `TextChallenge`, `TimerOps`, ...) and unit-test it; keep
  Android code thin.
- Every alarm offers exactly three dismissal modes (Normal, Typing, QR). Please do not add more.
- Challenge alarms must never get a Stop / Snooze action, swipe dismissal or hardware-button handling. Do not claim
  to block hardware buttons; Android does not allow it.
- APK size matters (target under 10 MB): avoid new dependencies, bundled assets and native libraries.
- Never commit keystores, `key.properties` or passwords.
