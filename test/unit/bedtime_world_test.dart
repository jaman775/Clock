import 'package:clock_app/core/utilities/time_format.dart';
import 'package:clock_app/features/bedtime/bedtime_settings.dart';
import 'package:clock_app/features/world_clock/cities.dart';
import 'package:clock_app/features/world_clock/world_clock_repository.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('bedtime', () {
    test('planned sleep across midnight', () {
      expect(plannedSleep(bedHour: 23, bedMinute: 0, wakeHour: 7, wakeMinute: 0),
          const Duration(hours: 8));
    });

    test('reminder for 23:00 -> 07:00 weekday schedule is the evening before', () {
      final r = computeReminderSchedule(
        bedHour: 23, bedMinute: 0, wakeHour: 7, wakeMinute: 0,
        leadMinutes: 30, wakeDays: {1, 2, 3, 4, 5},
      );
      expect((r.hour, r.minute), (22, 30));
      expect(r.days, {7, 1, 2, 3, 4}); // Sun..Thu evenings
    });

    test('lead time that crosses midnight shifts one more day back', () {
      final r = computeReminderSchedule(
        bedHour: 0, bedMinute: 10, wakeHour: 8, wakeMinute: 0,
        leadMinutes: 30, wakeDays: {1},
      );
      expect((r.hour, r.minute), (23, 40));
      expect(r.days, {7}); // bed 00:10 is same day as wake (no midnight crossing), reminder the evening before
    });

    test('settings json round trip', () {
      const s = BedtimeSettings(reminderEnabled: true, wakeAlarmEnabled: true, wakeDays: {2, 4});
      expect(BedtimeSettings.fromJson(s.toJson()).toJson(), s.toJson());
    });
  });

  group('world clock', () {
    test('offset descriptions', () {
      expect(describeOffsetDifference(Duration.zero), 'Same time');
      expect(describeOffsetDifference(const Duration(hours: 5, minutes: 30)), '+5 h 30 min');
      expect(describeOffsetDifference(const Duration(hours: -8)), '-8 h');
    });

    test('only Asia/Dhaka can be found', () {
      expect(WorldClockRepository.search('dhaka').single.tzId, 'Asia/Dhaka');
      expect(WorldClockRepository.search('bangladesh').single, dhaka);
      expect(WorldClockRepository.search('tokyo'), isEmpty);
    });

    test('Dhaka is UTC+6', () {
      final ref = DateTime.utc(2026, 12, 12, 0);
      expect(WorldClockRepository.nowIn(dhaka, ref).hour, 6);
      expect(WorldClockRepository.differenceFromLocal(dhaka, ref), const Duration(hours: 6));
    });
  });

  group('formatting', () {
    test('12 and 24 hour', () {
      expect(formatHm(0, 5, use24h: false), '12:05 AM');
      expect(formatHm(13, 5, use24h: false), '1:05 PM');
      expect(formatHm(13, 5, use24h: true), '13:05');
    });
    test('repeat day summary', () {
      expect(daysSummary({}), 'Once');
      expect(daysSummary({1, 2, 3, 4, 5}), 'Weekdays');
      expect(daysSummary({6, 7}), 'Weekends');
      expect(daysSummary({1, 3}), 'Mon, Wed');
    });
    test('stopwatch and timer formats', () {
      expect(formatStopwatch(83450), '01:23.45');
      expect(formatTimerDuration(const Duration(milliseconds: 59500)), '01:00');
    });
  });
}
