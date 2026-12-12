import 'package:clock_app/features/stopwatch/lap_math.dart';
import 'package:clock_app/features/stopwatch/stopwatch_controller.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  late int t;
  late SharedPreferences prefs;
  StopwatchController make() => StopwatchController(prefs, nowMs: () => t)..load();

  setUp(() async {
    SharedPreferences.setMockInitialValues({});
    prefs = await SharedPreferences.getInstance();
    t = 1000000;
  });

  test('start, pause, resume accumulate correctly', () {
    final sw = make();
    sw.start();
    t += 1500;
    sw.pause();
    t += 10000; // paused time is not counted
    expect(sw.elapsedMs(), 1500);
    sw.start();
    t += 500;
    expect(sw.elapsedMs(), 2000);
  });

  test('laps record totals and splits', () {
    final sw = make();
    sw.start();
    t += 1000;
    sw.lap();
    t += 2500;
    sw.lap();
    final laps = sw.laps;
    expect(laps.map((l) => l.totalMs), [1000, 3500]);
    expect(laps.map((l) => l.splitMs), [1000, 2500]);
  });

  test('lap is ignored while paused; reset clears everything', () {
    final sw = make();
    sw.lap();
    expect(sw.laps, isEmpty);
    sw.start();
    t += 100;
    sw.lap();
    sw.reset();
    expect(sw.elapsedMs(), 0);
    expect(sw.laps, isEmpty);
    expect(sw.running, false);
  });

  test('clearLaps keeps the running time', () {
    final sw = make();
    sw.start();
    t += 100;
    sw.lap();
    sw.clearLaps();
    expect(sw.laps, isEmpty);
    expect(sw.running, true);
  });

  test('keeps counting across a restart (process death)', () {
    final sw = make();
    sw.start();
    t += 4000;
    final restored = make();
    expect(restored.running, true);
    expect(restored.elapsedMs(), 4000);
  });

  test('fastest and slowest laps', () {
    final laps = buildLaps([1000, 3500, 4000, 6000]); // splits 1000, 2500, 500, 2000
    final e = lapExtremes(laps);
    expect(e.fastest, 3);
    expect(e.slowest, 2);
  });

  test('no comparison with fewer than two laps or equal laps', () {
    expect(lapExtremes(buildLaps([1000])).fastest, isNull);
    expect(lapExtremes(buildLaps([1000, 2000])).slowest, isNull);
  });
}
