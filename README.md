<p align="center"><img src="docs/logo.png" width="128" alt="Clock logo"></p>

# Clock

A feature-rich Android clock app built with Flutter (Dart) and native Kotlin: alarms, world
clock, timers, stopwatch and bedtime planning. Original design, Material 3 inspired, dark by
default. Package `com.clock.android`, minimum Android 12 (API 31). Licensed GPL-3.0-or-later.

> **Status: unbuilt source.** This project was generated in an environment without Flutter, the
> Android SDK or a device, so it has **not been compiled, analyzed, tested or run yet**. The
> CI workflow is the first real verification. Expect to fix a few compile/analyzer issues on the
> first run, and treat APK/AAB sizes as unmeasured. See "Verification checklist" below.

## Screenshots
_None yet. After the first successful build, add images to `docs/screenshots/` and link them here._

## Features
- **Alarms**: create/edit/delete/enable, one-time or repeating (any weekdays), labels, ringtone
  picker, vibration, gradual volume, per-alarm snooze length, next-alarm summary, persistent
  storage, exact scheduling, reboot / time-zone / clock-change recovery, lock-screen ringing screen.
- **Dismissal modes (exactly three)**
  - *Normal*: STOP button, swipe to dismiss, Snooze, notification actions.
  - *Random Text Typing*: type a random built-in sentence. Capital/small letters and punctuation (. , ! ? and the Bengali danda) are ignored; every word must be spelled correctly. Wrong, missing and extra words are highlighted.
  - *Universal QR Code*: one app-wide QR credential ("Create a QR code" always makes the same code, with the text "ঘুমের চেয়ে সালাত উত্তম", so it only has to be printed once; or scan an existing code; the scanner has a flashlight button for dark rooms), shown
    in-app, savable/shareable/printable, replaceable (replacing invalidates the old one).
  - Challenge alarms have no Stop/Snooze, no swipe, no notification dismissal; wrong answers
    never silence the alarm.
- **Timer**: multiple timers, presets and custom durations, start/pause/resume/reset/delete,
  completion notification with sound and vibration via an exact alarm (works with the app closed).
- **Stopwatch**: wall-clock based (correct with screen off / app backgrounded / process death),
  laps with fastest/slowest comparison, clear laps.
- **Bedtime**: bedtime and wake-up schedule, optional wake-up alarm with gentle (rising) volume,
  bedtime reminder notification, weekly overview. It *plans* sleep; it does **not** measure it.
- **Widget** (transparent, Google-Clock style): one home-screen clock widget with a large bold time and the date (no alarm time shown).
- **Settings**: theme (dark default / light / system), 12/24 h, snooze, volume,
  vibration, default sound, language (English and বাংলা), QR management, permissions.

## Requirements
- Flutter stable (Dart 3.5+), JDK 17, Android SDK with a platform for API 34+.
- Device or emulator running Android 12 (API 31) or newer.

## Setup and build
```bash
flutter pub get
flutter analyze --no-fatal-infos
flutter test
(cd android && ./gradlew :app:testDebugUnitTest)   # Kotlin unit tests

flutter run                                        # debug on a connected device
flutter build apk --release                        # universal APK
flutter build apk --release --split-per-abi        # smaller per-ABI APKs
flutter build appbundle --release                  # AAB for Google Play
```
Outputs: `build/app/outputs/flutter-apk/` and `build/app/outputs/bundle/release/`.

If Gradle/AGP versions in `android/` are rejected by your Flutter version, run
`flutter create --platforms=android --project-name scratch_app .` in a scratch directory and copy the plugin/AGP/Gradle
versions from its `settings.gradle.kts` and `gradle-wrapper.properties`. The Gradle wrapper
scripts and jar are not committed; Flutter injects them on first build.

### Installing an APK
Enable "Install unknown apps" for your browser/file manager, open the APK, confirm. Or
`adb install -r app-arm64-v8a-release.apk`. Pick the APK matching your CPU (most phones: arm64-v8a).

## Native interface (Flutter <-> Kotlin)
One MethodChannel, `com.clock.android/native` (`NativeBridge` <-> `ClockChannel`):
`permissionStatus`, `requestPermission`, `openSettings`, `loadAlarms`, `saveAlarms`,
`saveSettings`, `scheduleTimer`, `cancelTimer`, `configureBedtimeReminder`, `getRingContext`,
`getLaunchTab`, `stopAlarm`, `snoozeAlarm`, `pickRingtone`, `ringtoneTitle`, `saveImage`,
`shareImage`, `printImage`, `updateWidgets`.

## Architecture
```
lib/
  main.dart                 entry; starts RingApp when launched by AlarmActivity
  app/                      app widget, theme, shell, service locator
  core/                     constants, utilities, NativeBridge
  features/
    alarm/{domain,data,presentation}
    text_challenge/  qr_credential/  timer/  stopwatch/  bedtime/  settings/
android/app/src/main/kotlin/com/clock/android/
  AlarmStore        native source of truth for alarms/snoozes/timers/settings (SharedPreferences)
  AlarmScheduler    AlarmManager.setAlarmClock scheduling, NextTrigger (pure, unit-tested)
  AlarmReceiver     fires -> disables one-time / arms next repeat -> starts AlarmService
  AlarmService      foreground service: sound (USAGE_ALARM), vibration, wake lock, notification
  AlarmActivity     FlutterActivity shown over the lock screen (ringing UI)
  BootReceiver      reboot / time / time-zone / exact-alarm-permission changes
  TimerScheduler/TimerReceiver, ReminderScheduler, Widgets, ClockChannel
```
Design notes:
- Sound and vibration belong to `AlarmService`, not the UI, so a UI crash or closing the screen
  never silences an alarm and a wrong challenge answer cannot stop it.
- Alarms use `setAlarmClock` (exact, Doze-exempt, no exact-alarm permission needed). Timers and
  reminders use exact alarms when permitted and fall back to inexact otherwise.
- Dart persists alarms through the native store (`loadAlarms`/`saveAlarms`) so reboot recovery
  works without starting Flutter.

## QR credential and emergency recovery
The credential (random 256-bit value, or any scanned QR content) is stored encrypted via the
Android Keystore (`flutter_secure_storage`). Verification compares SHA-256 digests in constant
time. One slot only, so replacing it invalidates the old code for every alarm.
Because the QR must be displayed in-app, the value is recoverable inside the app.

Emergency recovery for broken camera / lost code: a challenge alarm shows an **Emergency stop**
only after ringing for 5 minutes, and it must be held for 10 seconds. A native safety cap also
stops any alarm after 30 minutes (10 for normal alarms). If no QR credential exists on the
device (e.g. restored data) a QR alarm offers a plain stop instead of trapping you.

## Android permissions
| Permission | Why |
|---|---|
| `POST_NOTIFICATIONS` | Alarm, timer and bedtime notifications (runtime, Android 13+). |
| `USE_FULL_SCREEN_INTENT` | Show the alarm screen over the lock screen (can be revoked on 14+). |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK` | Keep the alarm sound playing reliably. |
| `VIBRATE` | Alarm / timer vibration. |
| `RECEIVE_BOOT_COMPLETED` | Re-arm alarms after reboot. |
| `SCHEDULE_EXACT_ALARM` (API 31-32) / `USE_EXACT_ALARM` (33+) | Exact timer and reminder delivery. |
| `CAMERA` | Scan the QR code (asked only when scanning). |

## Known tooling note
Recent Flutter stable releases mark `package:flutter/material.dart` as deprecated in favour of the
`material_ui` package. This only produces `info` messages (CI runs `flutter analyze --no-fatal-infos`);
migrating the imports is a planned follow-up once the new package API is verified on a real build.

## Known Android limitations
- Force-stopping the app, powering off, or some manufacturers' aggressive battery managers can
  prevent alarms. Clock cannot prevent this; exclude it from battery optimisation if alarms are late.
- Alarms do not ring between a reboot and the first unlock (no direct-boot storage).
- Android does not let apps intercept or disable power/volume buttons, so none are used.
- Ongoing notifications of foreground services can be swiped away on Android 14+; the alarm keeps
  ringing and the screen can be reopened by tapping the notification again only if it is still shown.
  The full-screen UI is the primary dismissal path.
- Full-screen display needs the full-screen-intent permission on Android 14+.
- Stopwatch uses the wall clock; changing the system time while it runs skews it.
- Widget clock follows the system 12/24 h setting, not the in-app setting.

## GitHub Actions
- `.github/workflows/flutter-android.yml` (push/PR to `main`, manual): Java 17, stable Flutter,
  `pub get`, `analyze`, `test`, Kotlin unit tests, release APK, per-ABI APKs and AAB, uploads
  artifacts and writes a size table to the job summary. Fails on any error.
- `.github/workflows/release.yml` (tag `v*`, or manual run with a tag name): same checks, builds with `--build-name` from the
  tag, attaches APKs and AAB to a GitHub Release.

### Creating a release
Either push a tag:
```bash
git tag v1.0.0 && git push origin v1.0.0
```
or open **Actions -> Release -> Run workflow** and type a tag such as `v1.0.0`.


### Signing with GitHub Secrets
Create a keystore once and keep it safe (never commit it):
```bash
keytool -genkey -v -keystore upload-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
base64 -w0 upload-keystore.jks    # macOS: base64 -i upload-keystore.jks
```
Add repository secrets (Settings -> Secrets and variables -> Actions):
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
Without them the release workflow still builds, but files are signed with the debug key; the release
notes say so and they cannot be published on Google Play. For local signing create
`android/key.properties` (git-ignored) with `storePassword`, `keyPassword`, `keyAlias`, `storeFile`.

## APK size
Target: **under 10 MB** for the arm64-v8a APK (the file almost every modern phone needs). Install
`app-arm64-v8a-release.apk`; the build no longer produces a large "universal" APK. All numbers below are
**estimates until a real build is measured**; CI prints the real sizes and whether the arm64 APK is under 10 MB.

How the Flutter app is kept small:
- **No ML Kit.** The QR scanner is a small native Kotlin screen (`QrScanActivity`: CameraX + ZXing, pure Java,
  works offline, flashlight button). The QR image is also rendered natively with ZXing. This removed
  `mobile_scanner` and `qr_flutter`, the biggest size contributors after the Flutter engine itself.
- No `flutter_secure_storage` (about 60 lines of Keystore AES-GCM in `SecureStore.kt` instead), no bundled fonts or
  images (vector icons only, tree-shaken Material icons), only three small Dart dependencies
  (`shared_preferences`, `crypto`, plus Flutter itself).
- One APK per CPU (`--split-per-abi --target-platform android-arm64`, arm64 only), Dart obfuscation with split debug info, R8 code and
  resource shrinking, compressed native libraries, English-only library resources, vector-only launcher icon
  (no PNGs). The CI job summary lists the largest files inside the arm64 APK so the next cut is obvious.
- The Flutter engine (roughly 5-6 MB per ABI) cannot be removed, so a Flutter app will not get below that.
  If the real arm64 APK is still above 10 MB, send me the CI size table.

## Verification checklist (to do on first build)
- [ ] `flutter analyze` / `flutter test` / Kotlin unit tests green
- [ ] Release APK and AAB build; note sizes
- [ ] On a real Android 12+ device: one-time alarm, repeating alarm, reboot recovery, time-zone
      change, locked-screen ringing, Normal / Typing / QR dismissal, wrong QR keeps ringing,
      QR replacement invalidates old code, snooze, timer completion with app closed, bedtime
      reminder, widgets, exact-alarm and full-screen-intent permission flows

## Acknowledgements
The open-source [Chrono](https://github.com/vicolo-dev/chrono) clock app (GPL-3.0) was used as a
reference for build/CI practice and OEM-boot handling. No Chrono source code is copied into this project.

## License
GPL-3.0-or-later. See [LICENSE](LICENSE). Clock comes with ABSOLUTELY NO WARRANTY.
