import 'package:flutter/services.dart';

import '../constants/app_constants.dart';
import '../utilities/log.dart';

/// Permission state reported by the Android side.
class AppPermissions {
  const AppPermissions({
    required this.notifications,
    required this.exactAlarm,
    required this.fullScreenIntent,
    this.batteryUnrestricted = true,
  });

  final bool notifications;
  final bool exactAlarm;
  final bool fullScreenIntent;

  /// True when Clock is exempt from battery optimisation.
  final bool batteryUnrestricted;

  static const AppPermissions unknown = AppPermissions(
    notifications: true,
    exactAlarm: true,
    fullScreenIntent: true,
  );
}

/// The one and only Dart <-> Kotlin interface. Every method maps 1:1 to a case in
/// `ClockChannel.kt`. Failures are logged and turned into null/false so that a
/// missing native side (tests, desktop) never crashes the UI.
class NativeBridge {
  NativeBridge([MethodChannel? channel])
      : _channel = channel ?? const MethodChannel(AppConstants.channelName);

  final MethodChannel _channel;

  Future<T?> _invoke<T>(String method, [Map<String, Object?>? args]) async {
    try {
      return await _channel.invokeMethod<T>(method, args);
    } on MissingPluginException {
      return null;
    } on PlatformException catch (e, s) {
      logError('NativeBridge', '$method failed: ${e.message}', s);
      rethrow;
    }
  }

  // ---- permissions ----
  Future<AppPermissions> permissionStatus() async {
    final m = await _invoke<Map<dynamic, dynamic>>('permissionStatus');
    if (m == null) return AppPermissions.unknown;
    return AppPermissions(
      notifications: m['notifications'] == true,
      exactAlarm: m['exactAlarm'] == true,
      fullScreenIntent: m['fullScreenIntent'] == true,
      batteryUnrestricted: m['batteryUnrestricted'] == true,
    );
  }

  Future<void> requestPermission(String kind) =>
      _invoke<void>('requestPermission', {'kind': kind});
  Future<void> openSettings(String kind) =>
      _invoke<void>('openSettings', {'kind': kind});

  // ---- alarms / settings ----
  Future<String> loadAlarms() async => (await _invoke<String>('loadAlarms')) ?? '[]';
  Future<void> saveAlarms(String json) => _invoke<void>('saveAlarms', {'json': json});
  Future<void> saveSettings(String json) => _invoke<void>('saveSettings', {'json': json});

  // ---- timers / bedtime ----
  Future<void> scheduleTimer(int id, int endAtMs, String label) =>
      _invoke<void>('scheduleTimer', {'id': id, 'endAtMs': endAtMs, 'label': label});
  Future<void> cancelTimer(int id) => _invoke<void>('cancelTimer', {'id': id});
  Future<void> configureBedtimeReminder(String json) =>
      _invoke<void>('configureBedtimeReminder', {'json': json});

  // ---- ringing ----
  Future<String?> getRingContext() => _invoke<String>('getRingContext');
  Future<int> getLaunchTab() async => (await _invoke<int>('getLaunchTab')) ?? 0;
  Future<void> stopAlarm(int id) => _invoke<void>('stopAlarm', {'id': id});
  Future<void> snoozeAlarm(int id) => _invoke<void>('snoozeAlarm', {'id': id});

  // ---- sounds ----
  Future<String?> pickRingtone(String? current) =>
      _invoke<String>('pickRingtone', {'current': current});
  Future<String?> ringtoneTitle(String? uri) =>
      _invoke<String>('ringtoneTitle', {'uri': uri});

  // ---- QR: native scanner (CameraX + ZXing, flashlight) and image rendering ----
  /// Opens the native scanner; returns the scanned text, or null if the user closed it.
  Future<String?> scanQr() => _invoke<String>('scanQr');
  Future<Uint8List?> renderQr(String content, int size) =>
      _invoke<Uint8List>('renderQr', {'content': content, 'size': size});

  Future<bool> saveImage(Uint8List bytes, String name) async =>
      (await _invoke<bool>('saveImage', {'bytes': bytes, 'name': name})) ?? false;
  Future<void> shareImage(Uint8List bytes) => _invoke<void>('shareImage', {'bytes': bytes});
  Future<void> printImage(Uint8List bytes) => _invoke<void>('printImage', {'bytes': bytes});

  // ---- Keystore-backed secure storage (AES-GCM, key never leaves the Android Keystore) ----
  Future<String?> secureRead(String key) => _invoke<String>('secureRead', {'key': key});
  Future<void> secureWrite(String key, String value) =>
      _invoke<void>('secureWrite', {'key': key, 'value': value});
  Future<void> secureDelete(String key) => _invoke<void>('secureDelete', {'key': key});

  Future<String?> appVersion() => _invoke<String>('appVersion');

  Future<void> updateWidgets() => _invoke<void>('updateWidgets');
}
