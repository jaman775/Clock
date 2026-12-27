import 'dart:ui' as ui;

import 'package:flutter/widgets.dart';

import 'bn_strings.dart';

/// Lightweight translations: the English text is the key, so a missing translation
/// simply shows English. No generated code, no extra packages and no bundled font
/// (Android already ships a Bengali font), so the APK does not grow.
///
/// To add a language: add a `<code>_strings.dart` map, handle the code in [translate]
/// and list it in `AppLanguages.supported`.
typedef Tr = String Function(String en, [Map<String, Object>? args]);

/// Turns the saved setting ('system', 'en', 'bn') into a concrete language code.
String resolveLanguage(String setting) {
  if (setting == 'bn' || setting == 'en') return setting;
  return ui.PlatformDispatcher.instance.locale.languageCode == 'bn' ? 'bn' : 'en';
}

/// Translates [en] into [code]. `{name}` placeholders are replaced from [args].
String translate(String code, String en, [Map<String, Object>? args]) {
  var s = code == 'bn' ? (bnStrings[en] ?? en) : en;
  if (args != null) {
    args.forEach((k, v) => s = s.replaceAll('{$k}', '$v'));
  }
  return s;
}

/// Provides the active language code to the widget tree.
class AppStrings extends InheritedWidget {
  const AppStrings({super.key, required this.code, required super.child});

  final String code;

  /// 'en' when no [AppStrings] is above [context] (for example in small widget tests).
  static String codeOf(BuildContext context) =>
      context.dependOnInheritedWidgetOfExactType<AppStrings>()?.code ?? 'en';

  @override
  bool updateShouldNotify(AppStrings oldWidget) => code != oldWidget.code;
}

extension AppTr on BuildContext {
  /// Translated text for the current app language.
  String tr(String en, [Map<String, Object>? args]) => translate(AppStrings.codeOf(this), en, args);
}
