# Clock

A native Android clock app written in **Kotlin** (no Flutter, no Compose, no UI library): alarms, timers,
stopwatch and a bedtime schedule, with two optional smart dismissal modes. Original design, Material You
colours from the system theme, dark by default. Package `com.clock.android`, Android 12 (API 31) or newer.
Licensed GPL-3.0-or-later.

> **Status: unbuilt source.** This project was written in an environment without the Android SDK, Gradle or a
> device, so it has **not been compiled, tested or run yet**. The first CI run is the first real check; expect
> to fix some compile errors. The APK size is **unmeasured**: the design aims for well under 10 MB (no native
> libraries, no ML model, no Flutter engine), and CI prints the real size and whether it is under 10 MB.

## Features
- **Alarms**: create / edit / delete / enable, one-time or repeating on any weekdays, label, ringtone picker,
  vibration, gradual volume, per-alarm snooze, "next alarm" summary, exact scheduling with
  `AlarmManager.setAlarmClock`, recovery after reboot, time-zone and clock changes, lock-screen ringing screen.
- **Three dismissal modes (exactly three)**
  - *Normal*: STOP, swipe to dismiss, Snooze, notification actions.
  - *Typing*: type a random built-in sentence. Capital/small letters and punctuation (. , ! ? and the Bengali
    danda) are ignored; every word must be spelled correctly, and wrong / missing / extra words are highlighted.
  - *QR code*: one app-wide QR credential (generate one or scan an existing code), shown in the app and savable,
    shareable and printable; replacing it invalidates the old one for every alarm. The scanner works offline
    (CameraX + ZXing) and has a **flashlight** button for dark rooms.
  - Challenge alarms have no Stop / Snooze / swipe, ordinary notification dismissal does not stop them, and wrong
    answers never silence the alarm.
- **Emergency stop** for challenge alarms (broken camera, lost QR code): appears after 5 minutes of ringing and
  must be held for 10 seconds. A safety cap also stops any alarm after 30 minutes (10 for normal alarms).
- **Timer**: several timers, presets and custom durations, start / pause / resume / reset / delete; completion
  notification with sound and vibration through an exact alarm, so it works with the app closed.
- **Stopwatch**: wall-clock based (correct with the screen off or app killed), laps with fastest / slowest.
- **Bedtime**: bedtime and wake-up schedule, optional wake-up alarm with gentle (rising) volume, bedtime
  reminder notification, weekly overview. It *plans* sleep; it does **not** measure it.
- **Widgets** (transparent, Google-Clock style): digital clock with date and next alarm, analogue clock, timer shortcut.
- **Settings**: theme (dark default / light / system), 12/24 h, week start, snooze, volume, vibration, default
  sound, QR management, permissions, licenses.

## Build
Requirements: JDK 17, Android SDK (platform 35), Gradle 8.10.2 (the repo has no wrapper jar; either install Gradle
or run `gradle wrapper --gradle-version 8.10.2` once).
```bash
gradle :app:testDebugUnitTest          # unit tests
gradle :app:assembleDebug              # debug APK
gradle :app:assembleRelease :app:bundleRelease
```
Outputs: `app/build/outputs/apk/release/app-release.apk`, `app/build/outputs/bundle/release/app-release.aab`.
Release builds use R8 shrinking; pass `-Pclock.minify=false` to turn it off if a release-only problem appears.

### Installing an APK
Allow "Install unknown apps" for your browser / file manager, open the APK and confirm, or
`adb install -r app-release.apk`.

## Architecture
```
app/src/main/kotlin/com/clock/android/
  Alarms / AlarmStore        alarm repository + native store (single source of truth)
  AlarmScheduler / NextTrigger   AlarmManager.setAlarmClock scheduling; pure next-occurrence maths
  AlarmReceiver -> AlarmService -> AlarmActivity
        fires -> foreground service plays sound / vibration -> lock-screen UI
  BootReceiver               reboot, time, time-zone, exact-alarm permission changes
  TimerScheduler / TimerReceiver / Timers     timers (+ pure TimerOps)
  Stopwatch, Bedtime + ReminderScheduler      stopwatch and sleep schedule (+ pure maths)
  TextChallenge, QrCredential, SecureStore    typing check, QR credential, Keystore AES-GCM storage
  QrScannerView, ChallengeViews, ImageActions camera + ZXing, swipe / hold controls, save / share / print
  MainActivity + *Screen     single-activity UI built in code (Ui.kt); Widgets.kt home-screen widgets
```
Design notes: sound and vibration belong to `AlarmService`, not the UI, so closing the ringing screen or a UI crash
never silences an alarm. Alarms use `setAlarmClock` (exact, Doze-exempt, no exact-alarm permission). Timers and
reminders use exact alarms when permitted and fall back to inexact ones.

## QR credential and security
The credential (random 256-bit value, or the content of any scanned QR code) is encrypted with an AES-256-GCM key
held in the Android Keystore and never stored as plain text. Verification compares SHA-256 digests in constant
time. One storage slot only, so replacing it invalidates the old code for every alarm. Because the code must be
shown in the app, it is recoverable inside the app. If no credential exists on the device (for example restored
data) a QR alarm offers a plain Stop button instead of trapping you.

## Android permissions
| Permission | Why |
|---|---|
| `POST_NOTIFICATIONS` | Alarm, timer and bedtime notifications (runtime, Android 13+). |
| `USE_FULL_SCREEN_INTENT` | Show the alarm screen over the lock screen (revocable on 14+). |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK` | Keep the alarm sound playing. |
| `VIBRATE` | Alarm / timer vibration. |
| `RECEIVE_BOOT_COMPLETED` | Re-arm alarms after reboot. |
| `SCHEDULE_EXACT_ALARM` (31-32) / `USE_EXACT_ALARM` (33+) | Exact timer and reminder delivery. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Lets you exempt Clock from battery optimisation. |
| `CAMERA` | Scan the QR code (asked only when scanning). |

## Known Android limitations
- Force-stopping the app, powering off, or aggressive manufacturer battery managers can stop alarms. Clock cannot
  prevent this: exclude it from battery optimisation and allow "auto-start" in your phone's settings.
- Alarms do not ring between a reboot and the first unlock (no direct-boot storage).
- Android does not let apps intercept or disable the power / volume buttons, so none are used.
- Foreground-service notifications can be swiped away on Android 14+; the alarm keeps ringing.
- Full-screen display needs the full-screen-intent permission on Android 14+.
- The stopwatch uses the wall clock; changing the system time while it runs skews it.
- The widget clock follows the system 12/24 h setting, not the in-app setting.
- Printing and sharing the QR code save a copy to Pictures/Clock first.

## GitHub Actions
- `.github/workflows/android.yml` (push / PR to `main`, manual): Java 17, Gradle 8.10.2, unit tests, release APK
  and AAB, size report (with an under-10-MB check), artifacts. Fails on any test or build error.
- `.github/workflows/release.yml` (tag `v*`, or manual run with a tag name): tests, signed build, GitHub Release
  with the APK and AAB and a file-size table.

### Creating a release
```bash
git tag v1.0.0 && git push origin v1.0.0
```
or Actions -> Release -> Run workflow and type a tag such as `v1.0.0`.

### Signing with GitHub Secrets
```bash
keytool -genkey -v -keystore upload-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
base64 -w0 upload-keystore.jks
```
Add repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`,
`ANDROID_KEY_PASSWORD`. Without them the release still builds but is signed with the debug key; the release notes
say so and it cannot go on Google Play. For local signing create `key.properties` (git-ignored) with
`storePassword`, `keyPassword`, `keyAlias`, `storeFile` (path relative to `app/`). Never commit keystores.

## Verification checklist (first build)
- [ ] `gradle :app:testDebugUnitTest` green; release APK + AAB build; note sizes (APK under 10 MB?)
- [ ] On a real Android 12+ phone: one-time and repeating alarms, reboot recovery, time-zone change, locked-screen
      ringing, Normal / Typing / QR dismissal, wrong QR keeps ringing, flashlight, QR replacement invalidates the old
      code, snooze, timer completion with the app closed, bedtime reminder, widgets, permission screens

## Acknowledgements
The open-source [Chrono](https://github.com/vicolo-dev/chrono) app (GPL-3.0) was consulted for OEM boot-receiver
and CI practice. No Chrono source code is copied here. ZXing core and AndroidX / CameraX are Apache-2.0.

## License
GPL-3.0-or-later. See [LICENSE](LICENSE). Clock comes with ABSOLUTELY NO WARRANTY.
