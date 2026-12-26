import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'lap_math.dart';

/// Stopwatch whose state is wall-clock based, so it keeps counting correctly while
/// the screen is locked or the app is in the background, and survives process death.
/// (A manual change of the system clock while running would skew the result.)
class StopwatchController extends ChangeNotifier {
  StopwatchController(this._prefs, {int Function()? nowMs})
      : _nowMs = nowMs ?? (() => DateTime.now().millisecondsSinceEpoch);

  static const _key = 'stopwatch_v1';

  final SharedPreferences _prefs;
  final int Function() _nowMs;

  int _accumulatedMs = 0;
  int? _startedAtMs;
  List<int> _lapTotals = [];

  bool get running => _startedAtMs != null;
  bool get hasStarted => running || _accumulatedMs > 0;
  List<Lap> get laps => buildLaps(_lapTotals);

  int elapsedMs() => _accumulatedMs + (running ? _nowMs() - _startedAtMs! : 0);

  void load() {
    final raw = _prefs.getString(_key);
    if (raw == null) return;
    try {
      final j = jsonDecode(raw) as Map<String, dynamic>;
      _accumulatedMs = (j['acc'] as num).toInt();
      _startedAtMs = (j['started'] as num?)?.toInt();
      _lapTotals = ((j['laps'] as List?) ?? const []).map((e) => (e as num).toInt()).toList();
    } catch (_) {
      _accumulatedMs = 0;
      _startedAtMs = null;
      _lapTotals = [];
    }
  }

  void start() {
    if (running) return;
    _startedAtMs = _nowMs();
    _commit();
  }

  void pause() {
    if (!running) return;
    _accumulatedMs += _nowMs() - _startedAtMs!;
    _startedAtMs = null;
    _commit();
  }

  void lap() {
    if (!running) return;
    _lapTotals.add(elapsedMs());
    _commit();
  }

  void clearLaps() {
    _lapTotals = [];
    _commit();
  }

  void reset() {
    _accumulatedMs = 0;
    _startedAtMs = null;
    _lapTotals = [];
    _commit();
  }

  /// Re-reads the clock for listeners (e.g. after the app resumes).
  void refresh() => notifyListeners();

  void _commit() {
    _prefs.setString(
      _key,
      jsonEncode({'acc': _accumulatedMs, 'started': _startedAtMs, 'laps': _lapTotals}),
    );
    notifyListeners();
  }
}
