import 'package:clock_app/features/alarm/domain/alarm_schedule.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  // 2026-12-11 is a Friday, 2026-12-14 a Monday.
  DateTime? next(int h, int m, Set<int> days, DateTime from) =>
      computeNextTrigger(hour: h, minute: m, repeatDays: days, from: from);

  test('one-time alarm later today', () {
    expect(next(7, 30, {}, DateTime(2026, 12, 12, 6)), DateTime(2026, 12, 12, 7, 30));
  });

  test('one-time alarm already passed rings tomorrow', () {
    expect(next(7, 30, {}, DateTime(2026, 12, 12, 8)), DateTime(2026, 12, 13, 7, 30));
  });

  test('same instant is not reused', () {
    expect(next(7, 30, {}, DateTime(2026, 12, 12, 7, 30)), DateTime(2026, 12, 13, 7, 30));
  });

  test('weekday alarm skips the weekend', () {
    expect(next(7, 0, {1, 2, 3, 4, 5}, DateTime(2026, 12, 11, 18)), DateTime(2026, 12, 14, 7));
  });

  test('single weekday after its time goes to next week', () {
    expect(next(9, 0, {1}, DateTime(2026, 12, 14, 10)), DateTime(2026, 12, 21, 9));
  });

  test('single weekday before its time rings today', () {
    expect(next(9, 0, {1}, DateTime(2026, 12, 14, 8)), DateTime(2026, 12, 14, 9));
  });

  test('rolls over month and year', () {
    expect(next(7, 0, {}, DateTime(2026, 12, 31, 23)), DateTime(2027, 1, 1, 7));
  });
}
