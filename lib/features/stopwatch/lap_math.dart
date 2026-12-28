class Lap {
  const Lap({required this.number, required this.totalMs, required this.splitMs});
  final int number;
  final int totalMs;
  final int splitMs;
}

/// Converts cumulative lap totals to laps with per-lap split times.
List<Lap> buildLaps(List<int> totals) {
  final laps = <Lap>[];
  var previous = 0;
  for (var i = 0; i < totals.length; i++) {
    laps.add(Lap(number: i + 1, totalMs: totals[i], splitMs: totals[i] - previous));
    previous = totals[i];
  }
  return laps;
}

/// Lap numbers of the fastest and slowest split; null with fewer than 2 laps or all equal.
({int? fastest, int? slowest}) lapExtremes(List<Lap> laps) {
  if (laps.length < 2) return (fastest: null, slowest: null);
  var fast = laps.first;
  var slow = laps.first;
  for (final l in laps) {
    if (l.splitMs < fast.splitMs) fast = l;
    if (l.splitMs > slow.splitMs) slow = l;
  }
  if (fast.splitMs == slow.splitMs) return (fastest: null, slowest: null);
  return (fastest: fast.number, slowest: slow.number);
}
