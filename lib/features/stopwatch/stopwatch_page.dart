import 'dart:async';

import 'package:flutter/material.dart';

import '../../app/app_services.dart';
import '../../core/l10n/app_strings.dart';
import '../../core/utilities/time_format.dart';
import 'lap_math.dart';

class StopwatchPage extends StatefulWidget {
  const StopwatchPage({super.key});

  @override
  State<StopwatchPage> createState() => _StopwatchPageState();
}

class _StopwatchPageState extends State<StopwatchPage> {
  Timer? _ticker;

  @override
  void initState() {
    super.initState();
    _ticker = Timer.periodic(const Duration(milliseconds: 33), (_) {
      if (AppScope.of(context).stopwatch.running && mounted) setState(() {});
    });
  }

  @override
  void dispose() {
    _ticker?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final sw = AppScope.of(context).stopwatch;
    final theme = Theme.of(context);
    return ListenableBuilder(
      listenable: sw,
      builder: (context, _) {
        final laps = sw.laps;
        final extremes = lapExtremes(laps);
        return Column(children: [
          const SizedBox(height: 32),
          Semantics(
            label: context.tr('Elapsed time'),
            child: Text(formatStopwatch(sw.elapsedMs()), style: theme.textTheme.displayLarge),
          ),
          const SizedBox(height: 24),
          Row(mainAxisAlignment: MainAxisAlignment.center, children: [
            OutlinedButton.icon(
              onPressed: sw.running ? sw.lap : (sw.hasStarted ? sw.reset : null),
              icon: Icon(sw.running ? Icons.flag_outlined : Icons.replay),
              label: Text(context.tr(sw.running ? 'Lap' : 'Reset')),
            ),
            const SizedBox(width: 16),
            FilledButton.icon(
              onPressed: sw.running ? sw.pause : sw.start,
              icon: Icon(sw.running ? Icons.pause : Icons.play_arrow),
              label: Text(context.tr(sw.running ? 'Pause' : (sw.hasStarted ? 'Resume' : 'Start'))),
            ),
          ]),
          const SizedBox(height: 16),
          if (laps.isNotEmpty)
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 24),
              child: Row(children: [
                Text(context.tr('Laps'), style: theme.textTheme.titleMedium),
                const Spacer(),
                TextButton(onPressed: sw.clearLaps, child: Text(context.tr('Clear laps'))),
              ]),
            ),
          Expanded(
            child: ListView(children: [
              for (final lap in laps.reversed)
                ListTile(
                  leading: Text('#${lap.number}', style: theme.textTheme.titleMedium),
                  title: Text(
                    formatStopwatch(lap.splitMs),
                    style: TextStyle(
                      color: lap.number == extremes.fastest
                          ? Colors.greenAccent
                          : lap.number == extremes.slowest
                              ? theme.colorScheme.error
                              : null,
                    ),
                  ),
                  subtitle: lap.number == extremes.fastest
                      ? Text(context.tr('Fastest'))
                      : lap.number == extremes.slowest
                          ? Text(context.tr('Slowest'))
                          : null,
                  trailing: Text(formatStopwatch(lap.totalMs)),
                ),
            ]),
          ),
        ]);
      },
    );
  }
}
