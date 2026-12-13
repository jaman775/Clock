/// App-wide constants.
class AppConstants {
  AppConstants._();

  static const String appName = 'Clock';
  static const String version = '1.0.0';
  static const String channelName = 'com.clock.android/native';

  /// Reserved id of the alarm that is managed by the Bedtime feature.
  static const int bedtimeAlarmId = 900000000;

  static const List<int> snoozeOptions = [1, 3, 5, 10, 15, 20, 30];
  static const List<int> reminderLeadOptions = [15, 30, 45, 60, 90];
  static const List<Duration> timerPresets = [
    Duration(minutes: 1),
    Duration(minutes: 5),
    Duration(minutes: 10),
    Duration(minutes: 15),
    Duration(minutes: 30),
    Duration(hours: 1),
  ];

  /// Emergency recovery for challenge alarms: it only appears after the alarm
  /// has been ringing this long, and then has to be held down for [emergencyHold].
  static const Duration emergencyAfter = Duration(minutes: 5);
  static const Duration emergencyHold = Duration(seconds: 10);
}
