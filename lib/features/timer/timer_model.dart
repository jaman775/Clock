enum TimerStatus { idle, running, paused, finished }

class TimerItem {
  const TimerItem({
    required this.id,
    required this.durationMs,
    this.label = '',
    this.status = TimerStatus.idle,
    int? remainingMs,
    this.endAtMs,
  }) : remainingMs = remainingMs ?? durationMs;

  final int id;
  final int durationMs;
  final String label;
  final TimerStatus status;

  /// Time left when not running (idle / paused / finished).
  final int remainingMs;

  /// Absolute wall-clock end time while running.
  final int? endAtMs;

  Duration get duration => Duration(milliseconds: durationMs);

  Duration remaining(DateTime now) {
    if (status == TimerStatus.running && endAtMs != null) {
      final left = endAtMs! - now.millisecondsSinceEpoch;
      return Duration(milliseconds: left < 0 ? 0 : left);
    }
    return Duration(milliseconds: remainingMs);
  }

  double progress(DateTime now) =>
      durationMs == 0 ? 0 : 1 - remaining(now).inMilliseconds / durationMs;

  TimerItem copyWith({TimerStatus? status, int? remainingMs, int? endAtMs, bool clearEnd = false, String? label}) =>
      TimerItem(
        id: id,
        durationMs: durationMs,
        label: label ?? this.label,
        status: status ?? this.status,
        remainingMs: remainingMs ?? this.remainingMs,
        endAtMs: clearEnd ? null : (endAtMs ?? this.endAtMs),
      );

  Map<String, Object?> toJson() => {
        'id': id,
        'durationMs': durationMs,
        'label': label,
        'status': status.name,
        'remainingMs': remainingMs,
        'endAtMs': endAtMs,
      };

  factory TimerItem.fromJson(Map<String, dynamic> j) => TimerItem(
        id: (j['id'] as num).toInt(),
        durationMs: (j['durationMs'] as num).toInt(),
        label: (j['label'] as String?) ?? '',
        status: TimerStatus.values.firstWhere((s) => s.name == j['status'], orElse: () => TimerStatus.idle),
        remainingMs: (j['remainingMs'] as num?)?.toInt(),
        endAtMs: (j['endAtMs'] as num?)?.toInt(),
      );
}
