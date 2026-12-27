import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../app/app_services.dart';
import '../../core/constants/app_constants.dart';
import '../../core/l10n/app_strings.dart';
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
        content: Text(context.tr('Exact alarms are off, so timers may finish a little late.')),
        action: SnackBarAction(label: context.tr('Fix'), onPressed: () => bridge.openSettings('exactAlarm')),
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
        title: Text(context.tr('Custom timer')),
        content: Row(children: [
          for (final e in [('h', h), ('min', m), ('sec', s)])
            Expanded(
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 4),
                child: TextField(
                  controller: e.$2,
                  keyboardType: TextInputType.number,
                  inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(2)],
                  decoration: InputDecoration(labelText: context.tr(e.$1), border: const OutlineInputBorder()),
                ),
              ),
            ),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: Text(context.tr('Cancel'))),
          FilledButton(
            onPressed: () {
              final dur = Duration(
                hours: int.tryParse(h.text) ?? 0,
                minutes: int.tryParse(m.text) ?? 0,
                seconds: int.tryParse(s.text) ?? 0,
              );
              if (dur > Duration.zero) Navigator.pop(ctx, dur);
            },
            child: Text(context.tr('Start')),
          ),
        ],
      ),
    );
    h.dispose();
    m.dispose();
    s.dispose();
    if (d != null) await _start(d);
  }

  String _presetLabel(Duration d) => d.inHours >= 1
      ? context.tr('{n} h', {'n': d.inHours})
      : context.tr('{n} min', {'n': d.inMinutes});

  @override
  Widget build(BuildContext context) {
    final repo = AppScope.of(context).timers;
    return Scaffold(
      backgroundColor: Colors.transparent,
      floatingActionButtonLocation: FloatingActionButtonLocation.centerFloat,
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _custom,
        icon: const Icon(Icons.add),
        label: Text(context.tr('Custom')),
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
                Padding(
                  padding: const EdgeInsets.all(32),
                  child: Center(
                    child: Text(
                      context.tr('Pick a preset or tap "Custom" to start a timer.'),
                      textAlign: TextAlign.center,
                    ),
                  ),
                ),
              for (final t in repo.timers) TimerCard(item: t, now: now, repo: repo),
            ],
          );
        },
      ),
    );
  }
}

/// One timer: a large ring that empties as time runs out, the remaining time in the
/// middle and the controls underneath. The ring is drawn in code (no image assets).
class TimerCard extends StatelessWidget {
  const TimerCard({super.key, required this.item, required this.now, required this.repo});
  final TimerItem item;
  final DateTime now;
  final TimerRepository repo;

  static const double ringSize = 224;
  static const double ringStroke = 14;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final remaining = item.remaining(now);
    final finished = item.status == TimerStatus.finished;
    final running = item.status == TimerStatus.running;
    // The ring shows what is LEFT: full when idle, shrinking while it runs.
    final double fraction = finished ? 1.0 : (1 - item.progress(now)).clamp(0.0, 1.0).toDouble();
    final ringColor = finished ? scheme.error : (running ? scheme.primary : scheme.outline);
    final timeText = formatTimerDuration(remaining);
    return Card(
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 16),
        child: Column(children: [
          Align(
            alignment: Alignment.centerRight,
            child: IconButton(
              tooltip: context.tr('Delete timer'),
              icon: const Icon(Icons.close),
              onPressed: () => repo.remove(item.id),
            ),
          ),
          Semantics(
            label: finished ? context.tr('Time is up') : context.tr('Timer {t} remaining', {'t': timeText}),
            child: ExcludeSemantics(
              child: SizedBox.square(
                dimension: ringSize,
                child: CustomPaint(
                  painter: RingPainter(
                    fraction: fraction,
                    color: ringColor,
                    track: scheme.surfaceContainerHighest,
                    stroke: ringStroke,
                  ),
                  child: Padding(
                    padding: const EdgeInsets.all(ringStroke + 18),
                    child: Column(mainAxisAlignment: MainAxisAlignment.center, children: [
                      FittedBox(
                        fit: BoxFit.scaleDown,
                        child: Text(
                          finished ? context.tr('Time is up') : timeText,
                          style: (finished ? theme.textTheme.headlineMedium : theme.textTheme.displayMedium)
                              ?.copyWith(
                            fontWeight: FontWeight.w300,
                            color: finished ? scheme.error : null,
                          ),
                        ),
                      ),
                      const SizedBox(height: 4),
                      Text(
                        context.tr('of {t}', {'t': formatTimerDuration(item.duration)}),
                        style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onSurfaceVariant),
                      ),
                    ]),
                  ),
                ),
              ),
            ),
          ),
          const SizedBox(height: 16),
          Row(mainAxisAlignment: MainAxisAlignment.center, children: [
            OutlinedButton.icon(
              onPressed: item.status == TimerStatus.idle ? null : () => repo.reset(item.id),
              icon: const Icon(Icons.replay),
              label: Text(context.tr('Reset')),
            ),
            const SizedBox(width: 12),
            if (running)
              FilledButton.tonalIcon(
                onPressed: () => repo.pause(item.id),
                icon: const Icon(Icons.pause),
                label: Text(context.tr('Pause')),
              )
            else
              FilledButton.icon(
                onPressed: () => repo.start(item.id),
                icon: const Icon(Icons.play_arrow),
                label: Text(context.tr(item.status == TimerStatus.paused
                    ? 'Resume'
                    : finished
                        ? 'Restart'
                        : 'Start')),
              ),
          ]),
        ]),
      ),
    );
  }
}

/// Draws a track circle and a rounded arc covering [fraction] of it, starting at 12 o'clock.
class RingPainter extends CustomPainter {
  const RingPainter({
    required this.fraction,
    required this.color,
    required this.track,
    required this.stroke,
  });

  final double fraction;
  final Color color;
  final Color track;
  final double stroke;

  @override
  void paint(Canvas canvas, Size size) {
    final rect = (Offset.zero & size).deflate(stroke / 2);
    final trackPaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = stroke
      ..color = track;
    canvas.drawArc(rect, 0, 2 * math.pi, false, trackPaint);
    if (fraction <= 0) return;
    final arcPaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = stroke
      ..strokeCap = StrokeCap.round
      ..color = color;
    canvas.drawArc(rect, -math.pi / 2, 2 * math.pi * fraction.clamp(0.0, 1.0).toDouble(), false, arcPaint);
  }

  @override
  bool shouldRepaint(RingPainter old) =>
      old.fraction != fraction || old.color != color || old.track != track || old.stroke != stroke;
}
