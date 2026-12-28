/// Next time an alarm rings strictly after [from], or null.
///
/// [repeatDays] holds ISO weekdays (Monday = 1 ... Sunday = 7); empty means a
/// one-time alarm. Mirrors `NextTrigger.kt`, which does the same on the native side.
DateTime? computeNextTrigger({
  required int hour,
  required int minute,
  required Set<int> repeatDays,
  required DateTime from,
}) {
  for (var offset = 0; offset <= 7; offset++) {
    final candidate = DateTime(from.year, from.month, from.day + offset, hour, minute);
    if (!candidate.isAfter(from)) continue;
    if (repeatDays.isEmpty || repeatDays.contains(candidate.weekday)) return candidate;
  }
  return null;
}
