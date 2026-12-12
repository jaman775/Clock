import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'cities.dart';

/// "Same time", "+5 h 30 min", "-8 h" relative to the device's local time.
String describeOffsetDifference(Duration diff) {
  if (diff == Duration.zero) return 'Same time';
  final sign = diff.isNegative ? '-' : '+';
  final total = diff.inMinutes.abs();
  final h = total ~/ 60;
  final m = total % 60;
  final parts = [if (h > 0) '$h h', if (m > 0) '$m min'];
  return '$sign${parts.join(' ')}';
}

/// World clock restricted to Bangladesh (Asia/Dhaka). Dhaka is shown by default.
class WorldClockRepository extends ChangeNotifier {
  WorldClockRepository(this._prefs);

  static const _key = 'world_cities_v1';
  final SharedPreferences _prefs;
  List<City> _cities = [dhaka];

  List<City> get cities => List.unmodifiable(_cities);

  void load() {
    final stored = _prefs.getStringList(_key);
    if (stored == null) return; // first run: default to Dhaka
    _cities = stored
        .map(City.fromStorageKey)
        .whereType<City>()
        .where((c) => c.tzId == dhaka.tzId)
        .toList();
  }

  Future<void> add(City city) async {
    if (city.tzId != dhaka.tzId || _cities.any((c) => c.tzId == city.tzId)) return;
    _cities.add(city);
    await _save();
  }

  Future<void> remove(City city) async {
    _cities.removeWhere((c) => c.tzId == city.tzId);
    await _save();
  }

  Future<void> _save() async {
    await _prefs.setStringList(_key, _cities.map((c) => c.storageKey).toList());
    notifyListeners();
  }

  /// Current wall-clock time in Dhaka. Fields (hour, minute...) hold Dhaka time.
  static DateTime nowIn(City city, [DateTime? reference]) =>
      (reference ?? DateTime.now()).toUtc().add(dhakaOffset);

  /// Dhaka's offset relative to the device's local time zone.
  static Duration differenceFromLocal(City city, [DateTime? reference]) =>
      dhakaOffset - (reference ?? DateTime.now()).timeZoneOffset;

  /// Matches "Dhaka", "Bangladesh", or the zone id "Asia/Dhaka".
  static List<City> search(String query) {
    final q = query.trim().toLowerCase();
    final hit = q.isEmpty ||
        'dhaka'.contains(q) ||
        'bangladesh'.contains(q) ||
        dhaka.tzId.toLowerCase().contains(q);
    return hit ? const [dhaka] : const [];
  }
}
