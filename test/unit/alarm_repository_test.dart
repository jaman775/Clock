import 'package:clock_app/core/constants/app_constants.dart';
import 'package:clock_app/features/alarm/data/alarm_repository.dart';
import 'package:clock_app/features/alarm/data/alarm_storage.dart';
import 'package:clock_app/features/alarm/domain/alarm.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  late InMemoryAlarmStorage storage;
  late AlarmRepository repo;

  setUp(() {
    storage = InMemoryAlarmStorage();
    repo = AlarmRepository(storage);
  });

  test('upsert persists and survives a reload', () async {
    await repo.upsert(Alarm(
      id: repo.nextId(),
      hour: 6,
      minute: 45,
      label: 'Gym',
      repeatDays: {1, 3, 5},
      mode: DismissMode.qr,
      snoozeMinutes: 5,
    ));
    final fresh = AlarmRepository(storage);
    await fresh.load();
    final a = fresh.alarms.single;
    expect(a.label, 'Gym');
    expect(a.repeatDays, {1, 3, 5});
    expect(a.mode, DismissMode.qr);
    expect(a.snoozeMinutes, 5);
  });

  test('ids are unique and increasing', () async {
    await repo.upsert(Alarm(id: repo.nextId(), hour: 1, minute: 0));
    await repo.upsert(Alarm(id: repo.nextId(), hour: 2, minute: 0));
    expect(repo.alarms.map((a) => a.id).toSet().length, 2);
  });

  test('setEnabled and remove', () async {
    await repo.upsert(Alarm(id: 1, hour: 7, minute: 0));
    await repo.setEnabled(1, false);
    expect(repo.byId(1)!.enabled, false);
    await repo.remove(1);
    expect(repo.alarms, isEmpty);
  });

  test('alarms are sorted by time of day', () async {
    await repo.upsert(const Alarm(id: 1, hour: 9, minute: 0));
    await repo.upsert(const Alarm(id: 2, hour: 6, minute: 0));
    expect(repo.alarms.map((a) => a.id), [2, 1]);
  });

  test('nextAlarm ignores disabled alarms and picks the earliest', () async {
    await repo.upsert(const Alarm(id: 1, hour: 8, minute: 0));
    await repo.upsert(const Alarm(id: 2, hour: 7, minute: 0, enabled: false));
    await repo.upsert(const Alarm(id: 3, hour: 9, minute: 0));
    final n = repo.nextAlarm(DateTime(2026, 12, 12, 6));
    expect(n!.alarm.id, 1);
    expect(n.at, DateTime(2026, 12, 12, 8));
  });

  test('nextAlarm is null without enabled alarms', () async {
    await repo.upsert(const Alarm(id: 1, hour: 8, minute: 0, enabled: false));
    expect(repo.nextAlarm(DateTime(2026, 12, 12)), isNull);
  });

  test('bedtime alarm is hidden from the list but counts for next alarm', () async {
    await repo.upsert(const Alarm(
        id: AppConstants.bedtimeAlarmId, hour: 7, minute: 0, isBedtime: true));
    expect(repo.alarms, isEmpty);
    expect(repo.nextAlarm(DateTime(2026, 12, 12, 6))!.alarm.isBedtime, true);
    expect(repo.nextId(), 1);
  });

  test('json round trip keeps every field', () {
    const a = Alarm(
      id: 4, hour: 5, minute: 9, label: 'x', repeatDays: {2, 4}, enabled: false,
      mode: DismissMode.text, soundUri: 'content://a/b', vibrate: false,
      gradualVolume: false, snoozeMinutes: 20,
    );
    final b = Alarm.fromJson(Map<String, dynamic>.from(a.toJson()));
    expect(b.toJson(), a.toJson());
  });

  test('only three dismissal modes exist', () {
    expect(DismissMode.values.map((m) => m.name), ['normal', 'text', 'qr']);
  });
}
