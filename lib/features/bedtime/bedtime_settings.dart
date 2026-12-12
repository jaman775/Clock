/// Reminder time + weekdays derived from the sleep schedule.
class ReminderSchedule {
  const ReminderSchedule(this.hour, this.minute, this.days);
  final int hour;
  final int minute;
  final Set<int> days;
}

/// Computes when the bedtime reminder fires.
///
/// [wakeDays] are the weekdays on which the user wakes up (ISO, Mon = 1). The
/// reminder happens [leadMinutes] before bedtime on the evening(s) before. If bedtime
/// is later than the wake time of day (e.g. 23:00 -> 07:00) the night starts on the
/// previous calendar day; if the lead time crosses midnight the reminder shifts a
/// further day back.
ReminderSchedule computeReminderSchedule({
  required int bedHour,
  required int bedMinute,
  required int wakeHour,
  required int wakeMinute,
  required int leadMinutes,
  required Set<int> wakeDays,
}) {
  final bed = bedHour * 60 + bedMinute;
  final wake = wakeHour * 60 + wakeMinute;
  final reminderAbs = bed - leadMinutes;
  final shift = (bed >= wake ? 1 : 0) + (reminderAbs < 0 ? 1 : 0);
  final minuteOfDay = reminderAbs % 1440; // Dart % is never negative
  final days = wakeDays.map((d) => ((d - 1 - shift) % 7) + 1).toSet();
  return ReminderSchedule(minuteOfDay ~/ 60, minuteOfDay % 60, days);
}

/// Time asleep between bedtime and wake-up (planned, not measured).
Duration plannedSleep({
  required int bedHour,
  required int bedMinute,
  required int wakeHour,
  required int wakeMinute,
}) {
  final bed = bedHour * 60 + bedMinute;
  final wake = wakeHour * 60 + wakeMinute;
  var diff = wake - bed;
  if (diff <= 0) diff += 1440;
  return Duration(minutes: diff);
}

class BedtimeSettings {
  const BedtimeSettings({
    this.bedHour = 23,
    this.bedMinute = 0,
    this.wakeHour = 7,
    this.wakeMinute = 0,
    this.wakeDays = const {1, 2, 3, 4, 5, 6, 7},
    this.reminderEnabled = false,
    this.reminderLeadMinutes = 30,
    this.wakeAlarmEnabled = false,
    this.gentleWake = true,
  });

  final int bedHour;
  final int bedMinute;
  final int wakeHour;
  final int wakeMinute;
  final Set<int> wakeDays;
  final bool reminderEnabled;
  final int reminderLeadMinutes;
  final bool wakeAlarmEnabled;
  final bool gentleWake;

  BedtimeSettings copyWith({
    int? bedHour,
    int? bedMinute,
    int? wakeHour,
    int? wakeMinute,
    Set<int>? wakeDays,
    bool? reminderEnabled,
    int? reminderLeadMinutes,
    bool? wakeAlarmEnabled,
    bool? gentleWake,
  }) =>
      BedtimeSettings(
        bedHour: bedHour ?? this.bedHour,
        bedMinute: bedMinute ?? this.bedMinute,
        wakeHour: wakeHour ?? this.wakeHour,
        wakeMinute: wakeMinute ?? this.wakeMinute,
        wakeDays: wakeDays ?? this.wakeDays,
        reminderEnabled: reminderEnabled ?? this.reminderEnabled,
        reminderLeadMinutes: reminderLeadMinutes ?? this.reminderLeadMinutes,
        wakeAlarmEnabled: wakeAlarmEnabled ?? this.wakeAlarmEnabled,
        gentleWake: gentleWake ?? this.gentleWake,
      );

  Duration get sleepDuration => plannedSleep(
        bedHour: bedHour,
        bedMinute: bedMinute,
        wakeHour: wakeHour,
        wakeMinute: wakeMinute,
      );

  Map<String, Object?> toJson() => {
        'bedHour': bedHour,
        'bedMinute': bedMinute,
        'wakeHour': wakeHour,
        'wakeMinute': wakeMinute,
        'wakeDays': (wakeDays.toList()..sort()),
        'reminderEnabled': reminderEnabled,
        'reminderLeadMinutes': reminderLeadMinutes,
        'wakeAlarmEnabled': wakeAlarmEnabled,
        'gentleWake': gentleWake,
      };

  factory BedtimeSettings.fromJson(Map<String, dynamic> j) {
    const d = BedtimeSettings();
    return BedtimeSettings(
      bedHour: (j['bedHour'] as num?)?.toInt() ?? d.bedHour,
      bedMinute: (j['bedMinute'] as num?)?.toInt() ?? d.bedMinute,
      wakeHour: (j['wakeHour'] as num?)?.toInt() ?? d.wakeHour,
      wakeMinute: (j['wakeMinute'] as num?)?.toInt() ?? d.wakeMinute,
      wakeDays: ((j['wakeDays'] as List?) ?? d.wakeDays.toList()).map((e) => (e as num).toInt()).toSet(),
      reminderEnabled: (j['reminderEnabled'] as bool?) ?? d.reminderEnabled,
      reminderLeadMinutes: (j['reminderLeadMinutes'] as num?)?.toInt() ?? d.reminderLeadMinutes,
      wakeAlarmEnabled: (j['wakeAlarmEnabled'] as bool?) ?? d.wakeAlarmEnabled,
      gentleWake: (j['gentleWake'] as bool?) ?? d.gentleWake,
    );
  }
}
