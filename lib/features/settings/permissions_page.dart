import 'package:flutter/material.dart';

import '../../app/app_services.dart';
import '../../core/l10n/app_strings.dart';
import '../../core/platform/native_bridge.dart';

/// Shows what Android currently allows and links to the right system screen.
class PermissionsPage extends StatefulWidget {
  const PermissionsPage({super.key});

  @override
  State<PermissionsPage> createState() => _PermissionsPageState();
}

class _PermissionsPageState extends State<PermissionsPage> with WidgetsBindingObserver {
  AppPermissions? _status;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refresh();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _refresh();
  }

  Future<void> _refresh() async {
    final p = await AppScope.of(context).bridge.permissionStatus();
    if (mounted) setState(() => _status = p);
  }

  Widget _row(String title, String why, bool? granted, String kind) {
    final bridge = AppScope.of(context).bridge;
    return ListTile(
      leading: Icon(granted == true ? Icons.check_circle : Icons.error_outline,
          color: granted == true ? Colors.green : Theme.of(context).colorScheme.error),
      title: Text(context.tr(title)),
      subtitle: Text(context.tr(why)),
      isThreeLine: true,
      trailing: granted == true
          ? null
          : TextButton(
              onPressed: () async {
                await bridge.requestPermission(kind);
                await _refresh();
              },
              child: Text(context.tr('Allow')),
            ),
      onTap: () => bridge.openSettings(kind),
    );
  }

  @override
  Widget build(BuildContext context) {
    final p = _status;
    return Scaffold(
      appBar: AppBar(title: Text(context.tr('Permissions'))),
      body: ListView(children: [
        _row('Notifications', 'Alarm, timer and bedtime notifications.', p?.notifications, 'notifications'),
        _row('Full-screen alarms',
            'Shows the alarm screen over the lock screen. Can be revoked on Android 14+.',
            p?.fullScreenIntent, 'fullScreenIntent'),
        _row('Exact alarms',
            'Lets timers finish on time. Alarms use the system alarm clock API and do not need this.',
            p?.exactAlarm, 'exactAlarm'),
        _row('Unrestricted battery use',
            'Stops phone makers from putting Clock to sleep. Recommended on Oppo, Realme, Xiaomi, Samsung and similar phones.',
            p?.batteryUnrestricted, 'battery'),
        Padding(
          padding: const EdgeInsets.all(16),
          child: Text(
            context.tr(
              'Camera access is requested only when you scan a QR code. Some phone makers also '
              'have an "auto-start" or "app launch" page in system settings; if alarms are late or '
              'missing after a reboot, allow Clock there too.',
            ),
          ),
        ),
      ]),
    );
  }
}
