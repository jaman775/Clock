import 'package:clock_app/features/alarm/data/alarm_repository.dart';
import 'package:clock_app/features/alarm/data/alarm_storage.dart';
import 'package:clock_app/features/alarm/domain/alarm.dart';
import 'package:clock_app/features/qr_credential/qr_credential_repository.dart';
import 'package:flutter_test/flutter_test.dart';

/// Pure-Dart flow test (no device): create alarms, switch to QR mode, replace the
/// credential, and check the "next alarm" information. Native AlarmManager behaviour
/// is covered by the Kotlin unit test and the manual checklist in README.
void main() {
  test('QR alarm flow', () async {
    final alarms = AlarmRepository(InMemoryAlarmStorage());
    final qr = QrCredentialRepository(InMemorySecureStore());

    final first = await qr.generateAndRegister();
    await alarms.upsert(Alarm(
      id: alarms.nextId(), hour: 7, minute: 0, mode: DismissMode.qr, repeatDays: {1, 2, 3, 4, 5},
    ));
    expect(alarms.hasQrAlarms, true);
    expect(qr.verify(first), true);

    await qr.register('https://example.com/other'); // replace
    expect(qr.verify(first), false, reason: 'old credential must be invalid for all alarms');

    final next = alarms.nextAlarm(DateTime(2026, 12, 12, 12)); // Saturday noon
    expect(next!.at, DateTime(2026, 12, 14, 7));
  });
}
