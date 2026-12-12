import 'package:flutter/material.dart';

import 'qr_scanner_view.dart';

/// Full-screen scanner that returns the first scanned QR content.
class QrScanPage extends StatelessWidget {
  const QrScanPage({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Scan QR code')),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          children: [
            const Text('Point the camera at the QR code you want to use as your alarm key.'),
            const SizedBox(height: 16),
            Expanded(child: QrScannerView(onCode: (v) => Navigator.of(context).pop(v))),
          ],
        ),
      ),
    );
  }
}
