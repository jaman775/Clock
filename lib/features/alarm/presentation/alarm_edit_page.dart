import 'package:flutter/material.dart';

import '../../../app/app_services.dart';
import '../../../core/constants/app_constants.dart';
import '../../../core/l10n/app_strings.dart';
import '../../../core/utilities/time_format.dart';
import '../../qr_credential/qr_credential_page.dart';
import '../domain/alarm.dart';

class AlarmEditPage extends StatefulWidget {
  const AlarmEditPage({super.key, this.existing});
  final Alarm? existing;

  @override
  State<AlarmEditPage> createState() => _AlarmEditPageState();
}

class _AlarmEditPageState extends State<AlarmEditPage> {
  late int _hour;
  late int _minute;
  late TextEditingController _label;
  late Set<int> _days;
  late DismissMode _mode;
  String? _sound;
  late bool _vibrate;
  late bool _gradual;
  late int _snooze;
  bool _initialised = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (_initialised) return;
    _initialised = true;
    final s = AppScope.of(context).settings;
    final a = widget.existing;
    final now = DateTime.now();
    _hour = a?.hour ?? now.hour;
    _minute = a?.minute ?? now.minute;
    _label = TextEditingController(text: a?.label ?? '');
    _days = {...?a?.repeatDays};
    _mode = a?.mode ?? DismissMode.normal;
    _sound = a?.soundUri;
    _vibrate = a?.vibrate ?? s.vibrateByDefault;
    _gradual = a?.gradualVolume ?? true;
    _snooze = a?.snoozeMinutes ?? s.snoozeMinutes;
  }

  @override
  void dispose() {
    _label.dispose();
    super.dispose();
  }

  Future<void> _pickTime() async {
    final use24h = AppScope.of(context).settings.use24h;
    final t = await showTimePicker(
      context: context,
      initialTime: TimeOfDay(hour: _hour, minute: _minute),
      builder: (ctx, child) => MediaQuery(
        data: MediaQuery.of(ctx).copyWith(alwaysUse24HourFormat: use24h),
        child: child!,
      ),
    );
    if (t != null) {
      setState(() {
        _hour = t.hour;
        _minute = t.minute;
      });
    }
  }

  Future<void> _setMode(DismissMode mode) async {
    if (mode == DismissMode.qr) {
      final qr = AppScope.of(context).qr;
      if (!qr.hasCredential) {
        final go = await showDialog<bool>(
          context: context,
          builder: (ctx) => AlertDialog(
            title: Text(context.tr('Set up your QR code first')),
            content: Text(context.tr(
                'QR dismissal needs one QR code that works for every alarm. '
                'Create or scan it now.')),
            actions: [
              TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(context.tr('Cancel'))),
              FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(context.tr('Set up'))),
            ],
          ),
        );
        if (go != true || !mounted) return;
        await Navigator.of(context).push(
          MaterialPageRoute<void>(builder: (_) => const QrCredentialPage()),
        );
        if (!mounted || !qr.hasCredential) return;
      }
    }
    setState(() => _mode = mode);
  }

  Future<void> _pickSound() async {
    final bridge = AppScope.of(context).bridge;
    final uri = await bridge.pickRingtone(_sound);
    if (uri != null && mounted) setState(() => _sound = uri);
  }

  /// Asks for the notification permission and points the user to the
  /// full-screen-intent setting if it has been revoked (Android 14+).
  Future<void> _ensurePermissions() async {
    final bridge = AppScope.of(context).bridge;
    final p = await bridge.permissionStatus();
    if (!p.notifications) await bridge.requestPermission('notifications');
    if (!p.fullScreenIntent && mounted) {
      final open = await showDialog<bool>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text(context.tr('Show alarms over the lock screen')),
          content: Text(context.tr(
              'Full-screen alarm display is turned off for Clock. Without it the alarm '
              'still rings, but you have to open the notification to see the screen.')),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(context.tr('Not now'))),
            FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(context.tr('Open settings'))),
          ],
        ),
      );
      if (open == true) await bridge.openSettings('fullScreenIntent');
    }
  }

  Future<void> _save() async {
    final s = AppScope.of(context);
    final repo = s.alarms;
    final existing = widget.existing;
    final alarm = Alarm(
      id: existing?.id ?? repo.nextId(),
      hour: _hour,
      minute: _minute,
      label: _label.text.trim(),
      repeatDays: _days,
      enabled: true,
      mode: _mode,
      soundUri: _sound,
      vibrate: _vibrate,
      gradualVolume: _gradual,
      snoozeMinutes: _snooze,
    );
    await _ensurePermissions();
    await repo.upsert(alarm);
    if (mounted) Navigator.of(context).pop();
  }

  Future<void> _delete() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(context.tr('Delete alarm?')),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(context.tr('Cancel'))),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(context.tr('Delete'))),
        ],
      ),
    );
    if (ok != true || !mounted) return;
    await AppScope.of(context).alarms.remove(widget.existing!.id);
    if (mounted) Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppScope.of(context);
    final settings = s.settings;
    final order = [for (var i = 1; i <= 7; i++) i]; // weeks start on Monday
    return Scaffold(
      appBar: AppBar(
        title: Text(context.tr(widget.existing == null ? 'New alarm' : 'Edit alarm')),
        actions: [
          if (widget.existing != null)
            IconButton(tooltip: context.tr('Delete alarm'), icon: const Icon(Icons.delete_outline), onPressed: _delete),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Center(
            child: TextButton(
              onPressed: _pickTime,
              child: Text(
                formatHm(_hour, _minute, use24h: settings.use24h),
                style: Theme.of(context).textTheme.displayLarge,
              ),
            ),
          ),
          const SizedBox(height: 8),
          Wrap(
            alignment: WrapAlignment.center,
            spacing: 6,
            children: [
              for (final d in order)
                FilterChip(
                  label: Text(context.tr(weekdayShort[d - 1])),
                  selected: _days.contains(d),
                  onSelected: (v) => setState(() => v ? _days.add(d) : _days.remove(d)),
                ),
            ],
          ),
          Padding(
            padding: const EdgeInsets.only(top: 6),
            child: Center(child: Text(daysSummary(_days, tr: context.tr))),
          ),
          const SizedBox(height: 16),
          TextField(
            controller: _label,
            decoration: InputDecoration(labelText: context.tr('Label'), border: const OutlineInputBorder()),
          ),
          const SizedBox(height: 20),
          Text(context.tr('Dismiss with'), style: Theme.of(context).textTheme.titleSmall),
          const SizedBox(height: 8),
          SegmentedButton<DismissMode>(
            segments: [
              ButtonSegment(value: DismissMode.normal, icon: const Icon(Icons.alarm), label: Text(context.tr('Normal'))),
              ButtonSegment(value: DismissMode.text, icon: const Icon(Icons.keyboard), label: Text(context.tr('Typing'))),
              ButtonSegment(value: DismissMode.qr, icon: const Icon(Icons.qr_code_2), label: Text(context.tr('QR'))),
            ],
            selected: {_mode},
            onSelectionChanged: (v) => _setMode(v.first),
          ),
          if (_mode != DismissMode.normal)
            Padding(
              padding: const EdgeInsets.only(top: 8),
              child: Text(
                context.tr(_mode == DismissMode.text
                    ? 'You must type a random sentence (capitals and punctuation do not matter). There is no Stop or Snooze button.'
                    : 'You must scan your registered QR code. There is no Stop or Snooze button.'),
                style: Theme.of(context).textTheme.bodySmall,
              ),
            ),
          const Divider(height: 32),
          ListTile(
            leading: const Icon(Icons.music_note),
            title: Text(context.tr('Sound')),
            subtitle: _sound == null
                ? Text(context.tr('Default'))
                : FutureBuilder<String?>(
                    future: s.bridge.ringtoneTitle(_sound),
                    builder: (_, snap) => Text(snap.data ?? context.tr('Custom')),
                  ),
            onTap: _pickSound,
          ),
          SwitchListTile(
            secondary: const Icon(Icons.vibration),
            title: Text(context.tr('Vibrate')),
            value: _vibrate,
            onChanged: (v) => setState(() => _vibrate = v),
          ),
          SwitchListTile(
            secondary: const Icon(Icons.volume_up),
            title: Text(context.tr('Gradually increase volume')),
            value: _gradual,
            onChanged: (v) => setState(() => _gradual = v),
          ),
          if (_mode == DismissMode.normal)
            ListTile(
              leading: const Icon(Icons.snooze),
              title: Text(context.tr('Snooze length')),
              trailing: DropdownButton<int>(
                value: AppConstants.snoozeOptions.contains(_snooze) ? _snooze : 10,
                items: [
                  for (final m in AppConstants.snoozeOptions)
                    DropdownMenuItem(value: m, child: Text(context.tr('{n} min', {'n': m}))),
                ],
                onChanged: (v) => setState(() => _snooze = v ?? _snooze),
              ),
            ),
          const SizedBox(height: 16),
          FilledButton.icon(onPressed: _save, icon: const Icon(Icons.check), label: Text(context.tr('Save'))),
        ],
      ),
    );
  }
}
