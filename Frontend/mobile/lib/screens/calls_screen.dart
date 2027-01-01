import 'package:flutter/material.dart';
import '../services/api.dart';

/// Call history from GET /api/calls. Placing calls is a later step.
class CallsScreen extends StatefulWidget {
  final String currentUserId;
  const CallsScreen({super.key, required this.currentUserId});
  @override
  State<CallsScreen> createState() => _CallsState();
}

class _CallsState extends State<CallsScreen> {
  late Future<List<dynamic>> _data = _load();

  Future<List<dynamic>> _load() async =>
      [await api('/api/calls'), await api('/api/chat/conversations')];

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('Calls'), actions: [
          IconButton(
              tooltip: 'Refresh',
              icon: const Icon(Icons.refresh),
              onPressed: () => setState(() {
                    _data = _load();
                  })),
        ]),
        body: FutureBuilder<List<dynamic>>(
          future: _data,
          builder: (context, snap) {
            if (snap.hasError)
              return const Center(
                  child: Text('Could not load calls. Tap refresh.'));
            if (!snap.hasData)
              return const Center(child: CircularProgressIndicator());
            final calls = snap.data![0] as List;
            final names = {
              for (final c in snap.data![1] as List)
                '${c['otherUserId']}': '${c['otherUserName']}'
            };
            if (calls.isEmpty) return const Center(child: Text('No calls yet'));
            return ListView.builder(
              itemCount: calls.length,
              itemBuilder: (_, i) {
                final call = calls[i] as Map;
                final outgoing = '${call['callerId']}' == widget.currentUserId;
                final other =
                    '${outgoing ? call['calleeId'] : call['callerId']}';
                final video = '${call['callType']}'.toUpperCase() == 'VIDEO';
                return ListTile(
                  leading: CircleAvatar(
                      child: Icon(video ? Icons.videocam : Icons.call)),
                  title: Text(names[other] ?? 'Connectly user'),
                  subtitle: Text(
                    '${outgoing ? 'Outgoing' : 'Incoming'} · ${call['status']} · '
                    '${'${call['startedAt']}'.split('.').first.replaceFirst('T', ' ')}',
                  ),
                );
              },
            );
          },
        ),
      );
}
