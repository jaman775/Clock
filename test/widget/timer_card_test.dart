import 'package:clock_app/core/l10n/app_strings.dart';
import 'package:clock_app/features/timer/timer_model.dart';
import 'package:clock_app/features/timer/timer_page.dart';
import 'package:clock_app/features/timer/timer_repository.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

class _NoopScheduler implements TimerScheduler {
  @override
  Future<void> schedule(int id, DateTime endAt, String label) async {}
  @override
  Future<void> cancel(int id) async {}
}

void main() {
  late TimerRepository repo;
  final now = DateTime(2026, 12, 14, 10);

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    repo = TimerRepository(await SharedPreferences.getInstance(), _NoopScheduler(), clock: () => now);
  });

  Widget host(TimerItem item, {String lang = 'en'}) => MaterialApp(
        home: AppStrings(
          code: lang,
          child: Scaffold(body: SingleChildScrollView(child: TimerCard(item: item, now: now, repo: repo))),
        ),
      );

  RingPainter ring(WidgetTester tester) => tester
      .widgetList<CustomPaint>(find.byType(CustomPaint))
      .map((p) => p.painter)
      .whereType<RingPainter>()
      .single;

  testWidgets('idle timer shows a full ring, the time and a Start button', (tester) async {
    await tester.pumpWidget(host(const TimerItem(id: 1, durationMs: 300000)));
    expect(find.text('05:00'), findsOneWidget);
    expect(find.text('of 05:00'), findsOneWidget);
    expect(find.text('Start'), findsOneWidget);
    expect(ring(tester).fraction, 1.0);
  });

  testWidgets('a running timer shows the part of the ring that is left', (tester) async {
    final item = TimerItem(
      id: 1,
      durationMs: 600000,
      status: TimerStatus.running,
      endAtMs: now.add(const Duration(minutes: 3)).millisecondsSinceEpoch,
    );
    await tester.pumpWidget(host(item));
    expect(find.text('03:00'), findsOneWidget);
    expect(find.text('Pause'), findsOneWidget);
    expect(ring(tester).fraction, closeTo(0.3, 0.001));
  });

  testWidgets('a finished timer says so and restarts', (tester) async {
    await tester.pumpWidget(host(const TimerItem(id: 1, durationMs: 60000, status: TimerStatus.finished, remainingMs: 0)));
    expect(find.text('Time is up'), findsOneWidget);
    expect(find.text('Restart'), findsOneWidget);
  });

  testWidgets('the card is shown in Bengali when the app language is Bengali', (tester) async {
    await tester.pumpWidget(host(const TimerItem(id: 1, durationMs: 300000), lang: 'bn'));
    expect(find.text('শুরু'), findsOneWidget);
    expect(find.text('রিসেট'), findsOneWidget);
    expect(find.text('/ 05:00'), findsOneWidget);
    expect(find.text('Start'), findsNothing);
  });
}
