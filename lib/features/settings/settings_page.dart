import 'package:flutter/material.dart';

import '../../app/app_services.dart';
import '../../core/constants/app_constants.dart';
import '../../core/l10n/app_strings.dart';
import '../../core/utilities/time_format.dart';
import '../qr_credential/qr_credential_page.dart';
import 'permissions_page.dart';
import 'settings_repository.dart';

class SettingsPage extends StatelessWidget {
  const SettingsPage({super.key});

  @override
  Widget build(BuildContext context) {
    final s = AppScope.of(context);
    final settings = s.settings;
    return Scaffold(
      appBar: AppBar(title: Text(context.tr('Settings'))),
      body: ListenableBuilder(
        listenable: Listenable.merge([settings, s.qr]),
        builder: (context, _) => ListView(children: [
          _Header(context.tr('Appearance')),
          ListTile(
            title: Text(context.tr('Theme')),
            trailing: DropdownButton<ThemeMode>(
              value: settings.themeMode,
              items: [
                DropdownMenuItem(value: ThemeMode.dark, child: Text(context.tr('Dark'))),
                DropdownMenuItem(value: ThemeMode.light, child: Text(context.tr('Light'))),
                DropdownMenuItem(value: ThemeMode.system, child: Text(context.tr('System'))),
              ],
              onChanged: (v) => settings.setThemeMode(v ?? ThemeMode.dark),
            ),
          ),
          SwitchListTile(
            title: Text(context.tr('24-hour clock')),
            value: settings.use24h,
            onChanged: settings.setUse24h,
          ),
          ListTile(
            title: Text(context.tr('Language')),
            trailing: DropdownButton<String>(
              value: settings.languageCode,
              items: [
                for (final e in AppLanguages.supported.entries)
                  DropdownMenuItem(value: e.key, child: Text(context.tr(e.value))),
              ],
              onChanged: (v) => settings.setLanguage(v ?? 'system'),
            ),
          ),
          _Header(context.tr('Alarms')),
          ListTile(
            title: Text(context.tr('Default snooze length')),
            trailing: DropdownButton<int>(
              value: AppConstants.snoozeOptions.contains(settings.snoozeMinutes) ? settings.snoozeMinutes : 10,
              items: [
                for (final m in AppConstants.snoozeOptions) DropdownMenuItem(value: m, child: Text(context.tr('{n} min', {'n': m}))),
              ],
              onChanged: (v) => settings.setSnoozeMinutes(v ?? 10),
            ),
          ),
          ListTile(
            title: Text(context.tr('Alarm volume')),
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
            title: Text(context.tr('Gradual volume rise')),
            trailing: DropdownButton<int>(
              value: const [15, 30, 60, 120].contains(settings.gradualSeconds) ? settings.gradualSeconds : 30,
              items: [
                DropdownMenuItem(value: 15, child: Text(context.tr('{n} s', {'n': 15}))),
                DropdownMenuItem(value: 30, child: Text(context.tr('{n} s', {'n': 30}))),
                DropdownMenuItem(value: 60, child: Text(context.tr('{n} min', {'n': 1}))),
                DropdownMenuItem(value: 120, child: Text(context.tr('{n} min', {'n': 2}))),
              ],
              onChanged: (v) => settings.setGradualSeconds(v ?? 30),
            ),
          ),
          SwitchListTile(
            title: Text(context.tr('Vibrate by default')),
            value: settings.vibrateByDefault,
            onChanged: settings.setVibrateByDefault,
          ),
          ListTile(
            title: Text(context.tr('Default alarm sound')),
            subtitle: settings.defaultSoundUri == null
                ? Text(context.tr('System default alarm'))
                : FutureBuilder<String?>(
                    future: s.bridge.ringtoneTitle(settings.defaultSoundUri),
                    builder: (_, snap) => Text(snap.data ?? context.tr('Custom')),
                  ),
            trailing: settings.defaultSoundUri == null
                ? null
                : IconButton(
                    tooltip: context.tr('Use system default'),
                    icon: const Icon(Icons.restore),
                    onPressed: () => settings.setDefaultSound(null),
                  ),
            onTap: () async {
              final uri = await s.bridge.pickRingtone(settings.defaultSoundUri);
              if (uri != null) await settings.setDefaultSound(uri);
            },
          ),
          _Header(context.tr('Security')),
          ListTile(
            leading: const Icon(Icons.qr_code_2),
            title: Text(context.tr('QR code')),
            subtitle: Text(s.qr.hasCredential
                ? context.tr('Registered {date}', {'date': formatDate(s.qr.registeredAt!, tr: context.tr)})
                : context.tr('Not set up')),
            onTap: () => Navigator.of(context).push(
              MaterialPageRoute<void>(builder: (_) => const QrCredentialPage()),
            ),
          ),
          ListTile(
            leading: const Icon(Icons.admin_panel_settings_outlined),
            title: Text(context.tr('Permissions')),
            onTap: () => Navigator.of(context).push(
              MaterialPageRoute<void>(builder: (_) => const PermissionsPage()),
            ),
          ),
          _Header(context.tr('About')),
          ListTile(
            leading: const Icon(Icons.info_outline),
            title: Text(context.tr('Clock')),
            subtitle: FutureBuilder<String?>(
              future: s.bridge.appVersion(),
              builder: (context, snap) => Text(context.tr('Version {v}', {'v': snap.data ?? ''})),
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
