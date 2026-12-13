# Changelog

Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/); versioning: [SemVer](https://semver.org/).

## [Unreleased]

## [1.0.0]
### Added
- Native Kotlin rewrite (no Flutter): alarms, timers, stopwatch, bedtime, transparent home-screen widgets.
- Dismissal modes Normal / Typing / QR code, with a word-by-word typing check that ignores letter case and
  punctuation, an offline QR scanner with flashlight, and a delayed emergency stop.
- GitHub Actions CI and tag-triggered (or manual) release workflow.

### Known status
- Source was written without access to the Android toolchain: not yet compiled or run on a device. The first CI
  run is the first verification; APK size is unmeasured.
