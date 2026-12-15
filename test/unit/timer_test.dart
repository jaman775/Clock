import 'package:clock_app/features/timer/timer_model.dart';
import 'package:clock_app/features/timer/timer_repository.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

class FakeScheduler implements TimerScheduler {
  final scheduled = <int, DateTime>{};
  final cancelled = <int>[];
  @override
  Future<void> schedule(int id, DateTime endAt, String label) async => scheduled[id] = endAt;
  @override
  Future<void> cancel(int id) async {
    scheduled.remove(id);
    cancelled.add(id);
  }
}

void main() {
  late DateTime now;
  late FakeScheduler scheduler;
  late SharedPreferences prefs;

  TimerRepository make() => TimerRepository(prefs, scheduler, clock: () => now)..load();

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    prefs = await SharedPreferences.getInstance();
    scheduler = FakeScheduler();
    now = DateTime(2026, 12, 12, 10);
  });

  test('start schedules a native completion at now + duration', () async {
    final repo = make();
    final t = await repo.add(const Duration(minutes: 5));
    expect(t.status, TimerStatus.running);
    expect(scheduler.scheduled[t.id], now.add(const Duration(minutes: 5)));
  });

  test('remaining counts down', () async {
    final repo = make();
    final t = await repo.add(const Duration(minutes: 5));
    now = now.add(const Duration(minutes: 2));
    expect(repo.byId(t.id)!.remaining(now), const Duration(minutes: 3));
  });

  test('pause keeps remaining time and cancels the notification', () async {
    final repo = make();
    final t = await repo.add(const Duration(minutes: 5));
    now = now.add(const Duration(minutes: 1));
    await repo.pause(t.id);
    now = now.add(const Duration(minutes: 10));
    final p = repo.byId(t.id)!;
    expect(p.status, TimerStatus.paused);
    expect(p.remaining(now), const Duration(minutes: 4));
    expect(scheduler.scheduled, isEmpty);
  });

  test('resume reschedules with the remaining time', () async {
    final repo = make();
    final t = await repo.add(const Duration(minutes: 5));
    now = now.add(const Duration(minutes: 1));
    await repo.pause(t.id);
    await repo.start(t.id);
    expect(scheduler.scheduled[t.id], now.add(const Duration(minutes: 4)));
  });

  test('tick finishes an expired timer', () async {
    final repo = make();
    final t = await repo.add(const Duration(seconds: 30));
    now = now.add(const Duration(seconds: 31));
    expect(repo.tick(), true);
    expect(repo.byId(t.id)!.status, TimerStatus.finished);
    expect(repo.byId(t.id)!.remaining(now), Duration.zero);
  });

  test('reset restores the full duration; remove deletes', () async {
    final repo = make();
    final t = await repo.add(const Duration(minutes: 1));
    now = now.add(const Duration(seconds: 20));
    await repo.reset(t.id);
    expect(repo.byId(t.id)!.status, TimerStatus.idle);
    expect(repo.byId(t.id)!.remaining(now), const Duration(minutes: 1));
    await repo.remove(t.id);
    expect(repo.timers, isEmpty);
    expect(scheduler.cancelled, contains(t.id));
  });

  test('multiple independent timers', () async {
    final repo = make();
    final a = await repo.add(const Duration(minutes: 1));
    final b = await repo.add(const Duration(minutes: 2));
    expect(a.id, isNot(b.id));
    await repo.pause(a.id);
    expect(repo.byId(b.id)!.status, TimerStatus.running);
  });

  test('state persists and a timer that expired while closed is finished', () async {
    final repo = make();
    final t = await repo.add(const Duration(minutes: 1));
    now = now.add(const Duration(minutes: 5));
    final fresh = make();
    expect(fresh.byId(t.id)!.status, TimerStatus.finished);
  });
}
