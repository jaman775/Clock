# Alarm reliability notes

## How alarms are delivered
1. The ring is armed with `AlarmManager.setAlarmClock()`: exempt from Doze, shown by the system as the
   next alarm, no exact-alarm permission required.
2. `AlarmReceiver` starts `AlarmService` (foreground, `mediaPlayback`), which plays sound on the alarm
   stream, vibrates and posts a full-screen notification that opens `RingingActivity`.
3. When an alarm fires, the next occurrence is armed immediately, so the chain survives even if the user
   ignores the alarm.
4. The service stops itself when nothing is ringing. There is no permanent background service.

## Recovery
| Event | Behaviour |
|---|---|
| Reboot / app update | Stored trigger time re-armed. Overdue alarms are logged as **missed** and a notification is shown. (Android 15 does not allow starting a media-playback foreground service from `BOOT_COMPLETED`, so ringing late is not possible.) |
| Time zone / manual time change | Alarms recomputed from the new wall clock (07:00 stays 07:00 local). |
| DST | Gap: shifted forward by the gap length. Overlap: earlier instant. Covered by unit tests. |
| Process death | State is in Room; the service uses `START_REDELIVER_INTENT`. |
| App opened | All alarms re-synced as a safety net. |

## Limits you must know about
- **Full-screen intent (Android 14+)** can be revoked by the user. Without it the alarm still rings, but the
  screen only appears as a heads-up notification. The app asks for the permission on first launch.
- **Alarm stream volume 0** is silent; Android does not let apps override it. Vibration still runs if enabled.
- **Do Not Disturb** normally allows alarms; user-configured exceptions may differ.
- **Manufacturer battery managers** (Xiaomi, Huawei, Oppo, Samsung, ...) sometimes kill apps despite
  `setAlarmClock()`. If alarms are missed, disable battery optimisation for Clock; see https://dontkillmyapp.com.
- **Power / Volume / navigation keys** cannot be intercepted by normal apps. Clock does not try. It makes
  them harmless instead: sound lives in the service, so turning the screen off does not stop it, and no key
  is mapped to dismiss or snooze.
- `USE_EXACT_ALARM` is restricted by Google Play to alarm/calendar apps, which Clock qualifies as.
