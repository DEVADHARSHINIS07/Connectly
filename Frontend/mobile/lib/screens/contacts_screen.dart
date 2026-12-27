import 'package:flutter/material.dart';
import '../models/user.dart';
import '../services/api_service.dart';
import '../widgets/avatar_badge.dart';

class ContactsScreen extends StatefulWidget {
  final ApiService api;
  const ContactsScreen({super.key, required this.api});
  @override
  State<ContactsScreen> createState() => _ContactsScreenState();
}

class _ContactsScreenState extends State<ContactsScreen> {
  final _searchCtrl = TextEditingController();
  UserSearchResult? _result;
  bool _loading = false;
  String? _error;

  @override
  void dispose() { _searchCtrl.dispose(); super.dispose(); }

  Future<void> _search() async {
    final value = _searchCtrl.text.trim();
    if (value.isEmpty) {
      setState(() { _result = null; _error = 'Enter a ConnectID to search.'; });
      return;
    }
    setState(() { _loading = true; _error = null; _result = null; });
    try {
      final result = await widget.api.searchByConnectId(value);
      if (mounted) setState(() => _result = result);
    } catch (e) {
      if (mounted) setState(() => _error = '$e');
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _startChat() async {
    final person = _result;
    if (person == null) return;
    try {
      await widget.api.createConversation(person.id);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('Conversation with ${person.name} is ready. Open the Chats tab.')),
      );
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
    }
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('Find people')),
    body: Padding(
      padding: const EdgeInsets.all(16),
      child: Column(children: [
        TextField(
          controller: _searchCtrl,
          textCapitalization: TextCapitalization.characters,
          textInputAction: TextInputAction.search,
          onSubmitted: (_) => _search(),
          decoration: InputDecoration(
            hintText: 'Search by ConnectID (e.g. CON123456)',
            prefixIcon: const Icon(Icons.search),
            suffixIcon: IconButton(onPressed: _search, icon: const Icon(Icons.arrow_forward)),
            border: OutlineInputBorder(borderRadius: BorderRadius.circular(14)),
          ),
        ),
        const SizedBox(height: 20),
        if (_loading) const CircularProgressIndicator(),
        if (_error != null) Text(_error!, textAlign: TextAlign.center),
        if (_result != null) Card(
          child: ListTile(
            leading: AvatarBadge(name: _result!.name),
            title: Text(_result!.name),
            subtitle: Text(_result!.connectId),
            trailing: FilledButton(onPressed: _startChat, child: const Text('Message')),
          ),
        ),
        const Spacer(),
        const Text('Connectly uses ConnectID to find people. You can start a chat after finding a person.'),
      ]),
    ),
  );
}
