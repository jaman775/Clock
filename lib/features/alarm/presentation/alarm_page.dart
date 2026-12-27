import 'package:flutter/material.dart';

import '../../../app/app_services.dart';
import '../../../core/l10n/app_strings.dart';
import '../../../core/utilities/time_format.dart';
import 'alarm_edit_page.dart';
import 'alarm_tile.dart';
import '../domain/alarm.dart';

class AlarmPage extends StatelessWidget {
  const AlarmPage({super.key});

  Future<void> _open(BuildContext context, Alarm? alarm) => Navigator.of(context).push(
        MaterialPageRoute<void>(builder: (_) => AlarmEditPage(existing: alarm)),
      );

  @override
  Widget build(BuildContext context) {
    final s = AppScope.of(context);
    return Scaffold(
      backgroundColor: Colors.transparent,
      floatingActionButtonLocation: FloatingActionButtonLocation.centerFloat,
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () => _open(context, null),
        icon: const Icon(Icons.add),
        label: Text(context.tr('Add alarm')),
      ),
      body: ListenableBuilder(
        listenable: Listenable.merge([s.alarms, s.settings]),
        builder: (context, _) {
          final alarms = s.alarms.alarms;
          final next = s.alarms.nextAlarm(DateTime.now());
          return ListView(
            padding: const EdgeInsets.only(bottom: 96),
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(24, 8, 24, 12),
                child: Text(
                  next == null
                      ? context.tr('No upcoming alarms')
                      : context.tr('Next alarm in {d} ({day} {time})', {
                          'd': describeDuration(next.at.difference(DateTime.now()), tr: context.tr),
                          'day': context.tr(weekdayShort[next.at.weekday - 1]),
                          'time': formatClock(next.at, use24h: s.settings.use24h),
                        }),
                  style: Theme.of(context).textTheme.titleMedium,
                ),
              ),
              if (alarms.isEmpty)
                Padding(
                  padding: const EdgeInsets.all(32),
                  child: Center(child: Text(context.tr('Tap "Add alarm" to create your first alarm.'))),
                ),
              for (final a in alarms)
                AlarmTile(
                  alarm: a,
                  use24h: s.settings.use24h,
                  onTap: () => _open(context, a),
                  onToggle: (v) => s.alarms.setEnabled(a.id, v),
                ),
            ],
          );
        },
      ),
    );
  }
}
