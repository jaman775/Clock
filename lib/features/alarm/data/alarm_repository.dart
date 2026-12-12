import 'package:flutter/foundation.dart';

import '../../../core/constants/app_constants.dart';
import '../../../core/utilities/log.dart';
import '../domain/alarm.dart';
import 'alarm_storage.dart';

class NextAlarm {
  const NextAlarm(this.alarm, this.at);
  final Alarm alarm;
  final DateTime at;
}

class AlarmRepository extends ChangeNotifier {
  AlarmRepository(this._storage);

  final AlarmStorage _storage;
  List<Alarm> _alarms = [];

  /// User-visible alarms (the Bedtime wake-up alarm is managed on its own screen).
  List<Alarm> get alarms {
    final list = _alarms.where((a) => !a.isBedtime).toList()
      ..sort((a, b) => (a.hour * 60 + a.minute).compareTo(b.hour * 60 + b.minute));
    return List.unmodifiable(list);
  }

  List<Alarm> get all => List.unmodifiable(_alarms);

  Alarm? byId(int id) {
    for (final a in _alarms) {
      if (a.id == id) return a;
    }
    return null;
  }

  Future<void> load() async {
    try {
      _alarms = await _storage.load();
    } catch (e, s) {
      logError('AlarmRepository', e, s);
      _alarms = [];
    }
    notifyListeners();
  }

  int nextId() {
    var max = 0;
    for (final a in _alarms) {
      if (a.id != AppConstants.bedtimeAlarmId && a.id > max) max = a.id;
    }
    return max + 1;
  }

  Future<void> upsert(Alarm alarm) async {
    final i = _alarms.indexWhere((a) => a.id == alarm.id);
    if (i >= 0) {
      _alarms[i] = alarm;
    } else {
      _alarms.add(alarm);
    }
    await _persist();
  }

  Future<void> remove(int id) async {
    _alarms.removeWhere((a) => a.id == id);
    await _persist();
  }

  Future<void> setEnabled(int id, bool enabled) async {
    final a = byId(id);
    if (a == null) return;
    await upsert(a.copyWith(enabled: enabled));
  }

  /// Earliest enabled alarm (bedtime wake-up included), or null.
  NextAlarm? nextAlarm(DateTime now) {
    NextAlarm? best;
    for (final a in _alarms) {
      if (!a.enabled) continue;
      final at = a.nextTrigger(now);
      if (at == null) continue;
      if (best == null || at.isBefore(best.at)) best = NextAlarm(a, at);
    }
    return best;
  }

  bool get hasQrAlarms => _alarms.any((a) => a.enabled && a.mode == DismissMode.qr);

  Future<void> _persist() async {
    await _storage.save(_alarms);
    notifyListeners();
  }
}
