import 'package:clock_app/core/l10n/app_strings.dart';
import 'package:clock_app/core/l10n/bn_strings.dart';
import 'package:clock_app/core/utilities/time_format.dart';
import 'package:flutter_test/flutter_test.dart';

Set<String> _placeholders(String s) => RegExp(r'\{[a-z]+\}').allMatches(s).map((m) => m.group(0)!).toSet();

void main() {
  test('English is the default and passes text through', () {
    expect(translate('en', 'Add alarm'), 'Add alarm');
    expect(translate('en', 'Snooze {n} min', {'n': 5}), 'Snooze 5 min');
  });

  test('Bengali translates known text and falls back to English for unknown text', () {
    expect(translate('bn', 'Timer'), 'টাইমার');
    expect(translate('bn', 'Snooze {n} min', {'n': 5}), '5 মিনিট স্নুজ');
    expect(translate('bn', 'Some text nobody translated'), 'Some text nobody translated');
  });

  test('every Bengali translation keeps the placeholders of its key', () {
    for (final e in bnStrings.entries) {
      expect(e.value.trim(), isNotEmpty, reason: e.key);
      expect(_placeholders(e.value), _placeholders(e.key), reason: e.key);
    }
  });

  test('resolveLanguage keeps an explicit choice', () {
    expect(resolveLanguage('bn'), 'bn');
    expect(resolveLanguage('en'), 'en');
  });

  test('dates, durations and repeat days can be localized', () {
    String bn(String en, [Map<String, Object>? a]) => translate('bn', en, a);
    expect(daysSummary({1, 2, 3, 4, 5}, tr: bn), 'কর্মদিবস');
    expect(daysSummary({1, 3}, tr: bn), 'সোম, বুধ');
    expect(describeDuration(const Duration(hours: 3, minutes: 20), tr: bn), '3 ঘণ্টা 20 মিনিট');
    expect(formatDate(DateTime(2026, 12, 14), tr: bn), 'সোমবার, ডিসেম্বর 14');
  });

  test('English formatting is unchanged', () {
    expect(describeDuration(const Duration(hours: 3, minutes: 20)), '3 h 20 min');
    expect(describeDuration(Duration.zero), 'less than a minute');
    expect(formatDate(DateTime(2026, 12, 14)), 'Monday, Dec 14');
  });
}
