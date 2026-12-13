import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../../app/app_services.dart';
import '../../core/platform/native_bridge.dart';
import '../../core/utilities/time_format.dart';
import 'qr_credential_repository.dart';

/// Manage the single universal QR credential.
class QrCredentialPage extends StatefulWidget {
  const QrCredentialPage({super.key});

  @override
  State<QrCredentialPage> createState() => _QrCredentialPageState();
}

class _QrCredentialPageState extends State<QrCredentialPage> {
  void _snack(String msg) =>
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg)));

  Future<bool> _confirmReplace(QrCredentialRepository qr) async {
    if (!qr.hasCredential) return true;
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Replace QR code?'),
        content: const Text(
            'The current QR code will stop working immediately for every alarm that uses QR '
            'dismissal. Make sure you can reach the new code when the alarm rings.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Replace')),
        ],
      ),
    );
    return ok == true;
  }

  Future<void> _generate() async {
    final qr = AppScope.of(context).qr;
    if (!await _confirmReplace(qr)) return;
    try {
      await qr.generateAndRegister();
      if (mounted) _snack('New QR code created. Save or print it now.');
    } catch (_) {
      if (mounted) _snack('Could not store the QR code securely on this device.');
    }
  }

  Future<void> _scan() async {
    final qr = AppScope.of(context).qr;
    final scanned = await AppScope.of(context).bridge.scanQr();
    if (scanned == null || !mounted) return;
    if (!await _confirmReplace(qr)) return;
    try {
      await qr.register(scanned);
      if (mounted) _snack('QR code registered.');
    } on FormatException catch (e) {
      if (mounted) _snack(e.message);
    } catch (_) {
      if (mounted) _snack('Could not store the QR code securely on this device.');
    }
  }

  /// Opens the scanner so the user can check the camera and flashlight before relying on them at night.
  Future<void> _test() async {
    final qr = AppScope.of(context).qr;
    final scanned = await AppScope.of(context).bridge.scanQr();
    if (scanned == null || !mounted) return;
    _snack(qr.verify(scanned)
        ? 'Scanner works: this is your registered QR code.'
        : 'Scanner works, but this is a different QR code.');
  }

  Future<void> _action(String name, Future<Object?> Function(List<int> png) run) async {
    final value = AppScope.of(context).qr.value;
    if (value == null) return;
    try {
      final png = await AppScope.of(context).bridge.renderQr(value, 1024);
      if (png == null) throw StateError('no image');
      await run(png);
    } catch (e) {
      if (mounted) _snack('Could not $name the QR code.');
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppScope.of(context);
    final bridge = s.bridge;
    return Scaffold(
      appBar: AppBar(title: const Text('QR code')),
      body: ListenableBuilder(
        listenable: s.qr,
        builder: (context, _) {
          final qr = s.qr;
          return ListView(
            padding: const EdgeInsets.all(16),
            children: [
              const Text(
                'One QR code works for every alarm set to QR dismissal. Print it and keep it '
                'somewhere you have to get up to reach, such as the bathroom.',
              ),
              const SizedBox(height: 16),
              if (qr.hasCredential) ...[
                Center(
                  child: Semantics(
                    label: 'Your registered QR code',
                    child: _QrPreview(bridge: bridge, value: qr.value!),
                  ),
                ),
                const SizedBox(height: 8),
                Center(
                  child: Text(
                    '${qr.source == QrSource.generated ? 'Created' : 'Registered'} '
                    '${formatDate(qr.registeredAt!)}',
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
                ),
                const SizedBox(height: 16),
                Wrap(spacing: 8, runSpacing: 8, alignment: WrapAlignment.center, children: [
                  OutlinedButton.icon(
                    onPressed: () => _action('save', (png) async {
                      final ok = await bridge.saveImage(Uint8List.fromList(png), 'clock-qr.png');
                      if (mounted) _snack(ok ? 'Saved to Pictures/Clock.' : 'Could not save the image.');
                      return null;
                    }),
                    icon: const Icon(Icons.save_alt),
                    label: const Text('Save'),
                  ),
                  OutlinedButton.icon(
                    onPressed: () => _action('share', (png) => bridge.shareImage(Uint8List.fromList(png))),
                    icon: const Icon(Icons.share),
                    label: const Text('Share'),
                  ),
                  OutlinedButton.icon(
                    onPressed: () => _action('print', (png) => bridge.printImage(Uint8List.fromList(png))),
                    icon: const Icon(Icons.print),
                    label: const Text('Print'),
                  ),
                ]),
                const Divider(height: 40),
                Text('Replace', style: Theme.of(context).textTheme.titleSmall),
              ] else
                const Card(
                  child: Padding(
                    padding: EdgeInsets.all(16),
                    child: Text('No QR code is registered yet.'),
                  ),
                ),
              const SizedBox(height: 8),
              FilledButton.icon(
                onPressed: _generate,
                icon: const Icon(Icons.auto_awesome),
                label: Text(qr.hasCredential ? 'Create a new QR code' : 'Create a QR code'),
              ),
              const SizedBox(height: 8),
              OutlinedButton.icon(
                onPressed: _scan,
                icon: const Icon(Icons.qr_code_scanner),
                label: const Text('Scan an existing QR code'),
              ),
              if (qr.hasCredential) ...[
                const SizedBox(height: 8),
                OutlinedButton.icon(
                  onPressed: _test,
                  icon: const Icon(Icons.flashlight_on),
                  label: const Text('Test scanner (camera + flashlight)'),
                ),
              ],
              const SizedBox(height: 24),
              Text(
                'Lost access to your code, or is the camera broken? A challenge alarm offers an '
                'emergency stop after it has rung for 5 minutes: press and hold the button for '
                '10 seconds.',
                style: Theme.of(context).textTheme.bodySmall,
              ),
            ],
          );
        },
      ),
    );
  }
}

/// The registered QR code, rendered natively (ZXing) so no Dart QR library is needed.
class _QrPreview extends StatelessWidget {
  const _QrPreview({required this.bridge, required this.value});

  final NativeBridge bridge;
  final String value;

  @override
  Widget build(BuildContext context) {
    return FutureBuilder<Uint8List?>(
      future: bridge.renderQr(value, 600),
      builder: (context, snap) {
        final bytes = snap.data;
        return Container(
          width: 240,
          height: 240,
          color: Colors.white,
          alignment: Alignment.center,
          child: bytes == null
              ? const CircularProgressIndicator()
              : Image.memory(bytes, width: 240, height: 240, filterQuality: FilterQuality.none),
        );
      },
    );
  }
}
