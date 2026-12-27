import 'package:clock_app/features/alarm/domain/alarm.dart';
import 'package:clock_app/features/alarm/presentation/alarm_tile.dart';
import 'package:clock_app/features/alarm/presentation/emergency_gate.dart';
import 'package:clock_app/features/text_challenge/text_challenge.dart';
import 'package:clock_app/features/text_challenge/text_challenge_view.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  testWidgets('a wrong word keeps the alarm going and is shown; case and punctuation are ignored', (tester) async {
    var solved = 0;
    await tester.pumpWidget(MaterialApp(
      home: Scaffold(
        body: TextChallengeView(
          challenge: const TextChallenge('I am ready to start my day.'),
          onSolved: () => solved++,
        ),
      ),
    ));
    expect(find.text('I am ready to start my day.'), findsOneWidget);
    // There is no Stop / Snooze button on a challenge screen.
    expect(find.text('STOP'), findsNothing);
    expect(find.textContaining('Snooze'), findsNothing);

    await tester.enterText(find.byType(TextField), 'i am raedy to start my day.');
    // Rebuild so the Check button becomes enabled before it is tapped.
    await tester.pump();
    await tester.tap(find.text('Check'));
    await tester.pump();
    expect(solved, 0);
    expect(find.textContaining('1 word needs fixing'), findsOneWidget);
    expect(find.textContaining('You typed "raedy" but the word is "ready"'), findsOneWidget);

    // Different capitalization and no punctuation are accepted.
    await tester.enterText(find.byType(TextField), 'I AM READY to start my DAY');
    await tester.pump();
    await tester.tap(find.text('Check'));
    await tester.pump();
    expect(solved, 1);
  });

  testWidgets('alarm tile shows time, label, days and toggles', (tester) async {
    bool? toggled;
    await tester.pumpWidget(MaterialApp(
      home: Scaffold(
        body: AlarmTile(
          alarm: const Alarm(
            id: 1, hour: 7, minute: 5, label: 'Work',
            repeatDays: {1, 2, 3, 4, 5}, mode: DismissMode.qr,
          ),
          use24h: false,
          onTap: () {},
          onToggle: (v) => toggled = v,
        ),
      ),
    ));
    expect(find.text('7:05 AM'), findsOneWidget);
    expect(find.textContaining('Work'), findsOneWidget);
    expect(find.textContaining('Weekdays'), findsOneWidget);
    await tester.tap(find.byType(Switch));
    expect(toggled, false);
  });

  test('emergency stop is delayed', () {
    expect(EmergencyGate.isAvailable(const Duration(minutes: 1)), false);
    expect(EmergencyGate.isAvailable(const Duration(minutes: 5)), true);
    expect(EmergencyGate.untilAvailable(const Duration(minutes: 4)), const Duration(minutes: 1));
    expect(EmergencyGate.untilAvailable(const Duration(minutes: 9)), Duration.zero);
  });
}
