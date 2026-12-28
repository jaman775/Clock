import 'dart:convert';

import '../../../core/platform/native_bridge.dart';
import '../domain/alarm.dart';

/// Persistence port. Production uses the native store (which also re-arms
/// AlarmManager); tests use an in-memory implementation.
abstract class AlarmStorage {
  Future<List<Alarm>> load();
  Future<void> save(List<Alarm> alarms);
}

class NativeAlarmStorage implements AlarmStorage {
  NativeAlarmStorage(this._bridge);
  final NativeBridge _bridge;

  @override
  Future<List<Alarm>> load() async {
    final raw = await _bridge.loadAlarms();
    final list = jsonDecode(raw) as List<dynamic>;
    return list.map((e) => Alarm.fromJson(Map<String, dynamic>.from(e as Map))).toList();
  }

  @override
  Future<void> save(List<Alarm> alarms) =>
      _bridge.saveAlarms(jsonEncode(alarms.map((a) => a.toJson()).toList()));
}

class InMemoryAlarmStorage implements AlarmStorage {
  String _json = '[]';

  @override
  Future<List<Alarm>> load() async => (jsonDecode(_json) as List<dynamic>)
      .map((e) => Alarm.fromJson(Map<String, dynamic>.from(e as Map)))
      .toList();

  @override
  Future<void> save(List<Alarm> alarms) async =>
      _json = jsonEncode(alarms.map((a) => a.toJson()).toList());
}
