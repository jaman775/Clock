import 'dart:async';

import 'package:flutter/material.dart';

import '../../../app/app_services.dart';
import '../../../core/constants/app_constants.dart';
import '../../../core/utilities/log.dart';
import '../../../core/utilities/time_format.dart';
import '../../qr_credential/qr_challenge_view.dart';
import '../../text_challenge/text_challenge.dart';
import '../../text_challenge/text_challenge_view.dart';
import '../domain/alarm.dart';
import 'emergency_gate.dart';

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

class _RingScreenState extends State<RingScreen> with SingleTickerProviderStateMixin {
  late final Timer _ticker;
  late final AnimationController _hold;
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
    _ticker = Timer.periodic(const Duration(seconds: 1), (_) => setState(() => _now = DateTime.now()));
  }

  @override
  void dispose() {
    _ticker.cancel();
    _hold.dispose();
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

  Widget _normalControls() {
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Dismissible(
          key: const ValueKey('swipe-dismiss'),
          direction: DismissDirection.horizontal,
          onDismissed: (_) => _stop(),
          child: Container(
            height: 64,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              color: Theme.of(context).colorScheme.secondaryContainer,
              borderRadius: BorderRadius.circular(32),
            ),
            child: const Text('Swipe to dismiss'),
          ),
        ),
        const SizedBox(height: 16),
        Row(children: [
          Expanded(
            child: FilledButton.tonalIcon(
              onPressed: _snooze,
              icon: const Icon(Icons.snooze),
              label: Text('Snooze ${widget.alarm.snoozeMinutes} min'),
            ),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: FilledButton.icon(
              onPressed: _stop,
              icon: const Icon(Icons.stop),
              label: const Text('STOP'),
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
        const Text('No QR code is registered on this device, so this alarm cannot ask for one.',
            textAlign: TextAlign.center),
        const SizedBox(height: 12),
        FilledButton(onPressed: _stop, child: const Text('Stop alarm')),
      ]);
    }
    return QrChallengeView(
      scan: AppScope.of(context).bridge.scanQr,
      verify: qr.verify,
      onSolved: _stop,
    );
  }

  Widget _emergency() {
    if (!EmergencyGate.isAvailable(_ringing)) {
      final left = EmergencyGate.untilAvailable(_ringing);
      return Text(
        'Emergency stop available in ${formatTimerDuration(left)}',
        style: Theme.of(context).textTheme.bodySmall,
      );
    }
    return GestureDetector(
      onLongPressStart: (_) => _hold.forward(),
      onLongPressEnd: (_) => _hold.reverse(),
      onLongPressCancel: () => _hold.reverse(),
      child: Semantics(
        button: true,
        label: 'Emergency stop. Press and hold for ${AppConstants.emergencyHold.inSeconds} seconds.',
        child: AnimatedBuilder(
          animation: _hold,
          builder: (context, _) => Stack(alignment: Alignment.center, children: [
            LinearProgressIndicator(value: _hold.value, minHeight: 44,
                borderRadius: BorderRadius.circular(22)),
            Text('Hold ${AppConstants.emergencyHold.inSeconds} s for emergency stop'),
          ]),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final a = widget.alarm;
    final theme = Theme.of(context);
    return PopScope(
      canPop: false, // back gesture never dismisses a ringing alarm
      child: Scaffold(
        body: SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(24),
            child: ConstrainedBox(
              constraints: BoxConstraints(minHeight: MediaQuery.of(context).size.height - 96),
              child: Column(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Column(children: [
                    const SizedBox(height: 24),
                    Text(formatClock(_now, use24h: widget.use24h),
                        style: theme.textTheme.displayLarge),
                    if (a.label.isNotEmpty) ...[
                      const SizedBox(height: 8),
                      Text(a.label, style: theme.textTheme.headlineSmall),
                    ],
                  ]),
                  const SizedBox(height: 32),
                  switch (a.mode) {
                    DismissMode.normal => _normalControls(),
                    DismissMode.text => TextChallengeView(challenge: _challenge, onSolved: _stop),
                    DismissMode.qr => _qrControls(context),
                  },
                  const SizedBox(height: 32),
                  if (a.mode != DismissMode.normal && AppScope.of(context).qr.hasCredential ||
                      a.mode == DismissMode.text)
                    _emergency(),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
