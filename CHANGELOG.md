# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.0.0]

### Added
- Alarms: create, edit, delete, enable/disable, repeat days, labels, sound, vibration,
  gradual volume, per-alarm snooze, next-alarm summary. Scheduling via
  `AlarmManager.setAlarmClock`, reboot / time-zone / clock-change recovery.
- Three dismissal modes: Normal, Random Text Typing, Universal QR Code (single app-wide
  credential, replaceable, saved/shared/printed from the app) with a delayed emergency stop.
- World clock limited to Asia/Dhaka (Bangladesh), persisted, timers (multiple, background-safe),
  stopwatch with laps, bedtime schedule with wake-up alarm and reminder.
- Home-screen widgets (clock + next alarm, timer shortcut).
- Settings: theme, 12/24 h, week start, snooze, volume, vibration, default sound, language
  architecture, QR management, permissions.
- GitHub Actions CI and tag-triggered release workflow.

### Changed
- Bottom navigation is Alarm, Timer, Stopwatch (the Clock/world-clock tab was removed).
- Home-screen widgets restyled: transparent, large light digital clock with date and next alarm;
  new analogue widget.

### Also
- OEM fast-boot receivers, battery-optimisation shortcut, APK dependency metadata disabled,
  manually runnable release workflow.

### Fixed
- QR scanner crashed in release builds (R8 obfuscation): minification is now opt-in.

### Known status
- Source was written without access to a Flutter/Android toolchain. It has not yet been
  compiled or run on a device; first CI run is the first verification.
