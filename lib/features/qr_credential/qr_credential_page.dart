import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../../app/app_services.dart';
import '../../core/l10n/app_strings.dart';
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
        title: Text(context.tr('Replace QR code?')),
        content: Text(context.tr(
            'The current QR code will stop working immediately for every alarm that uses QR '
            'dismissal. Make sure you can reach the new code when the alarm rings.')),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(context.tr('Cancel'))),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(context.tr('Replace'))),
        ],
      ),
    );
    return ok == true;
  }

  Future<void> _generate() async {
    final qr = AppScope.of(context).qr;
    if (qr.value == QrCredentialRepository.universalText) {
      _snack(context.tr('This is already your QR code. Print it once and keep using it.'));
      return;
    }
    if (!await _confirmReplace(qr)) return;
    try {
      await qr.generateAndRegister();
      if (mounted) _snack(context.tr('QR code created. Save or print it once and keep using it.'));
    } catch (_) {
      if (mounted) _snack(context.tr('Could not store the QR code securely on this device.'));
    }
  }

  Future<void> _scan() async {
    final qr = AppScope.of(context).qr;
    final scanned = await AppScope.of(context).bridge.scanQr();
    if (scanned == null || !mounted) return;
    if (!await _confirmReplace(qr)) return;
    try {
      await qr.register(scanned);
      if (mounted) _snack(context.tr('QR code registered.'));
    } on FormatException catch (e) {
      if (mounted) _snack(context.tr(e.message));
    } catch (_) {
      if (mounted) _snack(context.tr('Could not store the QR code securely on this device.'));
    }
  }

  Future<void> _action(String name, Future<Object?> Function(List<int> png) run) async {
    final value = AppScope.of(context).qr.value;
    if (value == null) return;
    try {
      final png = await AppScope.of(context).bridge.renderQr(value, 1024);
      if (png == null) throw StateError('no image');
      await run(png);
    } catch (e) {
      if (mounted) _snack(context.tr('Could not {action} the QR code.', {'action': context.tr(name)}));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppScope.of(context);
    final bridge = s.bridge;
    return Scaffold(
      appBar: AppBar(title: Text(context.tr('QR code'))),
      body: ListenableBuilder(
        listenable: s.qr,
        builder: (context, _) {
          final qr = s.qr;
          return ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Text(
                context.tr(
                  'One QR code works for every alarm set to QR dismissal. "Create a QR code" always makes the '
                  'same code, so you only have to print it once. Keep it somewhere you have to get up to '
                  'reach, such as the bathroom.',
                ),
              ),
              const SizedBox(height: 16),
              if (qr.hasCredential) ...[
                Center(
                  child: Semantics(
                    label: context.tr('Your registered QR code'),
                    child: _QrPreview(bridge: bridge, value: qr.value!),
                  ),
                ),
                const SizedBox(height: 8),
                Center(
                  child: Text(
                    context.tr(qr.source == QrSource.generated ? 'Created {date}' : 'Registered {date}',
                        {'date': formatDate(qr.registeredAt!, tr: context.tr)}),
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
                ),
                const SizedBox(height: 16),
                Wrap(spacing: 8, runSpacing: 8, alignment: WrapAlignment.center, children: [
                  OutlinedButton.icon(
                    onPressed: () {
                      // Translate before the async gap so no BuildContext is used after it.
                      final saved = context.tr('Saved to Pictures/Clock.');
                      final failed = context.tr('Could not save the image.');
                      _action('save', (png) async {
                        final ok = await bridge.saveImage(Uint8List.fromList(png), 'clock-qr.png');
                        if (mounted) _snack(ok ? saved : failed);
                        return null;
                      });
                    },
                    icon: const Icon(Icons.save_alt),
                    label: Text(context.tr('Save')),
                  ),
                  OutlinedButton.icon(
                    onPressed: () => _action('share', (png) => bridge.shareImage(Uint8List.fromList(png))),
                    icon: const Icon(Icons.share),
                    label: Text(context.tr('Share')),
                  ),
                  OutlinedButton.icon(
                    onPressed: () => _action('print', (png) => bridge.printImage(Uint8List.fromList(png))),
                    icon: const Icon(Icons.print),
                    label: Text(context.tr('Print')),
                  ),
                ]),
              ] else
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(16),
                    child: Text(context.tr('No QR code is registered yet.')),
                  ),
                ),
              const SizedBox(height: 8),
              FilledButton.icon(
                onPressed: _generate,
                icon: const Icon(Icons.auto_awesome),
                label: Text(context.tr('Create a QR code')),
              ),
              const SizedBox(height: 8),
              OutlinedButton.icon(
                onPressed: _scan,
                icon: const Icon(Icons.qr_code_scanner),
                label: Text(context.tr('Scan an existing QR code')),
              ),
              const SizedBox(height: 24),
              Text(
                context.tr('Lost access to your code, or is the camera broken? A challenge alarm offers an '
                    'emergency stop after it has rung for 5 minutes: press and hold the button for '
                    '10 seconds.'),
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
