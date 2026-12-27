import 'package:flutter/material.dart';

import '../../../core/l10n/app_strings.dart';
import '../../../core/utilities/time_format.dart';
import '../domain/alarm.dart';

class AlarmTile extends StatelessWidget {
  const AlarmTile({
    super.key,
    required this.alarm,
    required this.use24h,
    required this.onTap,
    required this.onToggle,
  });

  final Alarm alarm;
  final bool use24h;
  final VoidCallback onTap;
  final ValueChanged<bool> onToggle;

  IconData get _modeIcon => switch (alarm.mode) {
        DismissMode.normal => Icons.alarm,
        DismissMode.text => Icons.keyboard,
        DismissMode.qr => Icons.qr_code_2,
      };

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final dim = alarm.enabled ? 1.0 : 0.5;
    final subtitle = [
      if (alarm.label.isNotEmpty) alarm.label,
      daysSummary(alarm.repeatDays, tr: context.tr),
    ].join(' · ');
    return Card(
      child: InkWell(
        borderRadius: BorderRadius.circular(24),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 14, 12, 14),
          child: Row(
            children: [
              Expanded(
                child: Opacity(
                  opacity: dim,
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        formatHm(alarm.hour, alarm.minute, use24h: use24h),
                        style: theme.textTheme.displaySmall,
                      ),
                      const SizedBox(height: 2),
                      Row(children: [
                        Icon(_modeIcon, size: 16, color: theme.colorScheme.primary),
                        const SizedBox(width: 6),
                        Flexible(
                          child: Text(subtitle, overflow: TextOverflow.ellipsis,
                              style: theme.textTheme.bodyMedium),
                        ),
                      ]),
                    ],
                  ),
                ),
              ),
              Switch(
                value: alarm.enabled,
                onChanged: onToggle,
              ),
            ],
          ),
        ),
      ),
    );
  }
}
