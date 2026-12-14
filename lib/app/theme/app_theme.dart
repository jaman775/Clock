import 'package:flutter/material.dart';

/// Material 3 themes. Dark is the default; light is an optional setting.
class AppTheme {
  AppTheme._();

  static const _seed = Color(0xFF8AB4F8);

  static ThemeData dark() {
    final scheme = ColorScheme.fromSeed(seedColor: _seed, brightness: Brightness.dark)
        .copyWith(surface: const Color(0xFF101418));
    return _build(scheme);
  }

  static ThemeData light() =>
      _build(ColorScheme.fromSeed(seedColor: _seed, brightness: Brightness.light));

  static ThemeData _build(ColorScheme scheme) => ThemeData(
        useMaterial3: true,
        colorScheme: scheme,
        scaffoldBackgroundColor: scheme.surface,
        appBarTheme: AppBarTheme(
          backgroundColor: scheme.surface,
          surfaceTintColor: Colors.transparent,
          centerTitle: false,
        ),
        navigationBarTheme: NavigationBarThemeData(
          backgroundColor: scheme.surfaceContainer,
          indicatorColor: scheme.secondaryContainer,
        ),
        cardTheme: CardThemeData(
          color: scheme.surfaceContainer,
          elevation: 0,
          margin: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(24)),
        ),
        pageTransitionsTheme: const PageTransitionsTheme(builders: {
          TargetPlatform.android: PredictiveBackPageTransitionsBuilder(),
        }),
      );
}
