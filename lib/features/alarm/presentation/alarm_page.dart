import 'package:flutter/material.dart';

import '../../../app/app_services.dart';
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
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () => _open(context, null),
        icon: const Icon(Icons.add),
        label: const Text('Add alarm'),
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
                      ? 'No upcoming alarms'
                      : 'Next alarm in ${describeDuration(next.at.difference(DateTime.now()))} '
                          '(${weekdayShort[next.at.weekday - 1]} '
                          '${formatClock(next.at, use24h: s.settings.use24h)})',
                  style: Theme.of(context).textTheme.titleMedium,
                ),
              ),
              if (alarms.isEmpty)
                const Padding(
                  padding: EdgeInsets.all(32),
                  child: Center(child: Text('Tap "Add alarm" to create your first alarm.')),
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
