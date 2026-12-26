import 'package:clock_app/core/constants/app_constants.dart';
import 'package:clock_app/features/alarm/data/alarm_repository.dart';
import 'package:clock_app/features/alarm/data/alarm_storage.dart';
import 'package:clock_app/features/bedtime/bedtime_repository.dart';
import 'package:clock_app/features/bedtime/bedtime_settings.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  test('no wake days means no wake-up alarm', () async {
    SharedPreferences.setMockInitialValues({});
    final alarms = AlarmRepository(InMemoryAlarmStorage());
    final bedtime = BedtimeRepository(await SharedPreferences.getInstance(), alarms, null);

    await bedtime.update(const BedtimeSettings(wakeAlarmEnabled: true));
    expect(alarms.byId(AppConstants.bedtimeAlarmId), isNotNull);

    await bedtime.update(const BedtimeSettings(wakeAlarmEnabled: true, wakeDays: {}));
    expect(alarms.byId(AppConstants.bedtimeAlarmId), isNull);
  });
}
