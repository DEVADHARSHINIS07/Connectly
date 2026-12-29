import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../models/user.dart';
import '../services/api_service.dart';
import '../theme/connectly_theme.dart';
import '../widgets/avatar_badge.dart';

class ContactsScreen extends StatefulWidget {
  final ApiService api;
  /// Called after a conversation is created so the shell can open the Chats tab.
  final VoidCallback? onConversationStarted;

  const ContactsScreen({
    super.key,
    required this.api,
    this.onConversationStarted,
  });

  @override
  State<ContactsScreen> createState() => _ContactsScreenState();
}

class _ContactsScreenState extends State<ContactsScreen> {
  final _searchCtrl = TextEditingController();
  UserSearchResult? _result;
  bool _loading = false;
  bool _starting = false;
  String? _error;
  String? _myConnectId;

  @override
  void initState() {
    super.initState();
    _loadMyConnectId();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _loadMyConnectId() async {
    try {
      final id = await widget.api.getMyConnectId();
      if (mounted && id.isNotEmpty) setState(() => _myConnectId = id);
    } catch (_) {}
  }

  Future<void> _search() async {
    final value = _searchCtrl.text.trim();
    if (value.isEmpty) {
      setState(() {
        _result = null;
        _error = 'Enter a Connect ID to search.';
      });
      return;
    }
    if (_myConnectId != null &&
        value.toLowerCase() == _myConnectId!.toLowerCase()) {
      setState(() {
        _result = null;
        _error = 'That’s your own Connectly ID.';
      });
      return;
    }
    setState(() {
      _loading = true;
      _error = null;
      _result = null;
    });
    try {
      final result = await widget.api.searchByConnectId(value);
      if (!mounted) return;
      setState(() => _result = result);
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _error = e.statusCode == 404
            ? 'No user found with that Connect ID.'
            : e.message;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = '$e');
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _startChat() async {
    final person = _result;
    if (person == null || _starting) return;
    setState(() => _starting = true);
    try {
      await widget.api.createConversation(person.id);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('Chat with ${person.name} is ready.')),
      );
      widget.onConversationStarted?.call();
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(e.message)),
      );
    } catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('$e')),
      );
    } finally {
      if (mounted) setState(() => _starting = false);
    }
  }

  Future<void> _copyMyId() async {
    if (_myConnectId == null || _myConnectId!.isEmpty) return;
    await Clipboard.setData(ClipboardData(text: _myConnectId!));
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(content: Text('Your Connectly ID copied')),
    );
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final cs = theme.colorScheme;

    return Scaffold(
      appBar: AppBar(title: const Text('Find people')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(20, 16, 20, 32),
        children: [
          if (_myConnectId != null && _myConnectId!.isNotEmpty) ...[
            Card(
              child: ListTile(
                leading: Icon(Icons.badge_outlined, color: cs.primary),
                title: const Text('Your Connectly ID'),
                subtitle: Text(
                  _myConnectId!,
                  style: theme.textTheme.titleSmall?.copyWith(
                    color: ConnectlyTheme.brandCyan,
                    fontWeight: FontWeight.w700,
                  ),
                ),
                trailing: IconButton(
                  tooltip: 'Copy',
                  onPressed: _copyMyId,
                  icon: const Icon(Icons.copy_rounded, size: 20),
                ),
              ),
            ),
            const SizedBox(height: 20),
          ],
          Text('Search by Connect ID', style: theme.textTheme.titleMedium),
          const SizedBox(height: 6),
          Text(
            'Enter someone’s Connectly ID to find them and start a conversation.',
            style: theme.textTheme.bodySmall,
          ),
          const SizedBox(height: 16),
          TextField(
            controller: _searchCtrl,
            textCapitalization: TextCapitalization.characters,
            textInputAction: TextInputAction.search,
            onSubmitted: (_) => _search(),
            onChanged: (_) => setState(() {}),
            decoration: InputDecoration(
              hintText: 'e.g. CON123456',
              prefixIcon: Icon(
                Icons.search_rounded,
                color: cs.onSurface.withValues(alpha: 0.45),
              ),
              suffixIcon: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  if (_searchCtrl.text.isNotEmpty)
                    IconButton(
                      tooltip: 'Clear',
                      onPressed: () {
                        _searchCtrl.clear();
                        setState(() {
                          _result = null;
                          _error = null;
                        });
                      },
                      icon: const Icon(Icons.close_rounded, size: 20),
                    ),
                  IconButton(
                    onPressed: _loading ? null : _search,
                    icon: _loading
                        ? const SizedBox(
                            width: 20,
                            height: 20,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          )
                        : Icon(Icons.arrow_forward_rounded, color: cs.primary),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 20),
          if (_error != null)
            Container(
              width: double.infinity,
              padding: const EdgeInsets.all(14),
              decoration: BoxDecoration(
                color: cs.error.withValues(alpha: 0.1),
                borderRadius: BorderRadius.circular(14),
              ),
              child: Text(
                _error!,
                textAlign: TextAlign.center,
                style: TextStyle(color: cs.error, fontSize: 14),
              ),
            ),
          if (_result != null)
            Card(
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Row(
                  children: [
                    AvatarBadge(name: _result!.name, radius: 28),
                    const SizedBox(width: 16),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            _result!.name,
                            style: theme.textTheme.titleMedium,
                          ),
                          const SizedBox(height: 2),
                          Text(
                            _result!.connectId,
                            style: theme.textTheme.bodySmall?.copyWith(
                              color: ConnectlyTheme.brandCyan,
                              fontWeight: FontWeight.w600,
                            ),
                          ),
                        ],
                      ),
                    ),
                    FilledButton.icon(
                      onPressed: _starting ? null : _startChat,
                      icon: _starting
                          ? const SizedBox(
                              width: 16,
                              height: 16,
                              child: CircularProgressIndicator(
                                strokeWidth: 2,
                                color: Colors.white,
                              ),
                            )
                          : const Icon(Icons.chat_rounded, size: 18),
                      label: Text(_starting ? 'Starting…' : 'Message'),
                    ),
                  ],
                ),
              ),
            ),
          if (_result == null && _error == null && !_loading) ...[
            const SizedBox(height: 40),
            Center(
              child: Column(
                children: [
                  Icon(
                    Icons.person_search_rounded,
                    size: 56,
                    color: cs.onSurface.withValues(alpha: 0.2),
                  ),
                  const SizedBox(height: 12),
                  Text(
                    'Search for a Connect ID above',
                    style: theme.textTheme.bodySmall,
                  ),
                ],
              ),
            ),
          ],
        ],
      ),
    );
  }
}
