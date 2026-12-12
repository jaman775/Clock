import '../../../core/constants/app_constants.dart';

/// Rules for the emergency recovery path of challenge alarms.
///
/// It is intentionally not instant: it only appears after the alarm has been ringing
/// for [AppConstants.emergencyAfter] and then has to be held for
/// [AppConstants.emergencyHold]. That keeps the challenge meaningful while making
/// sure a broken camera or lost QR code can never trap the user.
class EmergencyGate {
  const EmergencyGate._();

  static bool isAvailable(Duration ringing) => ringing >= AppConstants.emergencyAfter;

  static Duration untilAvailable(Duration ringing) {
    final left = AppConstants.emergencyAfter - ringing;
    return left.isNegative ? Duration.zero : left;
  }
}
