import 'package:flutter/material.dart';

import '../../app/app_services.dart';
import 'cities.dart';
import 'world_clock_repository.dart';

class AddCityPage extends StatefulWidget {
  const AddCityPage({super.key});

  @override
  State<AddCityPage> createState() => _AddCityPageState();
}

class _AddCityPageState extends State<AddCityPage> {
  String _query = '';

  @override
  Widget build(BuildContext context) {
    final repo = AppScope.of(context).worldClock;
    final results = WorldClockRepository.search(_query);
    return Scaffold(
      appBar: AppBar(
        title: TextField(
          autofocus: true,
          decoration: const InputDecoration(
            hintText: 'Search Dhaka / Bangladesh',
            border: InputBorder.none,
          ),
          onChanged: (v) => setState(() => _query = v),
        ),
      ),
      body: results.isEmpty
          ? const Center(child: Text('Only Bangladesh (Asia/Dhaka) is supported.'))
          : ListView.builder(
              itemCount: results.length,
              itemBuilder: (context, i) {
                final City c = results[i];
                final added = repo.cities.any((e) => e.tzId == c.tzId);
                return ListTile(
                  title: Text(c.name),
                  subtitle: Text(c.tzId),
                  trailing: added ? const Icon(Icons.check) : null,
                  onTap: added
                      ? null
                      : () async {
                          await repo.add(c);
                          if (context.mounted) Navigator.of(context).pop();
                        },
                );
              },
            ),
    );
  }
}
