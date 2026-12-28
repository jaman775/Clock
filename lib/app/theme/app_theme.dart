import 'package:flutter/material.dart';

/// Material 3 themes. Dark is the default; light is an optional setting.
class AppTheme {
  AppTheme._();

  // Google Pixel Clock look: soft blue tones, pill indicators, large rounded cards.
  static const _seed = Color(0xFF8AB4F8);

  static ThemeData dark() => _build(ColorScheme.fromSeed(seedColor: _seed, brightness: Brightness.dark));

  static ThemeData light() => _build(ColorScheme.fromSeed(seedColor: _seed, brightness: Brightness.light));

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
          indicatorShape: const StadiumBorder(),
        ),
        floatingActionButtonTheme: FloatingActionButtonThemeData(
          backgroundColor: scheme.primaryContainer,
          foregroundColor: scheme.onPrimaryContainer,
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(28)),
        ),
        switchTheme: SwitchThemeData(
          thumbIcon: WidgetStateProperty.resolveWith((states) =>
              states.contains(WidgetState.selected) ? const Icon(Icons.check) : null),
        ),
        cardTheme: CardThemeData(
          color: scheme.surfaceContainerHigh,
          elevation: 0,
          margin: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(28)),
        ),
        pageTransitionsTheme: const PageTransitionsTheme(builders: {
          TargetPlatform.android: PredictiveBackPageTransitionsBuilder(),
        }),
      );
}
