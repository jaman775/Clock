import 'package:flutter/widgets.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../core/platform/native_bridge.dart';
import '../features/alarm/data/alarm_repository.dart';
import '../features/alarm/data/alarm_storage.dart';
import '../features/bedtime/bedtime_repository.dart';
import '../features/qr_credential/qr_credential_repository.dart';
import '../features/settings/settings_repository.dart';
import '../features/stopwatch/stopwatch_controller.dart';
import '../features/timer/timer_repository.dart';
import '../features/world_clock/world_clock_repository.dart';

/// Hand-rolled service locator (no DI package needed for an app this size).
class AppServices {
  AppServices({
    required this.bridge,
    required this.settings,
    required this.alarms,
    required this.timers,
    required this.stopwatch,
    required this.worldClock,
    required this.bedtime,
    required this.qr,
  });

  final NativeBridge bridge;
  final SettingsRepository settings;
  final AlarmRepository alarms;
  final TimerRepository timers;
  final StopwatchController stopwatch;
  final WorldClockRepository worldClock;
  final BedtimeRepository bedtime;
  final QrCredentialRepository qr;

  static Future<AppServices> create({required NativeBridge bridge}) async {
    final prefs = await SharedPreferences.getInstance();
    final settings = SettingsRepository(prefs, bridge)..load();
    await settings.pushToNative();
    final alarms = AlarmRepository(NativeAlarmStorage(bridge));
    await alarms.load();
    final timers = TimerRepository(prefs, NativeTimerScheduler(bridge))..load();
    final stopwatch = StopwatchController(prefs)..load();
    final worldClock = WorldClockRepository(prefs)..load();
    final qr = QrCredentialRepository(FlutterSecureKeyValueStore());
    await qr.load();
    final bedtime = BedtimeRepository(prefs, alarms, bridge)..load();
    return AppServices(
      bridge: bridge,
      settings: settings,
      alarms: alarms,
      timers: timers,
      stopwatch: stopwatch,
      worldClock: worldClock,
      bedtime: bedtime,
      qr: qr,
    );
  }
}

class AppScope extends InheritedWidget {
  const AppScope({super.key, required this.services, required super.child});

  final AppServices services;

  /// Services never change during the app's lifetime, so no dependency is registered;
  /// this is safe to call from callbacks and timers.
  static AppServices of(BuildContext context) {
    final scope = context.getInheritedWidgetOfExactType<AppScope>();
    assert(scope != null, 'AppScope missing above this widget');
    return scope!.services;
  }

  @override
  bool updateShouldNotify(AppScope oldWidget) => services != oldWidget.services;
}
