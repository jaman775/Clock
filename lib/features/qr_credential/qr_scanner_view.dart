import 'dart:async';

import 'package:flutter/material.dart';
import 'package:mobile_scanner/mobile_scanner.dart';

/// Camera preview that reports every decoded QR code. Handles permission
/// and camera errors by showing a message (and calling [onError]).
class QrScannerView extends StatefulWidget {
  const QrScannerView({super.key, required this.onCode, this.onError});

  final ValueChanged<String> onCode;
  final ValueChanged<String>? onError;

  @override
  State<QrScannerView> createState() => _QrScannerViewState();
}

class _QrScannerViewState extends State<QrScannerView> {
  final MobileScannerController _controller = MobileScannerController(
    formats: const [BarcodeFormat.qrCode],
  );

  @override
  void dispose() {
    unawaited(_controller.dispose());
    super.dispose();
  }

  String _describe(MobileScannerException e) {
    if (e.errorCode == MobileScannerErrorCode.permissionDenied) {
      return 'Camera permission is denied. Allow camera access for Clock in system settings.';
    }
    return 'The camera could not be started (${e.errorDetails?.message ?? e.errorCode.name}).';
  }

  @override
  Widget build(BuildContext context) {
    return ClipRRect(
      borderRadius: BorderRadius.circular(24),
      child: Stack(
        fit: StackFit.expand,
        children: [
          MobileScanner(
            controller: _controller,
            onDetect: (capture) {
              for (final b in capture.barcodes) {
                final v = b.rawValue;
                if (v != null && v.isNotEmpty) {
                  widget.onCode(v);
                  break;
                }
              }
            },
            errorBuilder: (context, error, child) {
              final msg = _describe(error);
              WidgetsBinding.instance.addPostFrameCallback((_) => widget.onError?.call(msg));
              return Container(
                color: Theme.of(context).colorScheme.errorContainer,
                padding: const EdgeInsets.all(24),
                alignment: Alignment.center,
                child: Text(msg, textAlign: TextAlign.center),
              );
            },
          ),
          // Flashlight for dark rooms (e.g. an alarm at night). Hidden when the phone has no torch.
          Positioned(
            left: 0,
            right: 0,
            bottom: 12,
            child: Center(
              child: ValueListenableBuilder<MobileScannerState>(
                valueListenable: _controller,
                builder: (context, state, _) {
                  if (state.torchState == TorchState.unavailable) return const SizedBox.shrink();
                  final on = state.torchState == TorchState.on;
                  return FilledButton.tonalIcon(
                    onPressed: () => unawaited(_controller.toggleTorch()),
                    icon: Icon(on ? Icons.flashlight_off : Icons.flashlight_on),
                    label: Text(on ? 'Flashlight off' : 'Flashlight on'),
                  );
                },
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// Scanner used while an alarm rings. Wrong codes only show a message; the alarm
/// is never touched. [onSolved] fires only when [verify] accepts the scanned value.
class QrChallengeView extends StatefulWidget {
  const QrChallengeView({super.key, required this.verify, required this.onSolved});

  final bool Function(String scanned) verify;
  final VoidCallback onSolved;

  @override
  State<QrChallengeView> createState() => _QrChallengeViewState();
}

class _QrChallengeViewState extends State<QrChallengeView> {
  String? _message;
  DateTime _ignoreUntil = DateTime.fromMillisecondsSinceEpoch(0);
  bool _solved = false;

  void _onCode(String value) {
    if (_solved || DateTime.now().isBefore(_ignoreUntil)) return;
    if (widget.verify(value)) {
      _solved = true;
      widget.onSolved();
    } else {
      // Throttle so one wrong code held in front of the camera does not spam.
      _ignoreUntil = DateTime.now().add(const Duration(seconds: 2));
      setState(() => _message = 'That is not your registered QR code. The alarm keeps ringing.');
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
        SizedBox(height: 300, child: QrScannerView(onCode: _onCode)),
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
