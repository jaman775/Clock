# Clock

Native Android (Kotlin, Views, Material 3) clock app: alarms, world clock, timers, stopwatch.
GPL-3.0. Functional reference: [Chrono](https://github.com/vicolo-dev/chrono) (no code reused).

## Status: Steps 1-2 of 4

| Step | Scope | State |
|---|---|---|
| 1 | Project skeleton, Gradle, manifest, Room schema, Chrono inventory | Done |
| 2 | Alarm engine, scheduling, recovery, ringing screen, minimal alarm list | Done, **not yet compiled or run** (see below) |
| 3 | Full UI, text challenge, Universal QR system | Next |
| 4 | Timer, stopwatch, world clock, bedtime, widgets, settings, backup | Planned |

**Honest status:** this code was written without Android SDK or Gradle access, so it has never been compiled,
run on a device, or size-measured. Expect to fix a few compile errors on first sync.

## Build
1. Open the folder in Android Studio (current stable). It will create the Gradle wrapper.
2. If prompted, bump `compileSdk`/`targetSdk` in `app/build.gradle.kts` to the latest stable SDK, and update
   plugin versions in the root `build.gradle.kts` if Studio suggests it.
3. Run on an Android 12+ device or emulator. Tests: `./gradlew testDebugUnitTest`.

## Try it
Add an alarm 1-2 minutes ahead. Grant notifications and, on Android 14+, full-screen notifications.
Lock the phone and wait. Test snooze, stop, slide-to-dismiss, reboot, and changing the time zone.

## Docs
- [Chrono feature inventory](docs/CHRONO_FEATURE_INVENTORY.md)
- [Alarm reliability and OS limits](docs/ALARM_RELIABILITY.md)

## Permissions
| Permission | Why |
|---|---|
| POST_NOTIFICATIONS | Alarm, upcoming and missed notifications |
| USE_FULL_SCREEN_INTENT | Show the alarm over the lock screen |
| FOREGROUND_SERVICE(_MEDIA_PLAYBACK) | Keep sound playing while an alarm rings |
| RECEIVE_BOOT_COMPLETED | Re-arm alarms after reboot |
| USE_EXACT_ALARM / SCHEDULE_EXACT_ALARM (<=32) | Optional pre-alarm notification |
| VIBRATE, WAKE_LOCK | Vibration, keep CPU awake while ringing |

No internet permission, accounts, ads or analytics.
