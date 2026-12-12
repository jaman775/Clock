import 'alarm_schedule.dart';

/// How an alarm is stopped. Exactly three modes exist by design.
enum DismissMode {
  normal('Normal'),
  text('Typing'),
  qr('QR code');

  const DismissMode(this.label);
  final String label;
}

class Alarm {
  const Alarm({
    required this.id,
    required this.hour,
    required this.minute,
    this.label = '',
    this.repeatDays = const {},
    this.enabled = true,
    this.mode = DismissMode.normal,
    this.soundUri,
    this.vibrate = true,
    this.gradualVolume = true,
    this.snoozeMinutes = 10,
    this.isBedtime = false,
  });

  final int id;
  final int hour;
  final int minute;
  final String label;

  /// ISO weekdays (Mon = 1 .. Sun = 7). Empty = one-time alarm.
  final Set<int> repeatDays;
  final bool enabled;
  final DismissMode mode;

  /// Content URI of the chosen ringtone; null = default from settings.
  final String? soundUri;
  final bool vibrate;
  final bool gradualVolume;
  final int snoozeMinutes;

  /// True for the wake-up alarm owned by the Bedtime feature.
  final bool isBedtime;

  bool get isOneTime => repeatDays.isEmpty;

  DateTime? nextTrigger(DateTime from) => computeNextTrigger(
        hour: hour,
        minute: minute,
        repeatDays: repeatDays,
        from: from,
      );

  Alarm copyWith({
    int? hour,
    int? minute,
    String? label,
    Set<int>? repeatDays,
    bool? enabled,
    DismissMode? mode,
    String? soundUri,
    bool clearSound = false,
    bool? vibrate,
    bool? gradualVolume,
    int? snoozeMinutes,
  }) =>
      Alarm(
        id: id,
        hour: hour ?? this.hour,
        minute: minute ?? this.minute,
        label: label ?? this.label,
        repeatDays: repeatDays ?? this.repeatDays,
        enabled: enabled ?? this.enabled,
        mode: mode ?? this.mode,
        soundUri: clearSound ? null : (soundUri ?? this.soundUri),
        vibrate: vibrate ?? this.vibrate,
        gradualVolume: gradualVolume ?? this.gradualVolume,
        snoozeMinutes: snoozeMinutes ?? this.snoozeMinutes,
        isBedtime: isBedtime,
      );

  Map<String, Object?> toJson() => {
        'id': id,
        'hour': hour,
        'minute': minute,
        'label': label,
        'days': (repeatDays.toList()..sort()),
        'enabled': enabled,
        'mode': mode.name,
        'sound': soundUri,
        'vibrate': vibrate,
        'gradualVolume': gradualVolume,
        'snoozeMinutes': snoozeMinutes,
        'isBedtime': isBedtime,
      };

  factory Alarm.fromJson(Map<String, dynamic> j) => Alarm(
        id: (j['id'] as num).toInt(),
        hour: (j['hour'] as num).toInt(),
        minute: (j['minute'] as num).toInt(),
        label: (j['label'] as String?) ?? '',
        repeatDays: ((j['days'] as List?) ?? const []).map((e) => (e as num).toInt()).toSet(),
        enabled: (j['enabled'] as bool?) ?? true,
        mode: DismissMode.values.firstWhere(
          (m) => m.name == j['mode'],
          orElse: () => DismissMode.normal,
        ),
        soundUri: (j['sound'] as String?)?.isEmpty ?? true ? null : j['sound'] as String,
        vibrate: (j['vibrate'] as bool?) ?? true,
        gradualVolume: (j['gradualVolume'] as bool?) ?? true,
        snoozeMinutes: (j['snoozeMinutes'] as num?)?.toInt() ?? 10,
        isBedtime: (j['isBedtime'] as bool?) ?? false,
      );
}
