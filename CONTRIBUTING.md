# Contributing to Clock

Thanks for helping! Clock is free software licensed under the GNU GPL v3.0 or later; by
contributing you agree your work is released under the same license.

## Getting started
1. Install the stable Flutter SDK, JDK 17 and the Android SDK (API 31+ platform).
2. `flutter pub get`
3. `flutter analyze` and `flutter test` must pass before you open a pull request.
4. Kotlin unit tests: `cd android && ./gradlew :app:testDebugUnitTest`.

## Guidelines
- Keep UI (`presentation/`), logic (`domain/`) and storage (`data/`) separate.
- Alarm scheduling logic exists in Dart (`alarm_schedule.dart`) and Kotlin (`NextTrigger.kt`).
  Change both together and update both test suites.
- The only Dart <-> Kotlin interface is `lib/core/platform/native_bridge.dart` <->
  `ClockChannel.kt`. Add new native calls there and document them in the README.
- Every alarm offers exactly three dismissal modes (Normal, Typing, QR). Please do not add more.
- Challenge alarms must never get a Stop/Snooze action, a swipe dismissal, or any hardware
  button handling. Do not claim to block hardware buttons; Android does not allow it.
- Do not add dependencies without a strong reason (APK size and trust surface).
- Never commit keystores, `key.properties` or passwords.

## Pull requests
Describe what changed and how you tested it (device/emulator, Android version). Screenshots help
for UI changes. Test alarm changes on a real device, including with the screen locked.
