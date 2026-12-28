import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../core/platform/native_bridge.dart';
import '../../core/utilities/log.dart';

/// Supported UI languages. To add one: add its code here and a strings map in
/// `core/l10n` (see app_strings.dart). Names are shown in their own language.
class AppLanguages {
  static const Map<String, String> supported = {
    'system': 'System default',
    'en': 'English',
    'bn': 'বাংলা',
  };
}

class SettingsRepository extends ChangeNotifier {
  SettingsRepository(this._prefs, [this._bridge]);

  final SharedPreferences _prefs;
  final NativeBridge? _bridge;

  ThemeMode themeMode = ThemeMode.dark; // dark is the default
  bool use24h = false;
  int snoozeMinutes = 10;
  int alarmVolume = 100; // percent
  int gradualSeconds = 30;
  bool vibrateByDefault = true;
  String? defaultSoundUri;
  String languageCode = 'system';

  void load() {
    themeMode = ThemeMode.values.firstWhere(
      (m) => m.name == _prefs.getString('theme'),
      orElse: () => ThemeMode.dark,
    );
    use24h = _prefs.getBool('use24h') ?? false;
    snoozeMinutes = _prefs.getInt('snooze') ?? 10;
    alarmVolume = _prefs.getInt('volume') ?? 100;
    gradualSeconds = _prefs.getInt('gradualSeconds') ?? 30;
    vibrateByDefault = _prefs.getBool('vibrate') ?? true;
    defaultSoundUri = _prefs.getString('defaultSound');
    languageCode = _prefs.getString('language') ?? 'system';
  }

  Locale? get locale => languageCode == 'system' ? null : Locale(languageCode);

  Future<void> pushToNative() async {
    try {
      await _bridge?.saveSettings(jsonEncode({
        'alarmVolume': alarmVolume,
        'gradualSeconds': gradualSeconds,
        'defaultSound': defaultSoundUri ?? '',
        // Lets native notifications (timer, bedtime, alarm) use the same language.
        'language': languageCode,
      }));
    } catch (e, s) {
      logError('Settings', e, s);
    }
  }

  Future<void> _commit(Future<void> Function() write, {bool native = false}) async {
    await write();
    notifyListeners();
    if (native) await pushToNative();
  }

  Future<void> setThemeMode(ThemeMode v) => _commit(() async {
        themeMode = v;
        await _prefs.setString('theme', v.name);
      });
  Future<void> setUse24h(bool v) => _commit(() async {
        use24h = v;
        await _prefs.setBool('use24h', v);
      });
  Future<void> setSnoozeMinutes(int v) => _commit(() async {
        snoozeMinutes = v;
        await _prefs.setInt('snooze', v);
      });
  Future<void> setAlarmVolume(int v) => _commit(() async {
        alarmVolume = v.clamp(0, 100);
        await _prefs.setInt('volume', alarmVolume);
      }, native: true);
  Future<void> setGradualSeconds(int v) => _commit(() async {
        gradualSeconds = v;
        await _prefs.setInt('gradualSeconds', v);
      }, native: true);
  Future<void> setVibrateByDefault(bool v) => _commit(() async {
        vibrateByDefault = v;
        await _prefs.setBool('vibrate', v);
      });
  Future<void> setDefaultSound(String? uri) => _commit(() async {
        defaultSoundUri = uri;
        if (uri == null) {
          await _prefs.remove('defaultSound');
        } else {
          await _prefs.setString('defaultSound', uri);
        }
      }, native: true);
  Future<void> setLanguage(String code) => _commit(() async {
        languageCode = code;
        await _prefs.setString('language', code);
      }, native: true);
}
