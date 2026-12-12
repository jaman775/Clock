class City {
  const City(this.name, this.tzId);
  final String name;
  final String tzId;

  String get storageKey => '$name|$tzId';

  static City? fromStorageKey(String key) {
    final i = key.lastIndexOf('|');
    if (i <= 0) return null;
    return City(key.substring(0, i), key.substring(i + 1));
  }

  @override
  bool operator ==(Object other) => other is City && other.tzId == tzId && other.name == name;
  @override
  int get hashCode => Object.hash(name, tzId);
}

/// The only supported time zone: Bangladesh, Asia/Dhaka (UTC+6, no daylight saving
/// since 2009), so no time-zone database is bundled.
const City dhaka = City('Dhaka', 'Asia/Dhaka');
const Duration dhakaOffset = Duration(hours: 6);

const List<City> curatedCities = [dhaka];
