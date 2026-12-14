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
- "Create a QR code" always creates the same fixed code (text: ঘুমের চেয়ে সালাত উত্তম); removed "Test scanner", "Week starts on" and
  the licenses row; only the transparent clock widget remains (bold time, no alarm time).
- APK size work: QR scanning and QR image rendering moved to a small native Kotlin screen (CameraX + ZXing, offline,
  flashlight) instead of ML Kit; native Keystore storage instead of flutter_secure_storage; R8 on; one small APK per CPU;
  obfuscated / split debug info. New "Test scanner" button on the QR screen.
- Typing challenge ignores letter case and punctuation and shows which words are wrong, missing or extra.
- QR scanner: flashlight button.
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
