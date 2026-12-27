import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import 'package:stomp_dart_client/stomp_dart_client.dart';
import '../config/app_config.dart';
import '../services/api_service.dart';
import '../storage/session_storage.dart';

const _bg = Color(0xFF07112E), _card = Color(0xFF182342);
const _blue = Color(0xFF2F6BFF), _violet = Color(0xFF8B4DFF);
const _grad = LinearGradient(colors: [Color(0xFF0A9CFF), _violet]);

Future<dynamic> _call(String method, String path) async {
  final token = await const SessionStorage().readToken();
  final req = http.Request(method, Uri.parse('${AppConfig.apiBaseUrl}/api$path'));
  req.headers['Authorization'] = 'Bearer $token';
  final res = await http.Response.fromStream(await req.send());
  if (res.statusCode >= 300) throw Exception('Request failed (${res.statusCode})');
  return res.body.isEmpty ? null : jsonDecode(utf8.decode(res.bodyBytes));
}

String _time(dynamic iso) {
  final t = DateTime.tryParse('${iso ?? ''}');
  if (t == null) return '';
  return '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}';
}

void _toast(BuildContext c, Object e) =>
    ScaffoldMessenger.of(c).showSnackBar(SnackBar(content: Text('$e')));

Widget _avatar(String name) => Container(
      width: 46,
      height: 46,
      alignment: Alignment.center,
      decoration: const BoxDecoration(shape: BoxShape.circle, gradient: _grad),
      child: Text(name.isEmpty ? '?' : name[0].toUpperCase(),
          style: const TextStyle(color: Colors.white, fontSize: 18)),
    );

class ChatsScreen extends StatefulWidget {
  final ApiService api;
  final String currentUserId;
  final Object? ws; // passed by main.dart; this screen opens its own socket
  const ChatsScreen(
      {super.key, required this.api, required this.currentUserId, this.ws});
  @override
  State<ChatsScreen> createState() => _ChatsState();
}

class _ChatsState extends State<ChatsScreen> {
  List _chats = [];
  String _query = '';

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final list = await _call('GET', '/chat/conversations') as List;
      if (mounted) setState(() => _chats = list);
    } catch (e) {
      if (mounted) _toast(context, e);
    }
  }

  Future<void> _open(Map chat) async {
    await Navigator.push(context,
        MaterialPageRoute(builder: (_) => _Room(chat: chat, me: widget.currentUserId)));
    _load();
  }

  Future<String?> _ask(String title) => showDialog<String>(
      context: context,
      builder: (c) => AlertDialog(
            title: Text(title),
            content: TextField(
                autofocus: true, onSubmitted: (v) => Navigator.pop(c, v.trim())),
          ));

  Future<void> _newChat() async {
    final id = await _ask('Friend’s Connect ID, then Enter');
    if (id == null || id.isEmpty) return;
    try {
      final user = await _call('GET', '/connect-id/search/${Uri.encodeComponent(id)}');
      final chat = await _call('POST', '/chat/conversations/${user['userId'] ?? user['id']}');
      if (mounted) _open(chat as Map);
    } catch (e) {
      if (mounted) _toast(context, e);
    }
  }

  Future<void> _myId() async {
    try {
      final res = await _call('GET', '/connect-id/me');
      if (mounted) {
        showDialog(
            context: context,
            builder: (_) => AlertDialog(
                title: const Text('My Connect ID'),
                content: SelectableText('${res['connectId']}')));
      }
    } catch (e) {
      if (mounted) _toast(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final shown = _chats
        .where((c) => '${c['otherUserName'] ?? c['name']}'.toLowerCase().contains(_query))
        .toList();
    return Scaffold(
      backgroundColor: _bg,
      appBar: AppBar(
        backgroundColor: _bg,
        foregroundColor: Colors.white,
        title: const Text('Connectly', style: TextStyle(fontWeight: FontWeight.bold)),
        actions: [
          IconButton(tooltip: 'My Connect ID', icon: const Icon(Icons.qr_code), onPressed: _myId),
          IconButton(tooltip: 'Refresh', icon: const Icon(Icons.refresh), onPressed: _load),
        ],
      ),
      floatingActionButton: FloatingActionButton(
          heroTag: 'connectly-new-chat',
          backgroundColor: _violet,
          onPressed: _newChat,
          child: const Icon(Icons.add_comment, color: Colors.white)),
      body: Column(children: [
        Padding(
          padding: const EdgeInsets.all(12),
          child: TextField(
            style: const TextStyle(color: Colors.white),
            onChanged: (v) => setState(() => _query = v.toLowerCase()),
            decoration: InputDecoration(
                hintText: 'Search chats',
                hintStyle: const TextStyle(color: Colors.white54),
                prefixIcon: const Icon(Icons.search, color: Colors.white54),
                filled: true,
                fillColor: _card,
                border: OutlineInputBorder(
                    borderRadius: BorderRadius.circular(30), borderSide: BorderSide.none)),
          ),
        ),
        Expanded(
          child: shown.isEmpty
              ? const Center(
                  child: Text('Tap + to start a chat', style: TextStyle(color: Colors.white54)))
              : ListView.builder(
                  itemCount: shown.length,
                  itemBuilder: (_, i) {
                    final c = shown[i] as Map;
                    final name = '${c['otherUserName'] ?? c['name'] ?? 'Chat'}';
                    return ListTile(
                      leading: _avatar(name),
                      title: Text(name, style: const TextStyle(color: Colors.white)),
                      subtitle: Text('${c['lastMessage'] ?? 'Say hello'}',
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(color: Colors.white60)),
                      trailing: Text(_time(c['lastMessageAt']),
                          style: const TextStyle(color: Colors.white54, fontSize: 12)),
                      onTap: () => _open(c),
                    );
                  }),
        ),
      ]),
    );
  }
}

class _Room extends StatefulWidget {
  final Map chat;
  final String me;
  const _Room({required this.chat, required this.me});
  @override
  State<_Room> createState() => _RoomState();
}

class _RoomState extends State<_Room> {
  final _input = TextEditingController();
  List _messages = [];
  StompClient? _stomp;
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    _connect();
    _load();
    _timer = Timer.periodic(const Duration(seconds: 3), (_) => _load());
  }

  Future<void> _connect() async {
    final token = await const SessionStorage().readToken();
    if (!mounted) return;
    _stomp = StompClient(
        config: StompConfig(
      url: '${AppConfig.apiBaseUrl.replaceFirst('http', 'ws')}/ws',
      stompConnectHeaders: {'Authorization': 'Bearer $token'},
      onConnect: (_) {},
    ))..activate();
  }

  Future<void> _load() async {
    try {
      final list =
          await _call('GET', '/chat/conversations/${widget.chat['id']}/messages') as List;
      if (mounted) setState(() => _messages = list);
    } catch (e) {
      debugPrint('$e');
    }
  }

  Future<void> _menu(String action) async {
    final path = '/chat/conversations/${widget.chat['id']}';
    try {
      if (action == 'clear') {
        await _call('POST', '$path/clear');
        await _load();
      } else {
        await _call('DELETE', path);
        if (mounted) Navigator.pop(context);
      }
    } catch (e) {
      if (mounted) _toast(context, e);
    }
  }

  void _send() {
    final text = _input.text.trim();
    if (text.isEmpty) return;
    if (_stomp?.connected != true) {
      _toast(context, 'Connecting… try again');
      return;
    }
    _stomp!.send(
        destination: '/app/chat.send',
        body: jsonEncode({'conversationId': widget.chat['id'], 'content': text}));
    _input.clear();
  }

  @override
  void dispose() {
    _timer?.cancel();
    _stomp?.deactivate();
    _input.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final name = '${widget.chat['otherUserName'] ?? widget.chat['name'] ?? 'Chat'}';
    return Scaffold(
      backgroundColor: _bg,
      appBar: AppBar(
          backgroundColor: _card,
          foregroundColor: Colors.white,
          title: Row(children: [_avatar(name), const SizedBox(width: 10), Text(name)]),
          actions: [
            PopupMenuButton<String>(
              icon: const Icon(Icons.more_vert),
              onSelected: _menu,
              itemBuilder: (_) => const [
                PopupMenuItem(
                    value: 'clear',
                    child: ListTile(
                        leading: Icon(Icons.cleaning_services), title: Text('Clear chat'))),
                PopupMenuItem(
                    value: 'delete',
                    child: ListTile(leading: Icon(Icons.delete), title: Text('Delete chat'))),
              ],
            ),
          ]),
      body: Column(children: [
        Expanded(
          child: ListView.builder(
              reverse: true,
              padding: const EdgeInsets.all(12),
              itemCount: _messages.length,
              itemBuilder: (_, i) {
                final m = _messages[_messages.length - 1 - i] as Map;
                final mine = '${m['senderId']}' == widget.me;
                return Align(
                  alignment: mine ? Alignment.centerRight : Alignment.centerLeft,
                  child: Container(
                    constraints: const BoxConstraints(maxWidth: 300),
                    margin: const EdgeInsets.symmetric(vertical: 3),
                    padding: const EdgeInsets.all(10),
                    decoration: BoxDecoration(
                        color: mine ? null : _card,
                        gradient: mine ? const LinearGradient(colors: [_blue, _violet]) : null,
                        borderRadius: BorderRadius.circular(16)),
                    child: Column(crossAxisAlignment: CrossAxisAlignment.end, children: [
                      Text('${m['content'] ?? ''}', style: const TextStyle(color: Colors.white)),
                      Row(mainAxisSize: MainAxisSize.min, children: [
                        Text(_time(m['sentAt']),
                            style: const TextStyle(color: Colors.white70, fontSize: 10)),
                        if (mine)
                          Icon(m['status'] == 'SENT' ? Icons.done : Icons.done_all,
                              size: 14,
                              color: m['status'] == 'READ' ? Colors.cyanAccent : Colors.white70),
                      ]),
                    ]),
                  ),
                );
              }),
        ),
        SafeArea(
          child: Padding(
            padding: const EdgeInsets.all(8),
            child: Row(children: [
              PopupMenuButton<String>(
                tooltip: 'Emoji',
                icon: const Icon(Icons.emoji_emotions_outlined, color: Colors.white70),
                onSelected: (e) => _input.text += e,
                itemBuilder: (_) => [
                  for (final e in ['😀', '😂', '😍', '👍', '🙏', '❤️', '🎉', '😢'])
                    PopupMenuItem(value: e, child: Text(e, style: const TextStyle(fontSize: 22))),
                ],
              ),
              Expanded(
                child: TextField(
                  controller: _input,
                  onSubmitted: (_) => _send(),
                  style: const TextStyle(color: Colors.white),
                  decoration: InputDecoration(
                      hintText: 'Message',
                      hintStyle: const TextStyle(color: Colors.white54),
                      filled: true,
                      fillColor: _card,
                      border: OutlineInputBorder(
                          borderRadius: BorderRadius.circular(30), borderSide: BorderSide.none)),
                ),
              ),
              const SizedBox(width: 6),
              IconButton.filled(
                  style: IconButton.styleFrom(backgroundColor: _violet),
                  onPressed: _send,
                  icon: const Icon(Icons.send, color: Colors.white)),
            ]),
          ),
        ),
      ]),
    );
  }
}