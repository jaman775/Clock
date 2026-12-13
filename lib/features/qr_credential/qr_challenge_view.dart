import 'dart:async';

import 'package:flutter/material.dart';

/// QR challenge used while an alarm rings. It opens the native scanner (CameraX + ZXing with a
/// flashlight button). A wrong code only shows a message and reopens the scanner; the alarm keeps
/// ringing because sound/vibration belong to the native service. [onSolved] fires only when
/// [verify] accepts the scanned value.
class QrChallengeView extends StatefulWidget {
  const QrChallengeView({super.key, required this.scan, required this.verify, required this.onSolved});

  final Future<String?> Function() scan;
  final bool Function(String scanned) verify;
  final VoidCallback onSolved;

  @override
  State<QrChallengeView> createState() => _QrChallengeViewState();
}

class _QrChallengeViewState extends State<QrChallengeView> {
  String? _message;
  bool _busy = false;
  bool _solved = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _scan());
  }

  Future<void> _scan() async {
    if (_busy || _solved || !mounted) return;
    _busy = true;
    String? code;
    try {
      code = await widget.scan();
    } catch (_) {
      code = null;
    }
    _busy = false;
    if (!mounted) return;
    if (code == null) {
      setState(() => _message = 'The scanner was closed. Tap the button to scan again.');
    } else if (widget.verify(code)) {
      _solved = true;
      widget.onSolved();
    } else {
      setState(() => _message = 'That is not your registered QR code. The alarm keeps ringing.');
      unawaited(Future<void>.delayed(const Duration(seconds: 1), _scan));
    }
  }

  @override
  Widget build(BuildContext context) {
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('Scan your registered QR code to stop the alarm',
            textAlign: TextAlign.center, style: Theme.of(context).textTheme.titleSmall),
        const SizedBox(height: 12),
        FilledButton.icon(
          onPressed: _scan,
          icon: const Icon(Icons.qr_code_scanner),
          label: const Text('Open QR scanner (flashlight available)'),
        ),
        if (_message != null)
          Padding(
            padding: const EdgeInsets.only(top: 12),
            child: Semantics(
              liveRegion: true,
              child: Text(_message!,
                  textAlign: TextAlign.center,
                  style: TextStyle(color: Theme.of(context).colorScheme.error)),
            ),
          ),
      ],
    );
  }
}
