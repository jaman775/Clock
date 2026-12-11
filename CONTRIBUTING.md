# Contributing

- Kotlin, native Android Views, Material 3, MVVM. Avoid new dependencies (APK size budget).
- Schedule math belongs in `AlarmTimeCalculator` and must have a JVM unit test.
- Any Room schema change needs a `Migration`; never use destructive fallback.
- Dismissal rules are enforced in `AlarmService`, not only in the UI. Do not add notification actions or
  hardware-key handlers that dismiss or snooze challenge alarms.
- Licensed GPL-3.0: contributions are accepted under the same license. If you adapt code from another GPL
  project, keep its copyright notice.
