import 'package:flutter/material.dart';

import '../../app/app_services.dart';
import '../../core/constants/app_constants.dart';
import '../../core/utilities/time_format.dart';
import '../qr_credential/qr_credential_page.dart';
import 'permissions_page.dart';
import 'settings_repository.dart';

class SettingsPage extends StatelessWidget {
  const SettingsPage({super.key});

  static const _weekStarts = {1: 'Monday', 6: 'Saturday', 7: 'Sunday'};

  @override
  Widget build(BuildContext context) {
    final s = AppScope.of(context);
    final settings = s.settings;
    return Scaffold(
      appBar: AppBar(title: const Text('Settings')),
      body: ListenableBuilder(
        listenable: Listenable.merge([settings, s.qr]),
        builder: (context, _) => ListView(children: [
          const _Header('Appearance'),
          ListTile(
            title: const Text('Theme'),
            trailing: DropdownButton<ThemeMode>(
              value: settings.themeMode,
              items: const [
                DropdownMenuItem(value: ThemeMode.dark, child: Text('Dark')),
                DropdownMenuItem(value: ThemeMode.light, child: Text('Light')),
                DropdownMenuItem(value: ThemeMode.system, child: Text('System')),
              ],
              onChanged: (v) => settings.setThemeMode(v ?? ThemeMode.dark),
            ),
          ),
          SwitchListTile(
            title: const Text('24-hour clock'),
            value: settings.use24h,
            onChanged: settings.setUse24h,
          ),
          ListTile(
            title: const Text('Week starts on'),
            trailing: DropdownButton<int>(
              value: settings.weekStart,
              items: [
                for (final e in _weekStarts.entries) DropdownMenuItem(value: e.key, child: Text(e.value)),
              ],
              onChanged: (v) => settings.setWeekStart(v ?? 1),
            ),
          ),
          ListTile(
            title: const Text('Language'),
            trailing: DropdownButton<String>(
              value: settings.languageCode,
              items: [
                for (final e in AppLanguages.supported.entries)
                  DropdownMenuItem(value: e.key, child: Text(e.value)),
              ],
              onChanged: (v) => settings.setLanguage(v ?? 'system'),
            ),
          ),
          const _Header('Alarms'),
          ListTile(
            title: const Text('Default snooze length'),
            trailing: DropdownButton<int>(
              value: AppConstants.snoozeOptions.contains(settings.snoozeMinutes) ? settings.snoozeMinutes : 10,
              items: [
                for (final m in AppConstants.snoozeOptions) DropdownMenuItem(value: m, child: Text('$m min')),
              ],
              onChanged: (v) => settings.setSnoozeMinutes(v ?? 10),
            ),
          ),
          ListTile(
            title: const Text('Alarm volume'),
            subtitle: Slider(
              value: settings.alarmVolume.toDouble(),
              min: 10,
              max: 100,
              divisions: 9,
              label: '${settings.alarmVolume}%',
              onChanged: (v) => settings.setAlarmVolume(v.round()),
            ),
          ),
          ListTile(
            title: const Text('Gradual volume rise'),
            trailing: DropdownButton<int>(
              value: const [15, 30, 60, 120].contains(settings.gradualSeconds) ? settings.gradualSeconds : 30,
              items: const [
                DropdownMenuItem(value: 15, child: Text('15 s')),
                DropdownMenuItem(value: 30, child: Text('30 s')),
                DropdownMenuItem(value: 60, child: Text('1 min')),
                DropdownMenuItem(value: 120, child: Text('2 min')),
              ],
              onChanged: (v) => settings.setGradualSeconds(v ?? 30),
            ),
          ),
          SwitchListTile(
            title: const Text('Vibrate by default'),
            value: settings.vibrateByDefault,
            onChanged: settings.setVibrateByDefault,
          ),
          ListTile(
            title: const Text('Default alarm sound'),
            subtitle: settings.defaultSoundUri == null
                ? const Text('System default alarm')
                : FutureBuilder<String?>(
                    future: s.bridge.ringtoneTitle(settings.defaultSoundUri),
                    builder: (_, snap) => Text(snap.data ?? 'Custom'),
                  ),
            trailing: settings.defaultSoundUri == null
                ? null
                : IconButton(
                    tooltip: 'Use system default',
                    icon: const Icon(Icons.restore),
                    onPressed: () => settings.setDefaultSound(null),
                  ),
            onTap: () async {
              final uri = await s.bridge.pickRingtone(settings.defaultSoundUri);
              if (uri != null) await settings.setDefaultSound(uri);
            },
          ),
          const _Header('Security'),
          ListTile(
            leading: const Icon(Icons.qr_code_2),
            title: const Text('QR code'),
            subtitle: Text(s.qr.hasCredential
                ? 'Registered ${formatDate(s.qr.registeredAt!)}'
                : 'Not set up'),
            onTap: () => Navigator.of(context).push(
              MaterialPageRoute<void>(builder: (_) => const QrCredentialPage()),
            ),
          ),
          ListTile(
            leading: const Icon(Icons.admin_panel_settings_outlined),
            title: const Text('Permissions'),
            onTap: () => Navigator.of(context).push(
              MaterialPageRoute<void>(builder: (_) => const PermissionsPage()),
            ),
          ),
          const _Header('About'),
          ListTile(
            leading: const Icon(Icons.info_outline),
            title: const Text('Clock'),
            subtitle: const Text('Version ${AppConstants.version}'),
          ),
          ListTile(
            leading: const Icon(Icons.description_outlined),
            title: const Text('Open-source licenses'),
            subtitle: const Text('Clock is free software under the GNU GPL v3.0'),
            onTap: () => showLicensePage(
              context: context,
              applicationName: AppConstants.appName,
              applicationVersion: AppConstants.version,
              applicationLegalese:
                  'Copyright (C) Clock contributors.\nLicensed under the GNU General Public '
                  'License v3.0 or later. This program comes with ABSOLUTELY NO WARRANTY.',
            ),
          ),
        ]),
      ),
    );
  }
}

class _Header extends StatelessWidget {
  const _Header(this.text);
  final String text;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.fromLTRB(16, 20, 16, 4),
        child: Text(text,
            style: Theme.of(context)
                .textTheme
                .titleSmall
                ?.copyWith(color: Theme.of(context).colorScheme.primary)),
      );
}
