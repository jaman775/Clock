import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../core/constants/app_constants.dart';
import '../../core/platform/native_bridge.dart';
import '../../core/utilities/log.dart';
import '../alarm/data/alarm_repository.dart';
import '../alarm/domain/alarm.dart';
import 'bedtime_settings.dart';

/// Stores the sleep schedule and keeps two things in sync with it:
/// the wake-up alarm (a regular alarm, hidden from the Alarm tab) and the
/// native bedtime reminder notification.
///
/// This feature only plans sleep. It does not measure it.
class BedtimeRepository extends ChangeNotifier {
  BedtimeRepository(this._prefs, this._alarms, this._bridge);

  static const _key = 'bedtime_v1';
  final SharedPreferences _prefs;
  final AlarmRepository _alarms;
  final NativeBridge? _bridge;
  BedtimeSettings _settings = const BedtimeSettings();

  BedtimeSettings get settings => _settings;

  void load() {
    final raw = _prefs.getString(_key);
    if (raw == null) return;
    try {
      _settings = BedtimeSettings.fromJson(Map<String, dynamic>.from(jsonDecode(raw) as Map));
    } catch (e, s) {
      logError('Bedtime', e, s);
    }
  }

  Future<void> update(BedtimeSettings next) async {
    _settings = next;
    await _prefs.setString(_key, jsonEncode(next.toJson()));
    await _apply();
    notifyListeners();
  }

  Future<void> _apply() async {
    final s = _settings;
    final existing = _alarms.byId(AppConstants.bedtimeAlarmId);
    if (s.wakeAlarmEnabled && s.wakeDays.isNotEmpty) {
      await _alarms.upsert(Alarm(
        id: AppConstants.bedtimeAlarmId,
        hour: s.wakeHour,
        minute: s.wakeMinute,
        label: 'Wake up',
        repeatDays: s.wakeDays,
        enabled: true,
        gradualVolume: s.gentleWake, // gentle wake-up = slowly rising volume
        mode: existing?.mode ?? DismissMode.normal,
        soundUri: existing?.soundUri,
        snoozeMinutes: existing?.snoozeMinutes ?? 10,
        isBedtime: true,
      ));
    } else if (existing != null) {
      await _alarms.remove(AppConstants.bedtimeAlarmId);
    }

    final r = computeReminderSchedule(
      bedHour: s.bedHour,
      bedMinute: s.bedMinute,
      wakeHour: s.wakeHour,
      wakeMinute: s.wakeMinute,
      leadMinutes: s.reminderLeadMinutes,
      wakeDays: s.wakeDays,
    );
    try {
      await _bridge?.configureBedtimeReminder(jsonEncode({
        'enabled': s.reminderEnabled && r.days.isNotEmpty,
        'hour': r.hour,
        'minute': r.minute,
        'days': (r.days.toList()..sort()),
        'title': 'Bedtime soon',
        'body': 'Time to start winding down for the night.',
      }));
    } catch (e, st) {
      logError('Bedtime', e, st);
    }
  }
}
