
import 'package:flutter/material.dart';
import '../services/api.dart';

/// Call history from GET /api/calls.
/// Placing calls is not implemented here yet.
class CallsScreen extends StatefulWidget {
  final String currentUserId;

  const CallsScreen({
    super.key,
    required this.currentUserId,
  });

  @override
  State<CallsScreen> createState() => _CallsState();
}

class _CallsState extends State<CallsScreen> {
  late Future<List<dynamic>> _data = _load();

  Future<List<dynamic>> _load() async {
    return [
      await api('/api/calls'),
      await api('/api/chat/conversations'),
    ];
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final cs = theme.colorScheme;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Calls'),
        actions: [
          IconButton(
            tooltip: 'Refresh',
            icon: const Icon(Icons.refresh),
            onPressed: () {
              setState(() {
                _data = _load();
              });
            },
          ),
        ],
      ),
      body: FutureBuilder<List<dynamic>>(
        future: _data,
        builder: (context, snap) {
          if (snap.hasError) {
            return const Center(
              child: Text('Could not load calls. Tap refresh.'),
            );
          }

          if (!snap.hasData) {
            return const Center(
              child: CircularProgressIndicator(),
            );
          }

          final calls = snap.data![0] as List;
          final conversations = snap.data![1] as List;

          final names = <String, String>{
            for (final c in conversations)
              '${c['otherUserId']}': '${c['otherUserName']}',
          };

          if (calls.isEmpty) {
            return const Center(
              child: Text('No calls yet'),
            );
          }

          return ListView.separated(
            itemCount: calls.length,
            separatorBuilder: (_, __) => Divider(
              height: 1,
              color: cs.outlineVariant.withValues(alpha: 0.5),
            ),
            itemBuilder: (_, i) {
              final call = calls[i] as Map;

              final outgoing =
                  '${call['callerId']}' == widget.currentUserId;

              final otherId = outgoing
                  ? '${call['calleeId']}'
                  : '${call['callerId']}';

              final otherName = names[otherId] ?? 'Connectly User';

              final video =
                  '${call['callType']}'.toUpperCase() == 'VIDEO';

              final status =
                  '${call['status'] ?? 'Call'}';

              return ListTile(
                leading: CircleAvatar(
                  child: Icon(
                    video ? Icons.videocam_rounded : Icons.call_rounded,
                  ),
                ),
                title: Text(
                  otherName,
                  style: theme.textTheme.titleSmall?.copyWith(
                    fontWeight: FontWeight.w600,
                  ),
                ),
                subtitle: Text(
                  '${outgoing ? 'Outgoing' : 'Incoming'} · $status',
                ),
                trailing: Icon(
                  outgoing
                      ? Icons.call_made_rounded
                      : Icons.call_received_rounded,
                  color: outgoing ? cs.primary : Colors.green,
                ),
              );
            },
          );
        },
      ),
    );
  }
}
