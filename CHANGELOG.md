# Changelog

## 0.1.0 (unreleased)
- Project skeleton, Room schema v1 (alarms, alarm history, challenge state).
- Alarm engine: once / weekly / specific dates / date range, DST-aware scheduling.
- AlarmManager.setAlarmClock delivery, foreground ringing service, rising volume, vibration.
- Snooze (length, max count), history, missed-alarm handling, reboot / time / time-zone recovery.
- Full-screen ringing screen (normal mode; challenge screens are placeholders).
- Unit tests for schedule math.
