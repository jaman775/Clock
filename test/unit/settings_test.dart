import 'package:clock_app/features/settings/settings_repository.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  test('defaults: dark theme, 12-hour, 10 minute snooze', () async {
    SharedPreferences.setMockInitialValues({});
    final s = SettingsRepository(await SharedPreferences.getInstance())..load();
    expect(s.themeMode, ThemeMode.dark);
    expect(s.use24h, false);
    expect(s.snoozeMinutes, 10);
    expect(s.weekStart, 1);
    expect(s.languageCode, 'system');
  });

  test('changes persist across instances', () async {
    SharedPreferences.setMockInitialValues({});
    final prefs = await SharedPreferences.getInstance();
    final s = SettingsRepository(prefs)..load();
    await s.setThemeMode(ThemeMode.light);
    await s.setUse24h(true);
    await s.setSnoozeMinutes(5);
    await s.setAlarmVolume(60);
    await s.setWeekStart(7);
    await s.setDefaultSound('content://sound/1');
    await s.setVibrateByDefault(false);

    final r = SettingsRepository(prefs)..load();
    expect(r.themeMode, ThemeMode.light);
    expect(r.use24h, true);
    expect(r.snoozeMinutes, 5);
    expect(r.alarmVolume, 60);
    expect(r.weekStart, 7);
    expect(r.defaultSoundUri, 'content://sound/1');
    expect(r.vibrateByDefault, false);
    await r.setDefaultSound(null);
    expect((SettingsRepository(prefs)..load()).defaultSoundUri, isNull);
  });

  test('listeners are notified', () async {
    SharedPreferences.setMockInitialValues({});
    final s = SettingsRepository(await SharedPreferences.getInstance())..load();
    var n = 0;
    s.addListener(() => n++);
    await s.setUse24h(true);
    expect(n, 1);
  });
}
