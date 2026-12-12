import 'package:flutter/material.dart';

import '../../features/alarm/presentation/alarm_page.dart';
import '../../features/bedtime/bedtime_page.dart';
import '../../features/settings/settings_page.dart';
import '../../features/stopwatch/stopwatch_page.dart';
import '../../features/timer/timer_page.dart';
import '../app_services.dart';

/// Bottom navigation: Alarm, Timer, Stopwatch. Bedtime and Settings are
/// reachable from the app bar.
class AppShell extends StatefulWidget {
  const AppShell({super.key});

  @override
  State<AppShell> createState() => _AppShellState();
}

class _AppShellState extends State<AppShell> with WidgetsBindingObserver {
  int _index = 0;
  bool _initialised = false;

  static const _titles = ['Alarm', 'Timer', 'Stopwatch'];

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (_initialised) return;
    _initialised = true;
    AppScope.of(context).bridge.getLaunchTab().then((tab) {
      // Native tab ids: 0 alarm, 1 clock (removed), 2 timer, 3 stopwatch.
      final index = switch (tab) { 2 => 1, 3 => 2, _ => 0 };
      if (mounted) setState(() => _index = index);
    });
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state != AppLifecycleState.resumed) return;
    // One-time alarms switch themselves off natively; timers may have finished.
    final s = AppScope.of(context);
    s.alarms.load();
    s.timers.tick();
    s.stopwatch.refresh();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(_titles[_index]),
        actions: [
          IconButton(
            tooltip: 'Bedtime',
            icon: const Icon(Icons.bedtime_outlined),
            onPressed: () => Navigator.of(context).push(
              MaterialPageRoute<void>(builder: (_) => const BedtimePage()),
            ),
          ),
          IconButton(
            tooltip: 'Settings',
            icon: const Icon(Icons.settings_outlined),
            onPressed: () => Navigator.of(context).push(
              MaterialPageRoute<void>(builder: (_) => const SettingsPage()),
            ),
          ),
        ],
      ),
      body: IndexedStack(
        index: _index,
        children: const [AlarmPage(), TimerPage(), StopwatchPage()],
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _index,
        onDestinationSelected: (i) => setState(() => _index = i),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.alarm), label: 'Alarm'),
          NavigationDestination(icon: Icon(Icons.hourglass_empty), label: 'Timer'),
          NavigationDestination(icon: Icon(Icons.timer_outlined), label: 'Stopwatch'),
        ],
      ),
    );
  }
}
