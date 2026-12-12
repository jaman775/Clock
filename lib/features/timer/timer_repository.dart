import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../core/platform/native_bridge.dart';
import '../../core/utilities/log.dart';
import 'timer_model.dart';

/// Schedules the completion notification natively (exact alarm + notification
/// with sound/vibration), so timers finish even when the app is closed.
abstract class TimerScheduler {
  Future<void> schedule(int id, DateTime endAt, String label);
  Future<void> cancel(int id);
}

class NativeTimerScheduler implements TimerScheduler {
  NativeTimerScheduler(this._bridge);
  final NativeBridge _bridge;

  @override
  Future<void> schedule(int id, DateTime endAt, String label) =>
      _bridge.scheduleTimer(id, endAt.millisecondsSinceEpoch, label);

  @override
  Future<void> cancel(int id) => _bridge.cancelTimer(id);
}

class TimerRepository extends ChangeNotifier {
  TimerRepository(this._prefs, this._scheduler, {DateTime Function()? clock})
      : _clock = clock ?? DateTime.now;

  static const _key = 'timers_v1';

  final SharedPreferences _prefs;
  final TimerScheduler _scheduler;
  final DateTime Function() _clock;
  List<TimerItem> _timers = [];

  List<TimerItem> get timers => List.unmodifiable(_timers);
  bool get hasRunning => _timers.any((t) => t.status == TimerStatus.running);
  DateTime get now => _clock();

  void load() {
    try {
      final raw = _prefs.getString(_key);
      if (raw != null) {
        _timers = (jsonDecode(raw) as List<dynamic>)
            .map((e) => TimerItem.fromJson(Map<String, dynamic>.from(e as Map)))
            .toList();
      }
    } catch (e, s) {
      logError('TimerRepository', e, s);
      _timers = [];
    }
    tick(); // mark timers that finished while the app was closed
  }

  int _nextId() => _timers.fold<int>(0, (m, t) => t.id > m ? t.id : m) + 1;

  Future<TimerItem> add(Duration duration, {String label = '', bool start = true}) async {
    final item = TimerItem(id: _nextId(), durationMs: duration.inMilliseconds, label: label);
    _timers.add(item);
    await _save();
    if (start) await this.start(item.id);
    return byId(item.id)!;
  }

  TimerItem? byId(int id) {
    for (final t in _timers) {
      if (t.id == id) return t;
    }
    return null;
  }

  Future<void> start(int id) async {
    final t = byId(id);
    if (t == null || t.status == TimerStatus.running) return;
    var remaining = t.status == TimerStatus.finished ? t.durationMs : t.remainingMs;
    if (remaining <= 0) remaining = t.durationMs;
    final endAt = _clock().add(Duration(milliseconds: remaining));
    _replace(t.copyWith(
      status: TimerStatus.running,
      remainingMs: remaining,
      endAtMs: endAt.millisecondsSinceEpoch,
    ));
    await _scheduler.schedule(id, endAt, t.label);
    await _save();
  }

  Future<void> pause(int id) async {
    final t = byId(id);
    if (t == null || t.status != TimerStatus.running) return;
    final left = t.remaining(_clock()).inMilliseconds;
    _replace(t.copyWith(status: TimerStatus.paused, remainingMs: left, clearEnd: true));
    await _scheduler.cancel(id);
    await _save();
  }

  Future<void> reset(int id) async {
    final t = byId(id);
    if (t == null) return;
    _replace(t.copyWith(status: TimerStatus.idle, remainingMs: t.durationMs, clearEnd: true));
    await _scheduler.cancel(id);
    await _save();
  }

  Future<void> remove(int id) async {
    _timers.removeWhere((t) => t.id == id);
    await _scheduler.cancel(id);
    await _save();
  }

  /// Marks running timers whose end time has passed as finished.
  /// Returns true when something changed.
  bool tick() {
    var changed = false;
    final nowMs = _clock().millisecondsSinceEpoch;
    for (var i = 0; i < _timers.length; i++) {
      final t = _timers[i];
      if (t.status == TimerStatus.running && t.endAtMs != null && nowMs >= t.endAtMs!) {
        _timers[i] = t.copyWith(status: TimerStatus.finished, remainingMs: 0, clearEnd: true);
        changed = true;
      }
    }
    if (changed) {
      _save();
      notifyListeners();
    }
    return changed;
  }

  void _replace(TimerItem t) {
    final i = _timers.indexWhere((e) => e.id == t.id);
    if (i >= 0) _timers[i] = t;
  }

  Future<void> _save() async {
    await _prefs.setString(_key, jsonEncode(_timers.map((t) => t.toJson()).toList()));
    notifyListeners();
  }
}
