# Chrono feature inventory (Phase 1)

Reference: https://github.com/vicolo-dev/chrono (GPL-3.0)

**Scope and limits of this inventory.** It is based on the repository README, the root file listing and
the project description, fetched from GitHub. The `lib/` source tree and the issue tracker were **not**
read, so implementation details (data model, scheduling code) are not covered.

**Chrono is a Flutter/Dart app, not Kotlin.** Its source cannot be reused in a native Kotlin project, so
Clock is a clean-room reimplementation that uses Chrono only as a functional reference. No Chrono code
is copied; if that changes, GPL-3.0 notices must be preserved.

## A. Implemented in Chrono (per README)

| Area | Feature | Clock status |
|---|---|---|
| Alarms | Schedules: daily, weekly, specific weekdays, specific dates, date range | Engine done (Step 2); editor UI for dates/range in Step 3 |
| Alarms | Melody/ringtone, rising volume, vibration | Playback, rising volume, vibration done; sound picker UI later |
| Alarms | Snooze length, max snoozes, snooze behaviour | Length + max snoozes done (engine) |
| Alarms | Auto-delete dismissed alarms, skip alarms | Auto-delete done; skip-next not yet |
| Alarms | Alarm tasks (math, retype text, sequence) | Clock: retype text + QR only (math/sequence intentionally excluded) |
| Alarms | Dial / spinner / text time pickers | Material dial/keyboard picker only |
| Alarms | Filter and sort, tags | `tag` field stored; UI later |
| Clock | Customizable display, world clocks with relative difference, city search | Later steps |
| Timer | Multiple timers, ringtone/rising volume/vibration, presets, fullscreen, pickers, filter/sort, tags | Later steps |
| Stopwatch | Lap history, elapsed times, comparisons (fastest/slowest/average/previous) | Later steps |
| Appearance | Material You, color/style themes, animations, nav bar styles | Material 3 + dark default; theming later |

## B. Planned in Chrono (README "Todo")

Alarm reliability testing system, vibration patterns, alternative time pickers, array/interval alarms,
more tasks; more color schemes, icon/font themes; alternative duration pickers; widgets (clock, clock
faces, alarms, timers, stopwatch, customization).

## C. New in Clock (not in Chrono)

- QR Code dismissal challenge with one Universal QR credential (generate / scan / replace / recover).
- Per-alarm dismissal method (Normal / Text / QR) with strict anti-accidental-dismissal rules.
- Bedtime / sleep schedule, native widgets (Chrono lists widgets only as planned).
- Pre-alarm notification (listed in the Clock spec; not in Chrono's README).
