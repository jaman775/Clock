import 'dart:async';

import 'package:flutter/material.dart';

import '../../core/l10n/app_strings.dart';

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
      setState(() => _message = context.tr('The scanner was closed. Tap the button to scan again.'));
    } else if (widget.verify(code)) {
      _solved = true;
      widget.onSolved();
    } else {
      setState(() => _message = context.tr('That is not your registered QR code. The alarm keeps ringing.'));
      unawaited(Future<void>.delayed(const Duration(seconds: 1), _scan));
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final scheme = theme.colorScheme;
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Center(
          child: Container(
            width: 72,
            height: 72,
            decoration: BoxDecoration(color: scheme.primaryContainer, borderRadius: BorderRadius.circular(22)),
            child: Icon(Icons.qr_code_scanner_rounded, size: 38, color: scheme.onPrimaryContainer),
          ),
        ),
        const SizedBox(height: 14),
        Text(context.tr('Scan your registered QR code to stop the alarm'),
            textAlign: TextAlign.center,
            style: theme.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w600)),
        const SizedBox(height: 2),
        Text(context.tr('The camera opens by itself. Use the flashlight button if it is dark.'),
            textAlign: TextAlign.center,
            style: theme.textTheme.bodySmall?.copyWith(color: scheme.onSurfaceVariant)),
        const SizedBox(height: 16),
        FilledButton.icon(
          style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(54)),
          onPressed: _scan,
          icon: const Icon(Icons.photo_camera_outlined),
          label: Text(context.tr('Open QR scanner')),
        ),
        if (_message != null)
          Padding(
            padding: const EdgeInsets.only(top: 12),
            child: Semantics(
              liveRegion: true,
              child: Container(
                padding: const EdgeInsets.all(12),
                decoration: BoxDecoration(color: scheme.errorContainer, borderRadius: BorderRadius.circular(16)),
                child: Row(children: [
                  Icon(Icons.error_outline_rounded, color: scheme.onErrorContainer),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Text(_message!,
                        style: theme.textTheme.bodyMedium?.copyWith(color: scheme.onErrorContainer)),
                  ),
                ]),
              ),
            ),
          ),
      ],
    );
  }
}
