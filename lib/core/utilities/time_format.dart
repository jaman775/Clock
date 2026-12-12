const List<String> weekdayShort = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
const List<String> weekdayLong = [
  'Monday',
  'Tuesday',
  'Wednesday',
  'Thursday',
  'Friday',
  'Saturday',
  'Sunday',
];
const List<String> monthShort = [
  'Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun',
  'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec',
];

String two(int v) => v.toString().padLeft(2, '0');

String formatClock(DateTime t, {required bool use24h, bool seconds = false}) {
  final s = seconds ? ':${two(t.second)}' : '';
  if (use24h) return '${two(t.hour)}:${two(t.minute)}$s';
  final h = t.hour % 12 == 0 ? 12 : t.hour % 12;
  return '$h:${two(t.minute)}$s ${t.hour < 12 ? 'AM' : 'PM'}';
}

String formatHm(int hour, int minute, {required bool use24h}) =>
    formatClock(DateTime(2000, 1, 1, hour, minute), use24h: use24h);

String formatDate(DateTime t) =>
    '${weekdayLong[t.weekday - 1]}, ${monthShort[t.month - 1]} ${t.day}';

/// Countdown display; rounds up so 0:00 is only shown when finished.
String formatTimerDuration(Duration d) {
  final secs = (d.inMilliseconds + 999) ~/ 1000;
  final h = secs ~/ 3600;
  final m = (secs % 3600) ~/ 60;
  final s = secs % 60;
  return h > 0 ? '$h:${two(m)}:${two(s)}' : '${two(m)}:${two(s)}';
}

/// Stopwatch display with hundredths: mm:ss.cc or h:mm:ss.cc.
String formatStopwatch(int ms) {
  final h = ms ~/ 3600000;
  final m = (ms % 3600000) ~/ 60000;
  final s = (ms % 60000) ~/ 1000;
  final cs = (ms % 1000) ~/ 10;
  final base = '${two(m)}:${two(s)}.${two(cs)}';
  return h > 0 ? '$h:$base' : base;
}

/// "3 h 20 min", "45 min", "less than a minute".
String describeDuration(Duration d) {
  final totalMin = (d.inSeconds + 59) ~/ 60;
  if (totalMin <= 0) return 'less than a minute';
  final h = totalMin ~/ 60;
  final m = totalMin % 60;
  if (h == 0) return '$m min';
  if (m == 0) return '$h h';
  return '$h h $m min';
}

/// Summary of repeat days (ISO weekdays, Monday = 1).
String daysSummary(Set<int> days) {
  if (days.isEmpty) return 'Once';
  if (days.length == 7) return 'Every day';
  final sorted = days.toList()..sort();
  if (sorted.join() == '12345') return 'Weekdays';
  if (sorted.join() == '67') return 'Weekends';
  return sorted.map((d) => weekdayShort[d - 1]).join(', ');
}
