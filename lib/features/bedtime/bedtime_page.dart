import 'package:flutter/material.dart';

import '../../app/app_services.dart';
import '../../core/constants/app_constants.dart';
import '../../core/l10n/app_strings.dart';
import '../../core/utilities/time_format.dart';
import 'bedtime_settings.dart';

/// Sleep schedule: bedtime, wake-up alarm and a reminder. It plans sleep; it does
/// not measure it (no sensor or health data source is used).
class BedtimePage extends StatelessWidget {
  const BedtimePage({super.key});

  Future<void> _pick(BuildContext context, {required bool bed}) async {
    final s = AppScope.of(context);
    final cur = s.bedtime.settings;
    final t = await showTimePicker(
      context: context,
      initialTime: TimeOfDay(
        hour: bed ? cur.bedHour : cur.wakeHour,
        minute: bed ? cur.bedMinute : cur.wakeMinute,
      ),
      builder: (ctx, child) => MediaQuery(
        data: MediaQuery.of(ctx).copyWith(alwaysUse24HourFormat: s.settings.use24h),
        child: child!,
      ),
    );
    if (t == null) return;
    await s.bedtime.update(bed
        ? cur.copyWith(bedHour: t.hour, bedMinute: t.minute)
        : cur.copyWith(wakeHour: t.hour, wakeMinute: t.minute));
  }

  Future<void> _ensureNotifications(BuildContext context) async {
    final bridge = AppScope.of(context).bridge;
    final p = await bridge.permissionStatus();
    if (!p.notifications) await bridge.requestPermission('notifications');
  }

  @override
  Widget build(BuildContext context) {
    final s = AppScope.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(context.tr('Bedtime'))),
      body: ListenableBuilder(
        listenable: Listenable.merge([s.bedtime, s.settings]),
        builder: (context, _) {
          final b = s.bedtime.settings;
          final use24h = s.settings.use24h;
          final theme = Theme.of(context);
          final order = [for (var i = 1; i <= 7; i++) i]; // weeks start on Monday
          final reminder = computeReminderSchedule(
            bedHour: b.bedHour,
            bedMinute: b.bedMinute,
            wakeHour: b.wakeHour,
            wakeMinute: b.wakeMinute,
            leadMinutes: b.reminderLeadMinutes,
            wakeDays: b.wakeDays,
          );
          return ListView(
            padding: const EdgeInsets.symmetric(vertical: 8),
            children: [
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(20),
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(context.tr('Sleep schedule'), style: theme.textTheme.titleMedium),
                    const SizedBox(height: 12),
                    Row(children: [
                      Expanded(
                        child: _TimeBox(
                          icon: Icons.bedtime_outlined,
                          label: context.tr('Bedtime'),
                          value: formatHm(b.bedHour, b.bedMinute, use24h: use24h),
                          onTap: () => _pick(context, bed: true),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: _TimeBox(
                          icon: Icons.wb_sunny_outlined,
                          label: context.tr('Wake up'),
                          value: formatHm(b.wakeHour, b.wakeMinute, use24h: use24h),
                          onTap: () => _pick(context, bed: false),
                        ),
                      ),
                    ]),
                    const SizedBox(height: 12),
                    Text(context.tr('Planned sleep: {d}', {'d': describeDuration(b.sleepDuration, tr: context.tr)}),
                        style: theme.textTheme.bodyLarge),
                    const SizedBox(height: 4),
                    Text(context.tr('This is your planned schedule. Clock does not measure your sleep.'),
                        style: theme.textTheme.bodySmall),
                  ]),
                ),
              ),
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(20),
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(context.tr('Days you wake up on schedule'), style: theme.textTheme.titleMedium),
                    const SizedBox(height: 8),
                    Wrap(spacing: 6, children: [
                      for (final d in order)
                        FilterChip(
                          label: Text(context.tr(weekdayShort[d - 1])),
                          selected: b.wakeDays.contains(d),
                          onSelected: (v) => s.bedtime.update(b.copyWith(
                            wakeDays: v ? {...b.wakeDays, d} : ({...b.wakeDays}..remove(d)),
                          )),
                        ),
                    ]),
                    const SizedBox(height: 12),
                    // Weekly overview
                    for (final d in order)
                      if (b.wakeDays.contains(d))
                        Padding(
                          padding: const EdgeInsets.symmetric(vertical: 2),
                          child: Text(
                            '${context.tr(weekdayLong[d - 1])}: '
                            '${formatHm(b.bedHour, b.bedMinute, use24h: use24h)} → '
                            '${formatHm(b.wakeHour, b.wakeMinute, use24h: use24h)}',
                          ),
                        ),
                    if (b.wakeDays.isEmpty) Text(context.tr('No days selected.')),
                  ]),
                ),
              ),
              Card(
                child: Column(children: [
                  SwitchListTile(
                    title: Text(context.tr('Wake-up alarm')),
                    subtitle: Text(context.tr('Creates an alarm at your wake-up time')),
                    value: b.wakeAlarmEnabled,
                    onChanged: (v) async {
                      await _ensureNotifications(context);
                      await s.bedtime.update(b.copyWith(wakeAlarmEnabled: v));
                    },
                  ),
                  SwitchListTile(
                    title: Text(context.tr('Gentle wake-up sound')),
                    subtitle: Text(context.tr('Volume rises slowly')),
                    value: b.gentleWake,
                    onChanged: b.wakeAlarmEnabled
                        ? (v) => s.bedtime.update(b.copyWith(gentleWake: v))
                        : null,
                  ),
                  SwitchListTile(
                    title: Text(context.tr('Bedtime reminder')),
                    subtitle: Text(b.reminderEnabled
                        ? context.tr('At {time} ({n} min before bedtime)', {
                            'time': formatHm(reminder.hour, reminder.minute, use24h: use24h),
                            'n': b.reminderLeadMinutes,
                          })
                        : context.tr('A notification before bedtime')),
                    value: b.reminderEnabled,
                    onChanged: (v) async {
                      await _ensureNotifications(context);
                      await s.bedtime.update(b.copyWith(reminderEnabled: v));
                    },
                  ),
                  ListTile(
                    title: Text(context.tr('Remind me')),
                    trailing: DropdownButton<int>(
                      value: AppConstants.reminderLeadOptions.contains(b.reminderLeadMinutes)
                          ? b.reminderLeadMinutes
                          : 30,
                      items: [
                        for (final m in AppConstants.reminderLeadOptions)
                          DropdownMenuItem(value: m, child: Text(context.tr('{n} min before', {'n': m}))),
                      ],
                      onChanged: b.reminderEnabled
                          ? (v) => s.bedtime.update(b.copyWith(reminderLeadMinutes: v))
                          : null,
                    ),
                  ),
                ]),
              ),
            ],
          );
        },
      ),
    );
  }
}

class _TimeBox extends StatelessWidget {
  const _TimeBox({required this.icon, required this.label, required this.value, required this.onTap});
  final IconData icon;
  final String label;
  final String value;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return InkWell(
      borderRadius: BorderRadius.circular(16),
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.all(16),
        decoration: BoxDecoration(
          color: theme.colorScheme.surfaceContainerHigh,
          borderRadius: BorderRadius.circular(16),
        ),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [Icon(icon, size: 18), const SizedBox(width: 6), Text(label)]),
          const SizedBox(height: 6),
          Text(value, style: theme.textTheme.headlineSmall),
        ]),
      ),
    );
  }
}
