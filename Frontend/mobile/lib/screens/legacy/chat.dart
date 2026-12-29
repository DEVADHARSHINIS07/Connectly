import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:stomp_dart_client/stomp_dart_client.dart';
import '../../config/app_config.dart';
import '../../services/api.dart';
import '../../services/e2ee.dart';

class ChatScreen extends StatefulWidget {
  final Map me, chat;
  const ChatScreen({super.key, required this.me, required this.chat});
  @override
  State<ChatScreen> createState() => _ChatState();
}

class _ChatState extends State<ChatScreen> {
  final input = TextEditingController();
  late final StompClient stomp;
  List messages = [];
  bool typing = false;
  int get id => widget.chat['id'];

  void show(Object e) {
    if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
  }

  void send(String destination, Map body) {
    if (stomp.connected) stomp.send(destination: destination, body: jsonEncode(body));
  }

  Future<void> load() async {
    final page = await api('/api/chat/conversations/$id/messages/page?page=0&size=50');
    final list = page['content'] as List;
    for (final m in list) {
      m['content'] = await decrypt(id, m['content']);
    }
    if (!mounted) return;
    setState(() => messages = list);
    send('/app/chat.read', {'conversationId': id});
  }

  @override
  void initState() {
    super.initState();
    stomp = StompClient(
      config: StompConfig(
        url: AppConfig.wsBaseUrl,
        stompConnectHeaders: {'Authorization': 'Bearer $token'},
        onConnect: (_) {
          for (final d in ['/topic/conversations/$id', '/user/queue/message-status', '/user/queue/message-actions']) {
            stomp.subscribe(destination: d, callback: (_) => load().catchError(show));
          }
          stomp.subscribe(destination: '/user/queue/typing', callback: (f) {
            final e = jsonDecode(f.body!);
            if (mounted && e['conversationId'] == id) setState(() => typing = e['typing'] == true);
          });
          stomp.subscribe(destination: '/user/queue/errors', callback: (f) => show(jsonDecode(f.body!)['error']));
          load().catchError(show);
        },
      ),
    )..activate();
  }

  @override
  void dispose() {
    stomp.deactivate();
    super.dispose();
  }

  Future<void> submit() async {
    final text = input.text.trim();
    if (text.isEmpty) return;
    try {
      if (!stomp.connected) throw Exception('Not connected yet. Try again.');
      send('/app/chat.send', {'conversationId': id, 'content': await encrypt(id, widget.chat['otherUserId'], text)});
      input.clear();
      send('/app/chat.typing', {'conversationId': id, 'typing': false});
    } catch (e) {
      show(e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(title: Text(typing ? '${widget.chat['otherUserName']} is typing…' : '${widget.chat['otherUserName']}')),
      body: SafeArea(
        child: Column(children: [
          Expanded(
            child: ListView.builder(
              reverse: true,
              itemCount: messages.length,
              itemBuilder: (_, i) {
                final m = messages[i];
                final own = m['senderId'] == widget.me['userId'];
                return Align(
                  alignment: own ? Alignment.centerRight : Alignment.centerLeft,
                  child: Container(
                    constraints: const BoxConstraints(maxWidth: 300),
                    margin: const EdgeInsets.symmetric(horizontal: 12, vertical: 3),
                    padding: const EdgeInsets.all(12),
                    decoration: BoxDecoration(color: own ? scheme.primaryContainer : scheme.surfaceContainerHighest, borderRadius: BorderRadius.circular(18)),
                    child: Column(crossAxisAlignment: CrossAxisAlignment.end, children: [
                      Text('${m['content']}'),
                      if (own) Text('${m['status']}'.toLowerCase(), style: const TextStyle(fontSize: 10)),
                    ]),
                  ),
                );
              },
            ),
          ),
          Padding(
            padding: const EdgeInsets.all(8),
            child: TextField(
              controller: input,
              onChanged: (v) => send('/app/chat.typing', {'conversationId': id, 'typing': v.isNotEmpty}),
              onSubmitted: (_) => submit(),
              decoration: InputDecoration(hintText: 'Message', suffixIcon: IconButton(onPressed: submit, icon: const Icon(Icons.send))),
            ),
          ),
        ]),
      ),
    );
  }
}
