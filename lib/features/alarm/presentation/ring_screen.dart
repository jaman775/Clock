import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../../../app/app_services.dart';
import '../../../app/widgets/clock_logo.dart';
import '../../../core/constants/app_constants.dart';
import '../../../core/l10n/app_strings.dart';
import '../../../core/utilities/log.dart';
import '../../../core/utilities/time_format.dart';
import '../../qr_credential/qr_challenge_view.dart';
import '../../text_challenge/text_challenge.dart';
import '../../text_challenge/text_challenge_view.dart';
import '../domain/alarm.dart';
import 'emergency_gate.dart';
import 'slide_to_dismiss.dart';

/// Full-screen ringing UI. Sound and vibration are owned by the native service, so
/// nothing that happens on this screen (wrong answers, camera errors) can silence
/// the alarm; only [_stop] (after a valid dismissal) does.
class RingScreen extends StatefulWidget {
  const RingScreen({super.key, required this.alarm, required this.startedAt, required this.use24h});

  final Alarm alarm;
  final DateTime startedAt;
  final bool use24h;

  @override
  State<RingScreen> createState() => _RingScreenState();
}

class _RingScreenState extends State<RingScreen> with TickerProviderStateMixin {
  late final Timer _ticker;
  late final AnimationController _hold;
  late final AnimationController _pulse;
  late final TextChallenge _challenge = TextChallenge.random();
  DateTime _now = DateTime.now();
  bool _stopping = false;

  @override
  void initState() {
    super.initState();
    _hold = AnimationController(vsync: this, duration: AppConstants.emergencyHold)
      ..addStatusListener((s) {
        if (s == AnimationStatus.completed) {
          logInfo('RingScreen', 'Emergency stop confirmed');
          _stop();
        }
      });
    _pulse = AnimationController(vsync: this, duration: const Duration(milliseconds: 1800))..repeat();
    _ticker = Timer.periodic(const Duration(seconds: 1), (_) => setState(() => _now = DateTime.now()));
  }

  @override
  void dispose() {
    _ticker.cancel();
    _hold.dispose();
    _pulse.dispose();
    super.dispose();
  }

  Duration get _ringing => _now.difference(widget.startedAt);

  Future<void> _stop() async {
    if (_stopping) return;
    _stopping = true;
    await AppScope.of(context).bridge.stopAlarm(widget.alarm.id);
  }

  Future<void> _snooze() async {
    if (_stopping) return;
    _stopping = true;
    await AppScope.of(context).bridge.snoozeAlarm(widget.alarm.id);
  }

  // ---------------------------------------------------------------- header

  Widget _bell(ColorScheme scheme, bool reduceMotion) {
    return SizedBox.square(
      dimension: 128,
      child: AnimatedBuilder(
        animation: _pulse,
        builder: (context, _) {
          final t = reduceMotion ? 0.0 : _pulse.value;
          Widget wave(double phase) {
            final p = (t + phase) % 1.0;
            final d = 64 + 64 * p;
            return Opacity(
              opacity: reduceMotion ? 0.0 : (1 - p) * 0.45,
              child: Container(
                width: d,
                height: d,
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  border: Border.all(color: scheme.primary, width: 2),
                ),
              ),
            );
          }

          return Stack(alignment: Alignment.center, children: [
            wave(0),
            wave(0.5),
            Transform.rotate(
              angle: math.sin(t * 2 * math.pi * 4) * 0.16,
              child: Container(
                width: 64,
                height: 64,
                decoration: BoxDecoration(color: scheme.primaryContainer, shape: BoxShape.circle),
                child: Icon(Icons.alarm_rounded, size: 32, color: scheme.onPrimaryContainer),
              ),
            ),
          ]);
        },
      ),
    );
  }

  Widget _header(BuildContext context, {required bool compact}) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    final a = widget.alarm;
    final reduceMotion = MediaQuery.of(context).disableAnimations;
    final time = FittedBox(
      fit: BoxFit.scaleDown,
      child: Text(
        formatClock(_now, use24h: widget.use24h),
        style: (compact ? theme.textTheme.displayMedium : theme.textTheme.displayLarge)
            ?.copyWith(fontWeight: FontWeight.w300, height: 1.05),
      ),
    );
    return Column(children: [
      if (!compact) ...[
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          const ClockLogo(size: 26),
          const SizedBox(width: 8),
          Text(context.tr('ALARM'),
              style: theme.textTheme.labelLarge
                  ?.copyWith(letterSpacing: 3, color: scheme.onSurfaceVariant, fontWeight: FontWeight.w600)),
        ]),
        const SizedBox(height: 12),
        _bell(scheme, reduceMotion),
        const SizedBox(height: 8),
      ],
      time,
      const SizedBox(height: 4),
      Text(formatDate(_now, tr: context.tr), style: theme.textTheme.titleMedium?.copyWith(color: scheme.onSurfaceVariant)),
      if (a.label.isNotEmpty) ...[
        const SizedBox(height: 14),
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
          decoration: BoxDecoration(color: scheme.secondaryContainer, borderRadius: BorderRadius.circular(20)),
          child: Row(mainAxisSize: MainAxisSize.min, children: [
            Icon(Icons.label_outline_rounded, size: 18, color: scheme.onSecondaryContainer),
            const SizedBox(width: 6),
            Flexible(
              child: Text(a.label,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: theme.textTheme.titleSmall?.copyWith(color: scheme.onSecondaryContainer)),
            ),
          ]),
        ),
      ],
    ]);
  }

  // -------------------------------------------------------------- controls

  Widget _normalControls() {
    final scheme = Theme.of(context).colorScheme;
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        SlideToDismiss(label: context.tr('Slide to dismiss'), onCompleted: _stop),
        const SizedBox(height: 16),
        Row(children: [
          Expanded(
            child: FilledButton.tonalIcon(
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(56)),
              onPressed: _snooze,
              icon: const Icon(Icons.snooze_rounded),
              label: FittedBox(
                fit: BoxFit.scaleDown,
                child: Text(context.tr('Snooze {n} min', {'n': widget.alarm.snoozeMinutes}), maxLines: 1),
              ),
            ),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: FilledButton.icon(
              style: FilledButton.styleFrom(
                minimumSize: const Size.fromHeight(56),
                backgroundColor: scheme.primary,
                foregroundColor: scheme.onPrimary,
              ),
              onPressed: _stop,
              icon: const Icon(Icons.stop_rounded),
              label: Text(context.tr('STOP')),
            ),
          ),
        ]),
      ],
    );
  }

  Widget _qrControls(BuildContext context) {
    final qr = AppScope.of(context).qr;
    if (!qr.hasCredential) {
      // Only reachable if the credential was lost (e.g. data restore): a challenge
      // is impossible, so fall back to a plain stop button rather than trapping the user.
      return Column(mainAxisSize: MainAxisSize.min, children: [
        Text(context.tr('No QR code is registered on this device, so this alarm cannot ask for one.'),
            textAlign: TextAlign.center),
        const SizedBox(height: 12),
        FilledButton(
          style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
          onPressed: _stop,
          child: Text(context.tr('Stop alarm')),
        ),
      ]);
    }
    return QrChallengeView(
      scan: AppScope.of(context).bridge.scanQr,
      verify: qr.verify,
      onSolved: _stop,
    );
  }

  Widget _challengeCard(Widget child) {
    final scheme = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.all(20),
      decoration: BoxDecoration(
        color: scheme.surfaceContainer,
        borderRadius: BorderRadius.circular(28),
        border: Border.all(color: scheme.outlineVariant),
      ),
      child: child,
    );
  }

  Widget _emergency() {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    if (!EmergencyGate.isAvailable(_ringing)) {
      final left = EmergencyGate.untilAvailable(_ringing);
      return Row(mainAxisAlignment: MainAxisAlignment.center, children: [
        Icon(Icons.lock_clock_rounded, size: 16, color: scheme.onSurfaceVariant),
        const SizedBox(width: 6),
        Flexible(
          child: Text(
            context.tr('Emergency stop available in {t}', {'t': formatTimerDuration(left)}),
            style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant),
          ),
        ),
      ]);
    }
    return GestureDetector(
      onLongPressStart: (_) => _hold.forward(),
      onLongPressEnd: (_) => _hold.reverse(),
      onLongPressCancel: () => _hold.reverse(),
      child: Semantics(
        button: true,
        label: context.tr('Emergency stop. Press and hold for {n} seconds.', {'n': AppConstants.emergencyHold.inSeconds}),
        child: ExcludeSemantics(
          child: AnimatedBuilder(
            animation: _hold,
            builder: (context, _) => Stack(alignment: Alignment.center, children: [
              LinearProgressIndicator(
                value: _hold.value,
                minHeight: 52,
                borderRadius: BorderRadius.circular(26),
                backgroundColor: scheme.errorContainer,
                color: scheme.error,
              ),
              Text(context.tr('Hold {n} s for emergency stop', {'n': AppConstants.emergencyHold.inSeconds}),
                  style: theme.textTheme.titleSmall?.copyWith(color: scheme.onErrorContainer)),
            ]),
          ),
        ),
      ),
    );
  }

  // ----------------------------------------------------------------- build

  @override
  Widget build(BuildContext context) {
    final a = widget.alarm;
    final scheme = Theme.of(context).colorScheme;
    final qr = AppScope.of(context).qr;
    final showEmergency = a.mode == DismissMode.text || (a.mode == DismissMode.qr && qr.hasCredential);
    return PopScope(
      canPop: false, // back gesture never dismisses a ringing alarm
      child: Scaffold(
        body: DecoratedBox(
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topCenter,
              end: Alignment.bottomCenter,
              colors: [Color.alphaBlend(scheme.primary.withAlpha(36), scheme.surface), scheme.surface],
            ),
          ),
          child: SafeArea(
            child: LayoutBuilder(builder: (context, c) {
              // The keyboard shrinks the available height: drop the big animation then.
              final compact = c.maxHeight < 560;
              return SingleChildScrollView(
                padding: const EdgeInsets.fromLTRB(24, 16, 24, 16),
                child: ConstrainedBox(
                  constraints: BoxConstraints(minHeight: c.maxHeight - 32),
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      _header(context, compact: compact),
                      const SizedBox(height: 24),
                      switch (a.mode) {
                        DismissMode.normal => _normalControls(),
                        DismissMode.text => _challengeCard(TextChallengeView(challenge: _challenge, onSolved: _stop)),
                        DismissMode.qr => _challengeCard(_qrControls(context)),
                      },
                      const SizedBox(height: 20),
                      if (showEmergency) _emergency(),
                    ],
                  ),
                ),
              );
            }),
          ),
        ),
      ),
    );
  }
}
