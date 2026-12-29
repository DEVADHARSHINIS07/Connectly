import 'dart:async';
import 'package:flutter/material.dart';
import '../../services/api.dart';
import '../../services/e2ee.dart';
import 'chat.dart';

class ChatsScreen extends StatefulWidget {
  final Map<String, dynamic> me;
  const ChatsScreen({super.key, required this.me});
  @override
  State<ChatsScreen> createState() => _ChatsState();
}

class _ChatsState extends State<ChatsScreen> {
  final connectId = TextEditingController();
  List chats = [];
  Timer? timer;

  void show(Object e) {
    if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
  }

  Future<void> load() async {
    final list = await api('/api/chat/conversations') as List;
    for (final c in list) {
      c['preview'] = await decrypt(c['id'], c['lastMessage']);
    }
    if (mounted) setState(() => chats = list);
  }

  @override
  void initState() {
    super.initState();
    load().catchError(show);
    timer = Timer.periodic(const Duration(seconds: 5), (_) => load().catchError((_) {}));
  }

  @override
  void dispose() {
    timer?.cancel();
    super.dispose();
  }

  void open(Map chat) => Navigator.push(context, MaterialPageRoute(builder: (_) => ChatScreen(me: widget.me, chat: chat)));

  Future<void> start() async {
    try {
      final user = await api('/api/connect-id/search/${Uri.encodeComponent(connectId.text.trim())}');
      open(await api('/api/chat/conversations/${user['id']}', method: 'POST'));
    } catch (e) {
      show(e);
    }
  }

  Future<void> logout() async {
    final navigator = Navigator.of(context);
    try {
      await api('/api/account/logout', method: 'POST');
      token = '';
      await storage.delete(key: 'session');
      navigator.pop();
    } catch (e) {
      show(e);
    }
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('Chats'), automaticallyImplyLeading: false, actions: [
          IconButton(onPressed: logout, tooltip: 'Log out', icon: const Icon(Icons.logout)),
        ]),
        body: Column(children: [
          Padding(
            padding: const EdgeInsets.all(12),
            child: TextField(
              controller: connectId,
              decoration: InputDecoration(
                labelText: "Friend's Connect ID",
                helperText: 'Yours: ${widget.me['connectId']}',
                suffixIcon: IconButton(onPressed: start, icon: const Icon(Icons.person_add_alt)),
              ),
            ),
          ),
          Expanded(
            child: chats.isEmpty
                ? const Center(child: Text("No chats yet. Add a friend's Connect ID to start."))
                : ListView(children: [
                    for (final c in chats)
                      ListTile(
                        leading: CircleAvatar(child: Text('${c['otherUserName']}'.characters.first)),
                        title: Text('${c['otherUserName']}'),
                        subtitle: Text('${c['preview']}', maxLines: 1, overflow: TextOverflow.ellipsis),
                        onTap: () => open(c),
                      ),
                  ]),
          ),
        ]),
      );
}
