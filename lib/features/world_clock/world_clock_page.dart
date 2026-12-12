import 'package:flutter/material.dart';

import '../../app/app_services.dart';
import '../../core/utilities/time_format.dart';
import 'add_city_page.dart';
import 'world_clock_repository.dart';

class ClockPage extends StatelessWidget {
  const ClockPage({super.key});

  @override
  Widget build(BuildContext context) {
    final s = AppScope.of(context);
    return Scaffold(
      backgroundColor: Colors.transparent,
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () => Navigator.of(context).push(
          MaterialPageRoute<void>(builder: (_) => const AddCityPage()),
        ),
        icon: const Icon(Icons.add_location_alt_outlined),
        label: const Text('Add Dhaka'),
      ),
      body: StreamBuilder<DateTime>(
        stream: Stream.periodic(const Duration(seconds: 1), (_) => DateTime.now()),
        initialData: DateTime.now(),
        builder: (context, snap) {
          final now = snap.data!;
          return ListenableBuilder(
            listenable: Listenable.merge([s.worldClock, s.settings]),
            builder: (context, _) {
              final use24h = s.settings.use24h;
              final cities = s.worldClock.cities;
              return ListView(
                padding: const EdgeInsets.only(bottom: 96),
                children: [
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: 24),
                    child: Column(children: [
                      Semantics(
                        label: 'Local time ${formatClock(now, use24h: use24h)}',
                        child: Text(formatClock(now, use24h: use24h, seconds: true),
                            style: Theme.of(context).textTheme.displayMedium),
                      ),
                      Text(formatDate(now), style: Theme.of(context).textTheme.titleMedium),
                      Text(now.timeZoneName, style: Theme.of(context).textTheme.bodySmall),
                    ]),
                  ),
                  if (cities.isEmpty)
                    const Padding(
                      padding: EdgeInsets.all(24),
                      child: Center(child: Text('Add Dhaka (Bangladesh, UTC+6) to compare with your local time.')),
                    ),
                  for (final c in cities)
                    Card(
                      child: ListTile(
                        contentPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 6),
                        title: Text(c.name),
                        subtitle: Text(describeOffsetDifference(
                            WorldClockRepository.differenceFromLocal(c, now))),
                        trailing: Row(mainAxisSize: MainAxisSize.min, children: [
                          Text(
                            formatClock(WorldClockRepository.nowIn(c, now), use24h: use24h),
                            style: Theme.of(context).textTheme.headlineSmall,
                          ),
                          IconButton(
                            tooltip: 'Remove ${c.name}',
                            icon: const Icon(Icons.close),
                            onPressed: () => s.worldClock.remove(c),
                          ),
                        ]),
                      ),
                    ),
                ],
              );
            },
          );
        },
      ),
    );
  }
}
