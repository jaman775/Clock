import 'package:flutter/material.dart';

import '../core/constants/app_constants.dart';
import '../core/l10n/app_strings.dart';
import '../features/alarm/domain/alarm.dart';
import '../features/alarm/presentation/ring_screen.dart';
import 'app_services.dart';
import 'routing/app_shell.dart';
import 'theme/app_theme.dart';

class ClockApp extends StatelessWidget {
  const ClockApp({super.key});

  @override
  Widget build(BuildContext context) {
    final settings = AppScope.of(context).settings;
    return ListenableBuilder(
      listenable: settings,
      builder: (context, _) => MaterialApp(
        title: AppConstants.appName,
        debugShowCheckedModeBanner: false,
        theme: AppTheme.light(),
        darkTheme: AppTheme.dark(),
        themeMode: settings.themeMode,
        // Framework widgets (dialogs, pickers) stay on their built-in English; the app's own
        // text is translated by AppStrings. This avoids bundling extra locale data.
        supportedLocales: const [Locale('en')],
        builder: (context, child) =>
            AppStrings(code: resolveLanguage(settings.languageCode), child: child!),
        home: const AppShell(),
      ),
    );
  }
}

/// Root of the lock-screen ringing UI (hosted by AlarmActivity).
class RingApp extends StatelessWidget {
  const RingApp({super.key, required this.alarm, required this.startedAt});

  final Alarm alarm;
  final DateTime startedAt;

  @override
  Widget build(BuildContext context) {
    final settings = AppScope.of(context).settings;
    return MaterialApp(
      title: AppConstants.appName,
      debugShowCheckedModeBanner: false,
      theme: AppTheme.dark(),
      darkTheme: AppTheme.dark(),
      themeMode: ThemeMode.dark, // the ringing screen is always dark
      builder: (context, child) =>
          AppStrings(code: resolveLanguage(settings.languageCode), child: child!),
      home: RingScreen(alarm: alarm, startedAt: startedAt, use24h: settings.use24h),
    );
  }
}
