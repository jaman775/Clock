import 'dart:convert';

import 'package:flutter/material.dart';

import 'app/app.dart';
import 'app/app_services.dart';
import 'core/platform/native_bridge.dart';
import 'features/alarm/domain/alarm.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  final bridge = NativeBridge();
  final services = await AppServices.create(bridge: bridge);

  // AlarmActivity (the lock-screen ringing screen) is the same Flutter app started
  // with a ring context; MainActivity gets null and shows the normal UI.
  final ringJson = await bridge.getRingContext();
  if (ringJson != null) {
    final j = jsonDecode(ringJson) as Map<String, dynamic>;
    final alarm = Alarm.fromJson(Map<String, dynamic>.from(j['alarm'] as Map));
    final startedAt = DateTime.fromMillisecondsSinceEpoch((j['startedAtMs'] as num).toInt());
    runApp(AppScope(services: services, child: RingApp(alarm: alarm, startedAt: startedAt)));
  } else {
    runApp(AppScope(services: services, child: const ClockApp()));
  }
}
