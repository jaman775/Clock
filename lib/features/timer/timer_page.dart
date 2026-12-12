import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../app/app_services.dart';
import '../../core/constants/app_constants.dart';
import '../../core/utilities/time_format.dart';
import 'timer_model.dart';
import 'timer_repository.dart';

class TimerPage extends StatefulWidget {
  const TimerPage({super.key});

  @override
  State<TimerPage> createState() => _TimerPageState();
}

class _TimerPageState extends State<TimerPage> {
  Timer? _ticker;

  @override
  void initState() {
    super.initState();
    _ticker = Timer.periodic(const Duration(milliseconds: 250), (_) {
      final repo = AppScope.of(context).timers;
      repo.tick();
      if (repo.hasRunning && mounted) setState(() {});
    });
  }

  @override
  void dispose() {
    _ticker?.cancel();
    super.dispose();
  }

  Future<void> _warnIfNoExact() async {
    final bridge = AppScope.of(context).bridge;
    final p = await bridge.permissionStatus();
    if (!p.notifications) await bridge.requestPermission('notifications');
    if (!p.exactAlarm && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: const Text('Exact alarms are off, so timers may finish a little late.'),
        action: SnackBarAction(label: 'Fix', onPressed: () => bridge.openSettings('exactAlarm')),
      ));
    }
  }

  Future<void> _start(Duration d) async {
    await _warnIfNoExact();
    if (!mounted) return;
    await AppScope.of(context).timers.add(d);
  }

  Future<void> _custom() async {
    final h = TextEditingController(text: '0');
    final m = TextEditingController(text: '5');
    final s = TextEditingController(text: '0');
    final d = await showDialog<Duration>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Custom timer'),
        content: Row(children: [
          for (final e in [('h', h), ('min', m), ('sec', s)])
            Expanded(
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 4),
                child: TextField(
                  controller: e.$2,
                  keyboardType: TextInputType.number,
                  inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(2)],
                  decoration: InputDecoration(labelText: e.$1, border: const OutlineInputBorder()),
                ),
              ),
            ),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('Cancel')),
          FilledButton(
            onPressed: () {
              final dur = Duration(
                hours: int.tryParse(h.text) ?? 0,
                minutes: int.tryParse(m.text) ?? 0,
                seconds: int.tryParse(s.text) ?? 0,
              );
              if (dur > Duration.zero) Navigator.pop(ctx, dur);
            },
            child: const Text('Start'),
          ),
        ],
      ),
    );
    h.dispose();
    m.dispose();
    s.dispose();
    if (d != null) await _start(d);
  }

  String _presetLabel(Duration d) => d.inHours >= 1 ? '${d.inHours} h' : '${d.inMinutes} min';

  @override
  Widget build(BuildContext context) {
    final repo = AppScope.of(context).timers;
    return Scaffold(
      backgroundColor: Colors.transparent,
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _custom,
        icon: const Icon(Icons.add),
        label: const Text('Custom'),
      ),
      body: ListenableBuilder(
        listenable: repo,
        builder: (context, _) {
          final now = repo.now;
          return ListView(
            padding: const EdgeInsets.only(bottom: 96),
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
                child: Wrap(spacing: 8, runSpacing: 8, children: [
                  for (final p in AppConstants.timerPresets)
                    ActionChip(label: Text(_presetLabel(p)), onPressed: () => _start(p)),
                ]),
              ),
              if (repo.timers.isEmpty)
                const Padding(
                  padding: EdgeInsets.all(32),
                  child: Center(child: Text('Pick a preset or tap "Custom" to start a timer.')),
                ),
              for (final t in repo.timers) _TimerCard(item: t, now: now, repo: repo),
            ],
          );
        },
      ),
    );
  }
}

class _TimerCard extends StatelessWidget {
  const _TimerCard({required this.item, required this.now, required this.repo});
  final TimerItem item;
  final DateTime now;
  final TimerRepository repo;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final remaining = item.remaining(now);
    final finished = item.status == TimerStatus.finished;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            Expanded(
              child: Text(
                finished ? 'Time is up' : formatTimerDuration(remaining),
                style: theme.textTheme.displaySmall?.copyWith(
                  color: finished ? theme.colorScheme.error : null,
                ),
              ),
            ),
            Text('of ${formatTimerDuration(item.duration)}', style: theme.textTheme.bodySmall),
            IconButton(
              tooltip: 'Delete timer',
              icon: const Icon(Icons.close),
              onPressed: () => repo.remove(item.id),
            ),
          ]),
          const SizedBox(height: 8),
          LinearProgressIndicator(
            value: finished ? 1 : item.progress(now).clamp(0.0, 1.0),
            borderRadius: BorderRadius.circular(8),
          ),
          const SizedBox(height: 12),
          Row(mainAxisAlignment: MainAxisAlignment.end, children: [
            TextButton.icon(
              onPressed: item.status == TimerStatus.idle ? null : () => repo.reset(item.id),
              icon: const Icon(Icons.replay),
              label: const Text('Reset'),
            ),
            const SizedBox(width: 8),
            if (item.status == TimerStatus.running)
              FilledButton.tonalIcon(
                onPressed: () => repo.pause(item.id),
                icon: const Icon(Icons.pause),
                label: const Text('Pause'),
              )
            else
              FilledButton.icon(
                onPressed: () => repo.start(item.id),
                icon: const Icon(Icons.play_arrow),
                label: Text(item.status == TimerStatus.paused
                    ? 'Resume'
                    : finished
                        ? 'Restart'
                        : 'Start'),
              ),
          ]),
        ]),
      ),
    );
  }
}
