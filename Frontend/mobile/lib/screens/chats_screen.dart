
import 'dart:async';
import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

import '../config/app_config.dart';
import '../services/api_service.dart';
import '../services/e2ee.dart' as e2ee;
import '../services/ws_service.dart';
import '../storage/session_storage.dart';
import '../theme/connectly_theme.dart';
import '../widgets/avatar_badge.dart';

Future<dynamic> _call(String method, String path) async {
  final token = await const SessionStorage().readToken();

  final req = http.Request(
    method,
    Uri.parse('${AppConfig.apiBaseUrl}/api$path'),
  );

  req.headers['Authorization'] = 'Bearer $token';

  final res = await http.Response.fromStream(await req.send());

  if (res.statusCode >= 300) {
    throw Exception('Request failed (${res.statusCode})');
  }

  return res.body.isEmpty ? null : jsonDecode(utf8.decode(res.bodyBytes));
}

String _time(dynamic iso) {
  final t = DateTime.tryParse('${iso ?? ''}');

  if (t == null) return '';

  return '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}';
}

void _toast(BuildContext c, Object e) {
  ScaffoldMessenger.of(c).showSnackBar(
    SnackBar(content: Text('$e')),
  );
}

class ChatsScreen extends StatefulWidget {
  final ApiService api;
  final String currentUserId;
  final WsService? ws;
  final int refreshToken;

  const ChatsScreen({
    super.key,
    required this.api,
    required this.currentUserId,
    this.ws,
    this.refreshToken = 0,
  });

  @override
  State<ChatsScreen> createState() => _ChatsState();
}

class _ChatsState extends State<ChatsScreen> {
  List _chats = [];

  String _query = '';

  bool _loading = true;

  @override
  void initState() {
    super.initState();

    widget.ws?.addPresenceListener(_handlePresence);

    _load();
  }

  @override
  void dispose() {
    widget.ws?.removePresenceListener(_handlePresence);

    super.dispose();
  }

  @override
  void didUpdateWidget(covariant ChatsScreen oldWidget) {
    super.didUpdateWidget(oldWidget);

    if (oldWidget.ws != widget.ws) {
      oldWidget.ws?.removePresenceListener(_handlePresence);
      widget.ws?.addPresenceListener(_handlePresence);
    }

    if (oldWidget.refreshToken != widget.refreshToken) {
      _load();
    }
  }

  // Live presence updates from WebSocket.
  void _handlePresence(Map<String, dynamic> event) {
    if (!mounted) return;

    final conversationId = '${event['conversationId'] ?? ''}';

    final userId = '${event['userId'] ?? ''}';

    final index = _chats.indexWhere((chat) {
      final sameConversation =
          '${chat['id'] ?? ''}' == conversationId;

      final sameUser =
          userId.isEmpty ||
          '${chat['otherUserId'] ?? ''}' == userId;

      return sameConversation && sameUser;
    });

    if (index == -1) return;

    setState(() {
      _chats[index]['online'] = event['online'] == true;
    });
  }

  Future<void> _load() async {
    if (mounted) {
      setState(() => _loading = true);
    }

    try {
      final list = await widget.api.getConversations();

      if (!mounted) return;

      final mapped = <Map<String, dynamic>>[
        for (final c in list)
          {
            'id': c.id,
            'otherUserId': c.participant.id,
            'otherUserName': c.participant.displayName.isNotEmpty
                ? c.participant.displayName
                : c.participant.username,
            'otherUserConnectId': c.participant.username,
            'lastMessage':
                c.lastMessageText ?? c.lastMessage?.content ?? '',
            'lastMessageAt': c.updatedAt,
            'unreadCount': c.unreadCount,
            'online': c.participant.online,
          },
      ];

      // Fetch authoritative presence (including privacy-filtered Last Seen)
      // instead of retaining stale values from the previous screen state.
      await Future.wait(mapped.map((conversation) async {
        try {
          final presence = await widget.api.getPresence(
            '${conversation['id']}',
          );
          conversation['online'] = presence['online'] == true;
        } catch (error) {
          debugPrint(
            'Presence refresh failed for conversation ${conversation['id']}: $error',
          );
        }
      }));

      for (var i = 0; i < mapped.length; i++) {
        final raw = '${mapped[i]['lastMessage'] ?? ''}';

        if (raw.startsWith('e2ee:v1:')) {
          final cid = int.tryParse('${mapped[i]['id']}') ?? 0;

          if (cid != 0) {
            try {
              mapped[i]['lastMessage'] =
                  await e2ee.decrypt(cid, raw);
            } catch (_) {
              mapped[i]['lastMessage'] =
                  '🔒 Encrypted message';
            }
          } else {
            mapped[i]['lastMessage'] =
                '🔒 Encrypted message';
          }
        }
      }

      if (!mounted) return;

      setState(() {
        _chats = mapped;
        _loading = false;
      });
    } catch (e) {
      try {
        final list =
            await _call('GET', '/chat/conversations') as List? ?? [];

        if (!mounted) return;

        setState(() {
          _chats = list;
          _loading = false;
        });
      } catch (e2) {
        if (mounted) {
          setState(() => _loading = false);
          _toast(context, e2);
        }
      }
    }
  }

  Future<void> _open(Map chat) async {
    await Navigator.push(
      context,
      MaterialPageRoute(
        builder: (_) => _Room(
          chat: chat,
          me: widget.currentUserId,
          api: widget.api,
          ws: widget.ws,
        ),
      ),
    );

    _load();
  }

  Future<void> _startChat() async {
    final ctrl = TextEditingController();

    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Start a chat'),
        content: TextField(
          controller: ctrl,
          autofocus: true,
          textCapitalization: TextCapitalization.characters,
          decoration: const InputDecoration(
            labelText: 'Connectly ID',
            hintText: 'e.g. CON123456',
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Start'),
          ),
        ],
      ),
    );

    if (ok != true || ctrl.text.trim().isEmpty) {
      ctrl.dispose();
      return;
    }

    final input = ctrl.text.trim();

    ctrl.dispose();

    try {
      String receiverId = input;

      try {
        final found =
            await widget.api.searchByConnectId(input);

        receiverId = found.id;
      } catch (_) {}

      final created =
          await widget.api.createConversation(receiverId);

      if (!mounted) return;

      await _open({
        'id': created.id,
        'otherUserId': created.participant.id,
        'otherUserName':
            created.participant.displayName.isNotEmpty
                ? created.participant.displayName
                : created.participant.username,
        'otherUserConnectId': created.participant.username,
        'lastMessage':
            created.lastMessageText ?? created.lastMessage?.content ?? '',
        'lastMessageAt': created.updatedAt,
        'unreadCount': created.unreadCount,
        'online': created.participant.online,
      });
    } catch (e) {
      if (mounted) {
        _toast(context, e);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final cs = theme.colorScheme;

    final shown = _query.isEmpty
        ? _chats
        : _chats.where((c) {
            final name =
                '${c['otherUserName'] ?? c['name'] ?? ''}'
                    .toLowerCase();

            return name.contains(_query);
          }).toList();

    return Scaffold(
      appBar: AppBar(
        title: const Text('Chats'),
        actions: [
          IconButton(
            tooltip: 'Refresh',
            onPressed: () {
              _load();
            },
            icon: const Icon(Icons.refresh_rounded),
          ),
          IconButton(
            tooltip: 'New chat',
            onPressed: _startChat,
            icon: const Icon(Icons.add_comment_rounded),
          ),
        ],
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 4),
            child: TextField(
              onChanged: (v) {
                setState(() => _query = v.toLowerCase());
              },
              decoration: InputDecoration(
                hintText: 'Search chats',
                prefixIcon: Icon(
                  Icons.search_rounded,
                  color: cs.onSurface.withValues(alpha: 0.45),
                ),
                contentPadding: const EdgeInsets.symmetric(
                  horizontal: 16,
                  vertical: 12,
                ),
                border: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(28),
                  borderSide: BorderSide.none,
                ),
                enabledBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(28),
                  borderSide: BorderSide.none,
                ),
                focusedBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(28),
                  borderSide: BorderSide(
                    color: cs.primary,
                    width: 1.5,
                  ),
                ),
              ),
            ),
          ),
          Expanded(
            child: _loading
                ? const Center(
                    child: CircularProgressIndicator(),
                  )
                : shown.isEmpty
                    ? _EmptyChats(onStart: _startChat)
                    : RefreshIndicator(
                        onRefresh: _load,
                        child: ListView.separated(
                          padding: const EdgeInsets.symmetric(
                            vertical: 8,
                          ),
                          itemCount: shown.length,
                          separatorBuilder: (_, __) => Divider(
                            height: 1,
                            indent: 78,
                            color: cs.outlineVariant.withValues(
                              alpha: 0.5,
                            ),
                          ),
                          itemBuilder: (_, i) {
                            final c = shown[i] as Map;

                            final name =
                                '${c['otherUserName'] ?? c['name'] ?? 'Chat'}';

                            final last =
                                '${c['lastMessage'] ?? 'Say hello'}';

                            final unread = c['unreadCount'] is int
                                ? c['unreadCount'] as int
                                : 0;

                            return ListTile(
                              contentPadding:
                                  const EdgeInsets.symmetric(
                                horizontal: 16,
                                vertical: 6,
                              ),
                              leading: AvatarBadge(
                                name: name,
                                radius: 24,
                                online: c['online'] == true,
                              ),
                              title: Column(
                                crossAxisAlignment:
                                    CrossAxisAlignment.start,
                                mainAxisSize: MainAxisSize.min,
                                children: [
                                  Text(
                                    name,
                                    style: theme.textTheme.titleSmall
                                        ?.copyWith(
                                      fontWeight: unread > 0
                                          ? FontWeight.w700
                                          : FontWeight.w600,
                                    ),
                                  ),
                                  if (c['online'] == true)
                                    const Text(
                                      'Online',
                                      style: TextStyle(
                                        fontSize: 11,
                                        color: Colors.green,
                                      ),
                                    ),
                                ],
                              ),
                              subtitle: Text(
                                last,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: theme.textTheme.bodySmall?.copyWith(
                                  color: unread > 0
                                      ? cs.onSurface
                                      : cs.onSurface.withValues(
                                          alpha: 0.55,
                                        ),
                                  fontWeight: unread > 0
                                      ? FontWeight.w500
                                      : FontWeight.w400,
                                ),
                              ),
                              trailing: Column(
                                mainAxisAlignment:
                                    MainAxisAlignment.center,
                                crossAxisAlignment:
                                    CrossAxisAlignment.end,
                                children: [
                                  Text(
                                    _time(c['lastMessageAt']),
                                    style: theme.textTheme.labelMedium,
                                  ),
                                  if (unread > 0) ...[
                                    const SizedBox(height: 6),
                                    Container(
                                      padding:
                                          const EdgeInsets.symmetric(
                                        horizontal: 7,
                                        vertical: 2,
                                      ),
                                      decoration: BoxDecoration(
                                        color: cs.primary,
                                        borderRadius:
                                            BorderRadius.circular(10),
                                      ),
                                      child: Text(
                                        unread > 99 ? '99+' : '$unread',
                                        style: const TextStyle(
                                          color: Colors.white,
                                          fontSize: 11,
                                          fontWeight: FontWeight.w700,
                                        ),
                                      ),
                                    ),
                                  ],
                                ],
                              ),
                              onTap: () => _open(c),
                            );
                          },
                        ),
                      ),
          ),
        ],
      ),
    );
  }
}

class _EmptyChats extends StatelessWidget {
  final VoidCallback onStart;

  const _EmptyChats({
    required this.onStart,
  });

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final cs = theme.colorScheme;

    return Center(
      child: Padding(
        padding: const EdgeInsets.all(32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 88,
              height: 88,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                gradient: ConnectlyTheme.brandGradient(cs.primary),
              ),
              child: const Icon(
                Icons.chat_bubble_outline_rounded,
                size: 40,
                color: Colors.white,
              ),
            ),
            const SizedBox(height: 20),
            Text(
              'No conversations yet',
              style: theme.textTheme.titleMedium,
            ),
            const SizedBox(height: 8),
            Text(
              'Find people by Connectly ID and start messaging in real time.',
              textAlign: TextAlign.center,
              style: theme.textTheme.bodySmall,
            ),
            const SizedBox(height: 24),
            FilledButton.icon(
              onPressed: onStart,
              icon: const Icon(
                Icons.add_comment_rounded,
                size: 18,
              ),
              label: const Text('New chat'),
            ),
          ],
        ),
      ),
    );
  }
}

class _Room extends StatefulWidget {
  final Map chat;
  final String me;
  final ApiService api;
  final WsService? ws;

  const _Room({
    required this.chat,
    required this.me,
    required this.api,
    this.ws,
  });

  @override
  State<_Room> createState() => _RoomState();
}

class _RoomState extends State<_Room> {
  final _input = TextEditingController();
  final _scroll = ScrollController();

  List _messages = [];

  Timer? _pollTimer;
  Timer? _typingDebounce;
  Timer? _typingExpire;

  bool _loading = true;
  bool _sending = false;
  bool _peerTyping = false;
  bool _peerOnline = false;
  String? _peerLastSeen;
  bool _iamTyping = false;
  Timer? _presenceTimer;

  String get _conversationId =>
      '${widget.chat['id'] ?? widget.chat['conversationId'] ?? ''}';

  String get _title =>
      '${widget.chat['otherUserName'] ?? widget.chat['name'] ?? 'Chat'}';

  String get _otherUserId =>
      '${widget.chat['otherUserId'] ?? widget.chat['participantId'] ?? ''}';

  int get _cidInt => int.tryParse(_conversationId) ?? 0;

  int get _otherIdInt => int.tryParse(_otherUserId) ?? 0;

  Future<String> _decryptContent(String? raw) async {
    if (raw == null || raw.isEmpty) return '';

    if (!raw.startsWith('e2ee:v1:')) return raw;

    if (_cidInt == 0) return 'Cannot decrypt on this device';

    try {
      return await e2ee.decrypt(_cidInt, raw);
    } catch (_) {
      return 'Cannot decrypt on this device';
    }
  }

  Future<Map<String, dynamic>> _withDecryptedContent(
    Map<String, dynamic> m,
  ) async {
    final out = Map<String, dynamic>.from(m);

    final raw = '${out['content'] ?? ''}';

    out['contentRaw'] = raw;
    out['content'] = await _decryptContent(raw);
    out['encrypted'] = raw.startsWith('e2ee:v1:');

    return out;
  }

  late final void Function(Map<String, dynamic>) _onWsMessage;
  late final void Function(Map<String, dynamic>) _onTopicMessage;
  late final void Function(Map<String, dynamic>) _onStatusEvent;
  late final void Function(Map<String, dynamic>) _onTypingEvent;
  late final void Function(Map<String, dynamic>) _onPresenceEvent;

  static int _statusRank(String status) {
    switch (status.toUpperCase()) {
      case 'READ':
        return 3;
      case 'DELIVERED':
        return 2;
      case 'SENT':
        return 1;
      default:
        return 0;
    }
  }

  static String _normalizeStatus(dynamic raw) {
    final s = '${raw ?? ''}'.toUpperCase().trim();

    if (s == 'READ' || s == 'SEEN') return 'READ';

    if (s == 'DELIVERED' || s == 'RECEIVED') {
      return 'DELIVERED';
    }

    if (s == 'SENT' || s == 'SENDING') return 'SENT';

    return s.isEmpty ? 'SENT' : s;
  }

  @override
  void initState() {
    super.initState();

    _onWsMessage = _handleInbound;
    _onTopicMessage = _handleInbound;
    _onStatusEvent = _handleStatusEvent;
    _onTypingEvent = _onTypingEventHandler;
    _onPresenceEvent = _handlePeerPresenceEvent;

    final ws = widget.ws;

    if (ws != null) {
      ws.addMessageListener(_onWsMessage);
      ws.addStatusListener(_onStatusEvent);
      ws.addTypingListener(_onTypingEvent);
      ws.addPresenceListener(_onPresenceEvent);

      if (_conversationId.isNotEmpty) {
        ws.subscribeConversation(
          _conversationId,
          _onTopicMessage,
        );
      }

      ws.markConversationRead(_conversationId);
    }

    _input.addListener(_onInputChanged);

    _load();
    _refreshPeerPresence();
    _presenceTimer = Timer.periodic(
      const Duration(seconds: 10),
      (_) => _refreshPeerPresence(),
    );

    _pollTimer = Timer.periodic(
      const Duration(seconds: 8),
      (_) {
        if (widget.ws == null || !widget.ws!.isConnected) {
          _load(silent: true);
        }
      },
    );
  }

  @override
  void dispose() {
    _pollTimer?.cancel();
    _presenceTimer?.cancel();
    _typingDebounce?.cancel();
    _typingExpire?.cancel();

    _input.removeListener(_onInputChanged);

    _stopTyping();

    final ws = widget.ws;

    if (ws != null) {
      ws.removeMessageListener(_onWsMessage);
      ws.removeStatusListener(_onStatusEvent);
      ws.removeTypingListener(_onTypingEvent);
      ws.removePresenceListener(_onPresenceEvent);

      if (_conversationId.isNotEmpty) {
        ws.unsubscribeConversation(_conversationId);
      }
    }

    _input.dispose();
    _scroll.dispose();

    super.dispose();
  }

  Future<void> _refreshPeerPresence() async {
    if (_conversationId.isEmpty || !mounted) return;

    try {
      final presence = await widget.api.getPresence(_conversationId);
      if (!mounted) return;

      final responseUserId = '${presence['userId'] ?? ''}';
      if (responseUserId.isNotEmpty &&
          _otherUserId.isNotEmpty &&
          responseUserId != _otherUserId) {
        return;
      }

      setState(() {
        _peerOnline = presence['online'] == true;
        _peerLastSeen = presence['lastSeen']?.toString();
        widget.chat['online'] = _peerOnline;
      });
    } catch (error) {
      debugPrint('Peer presence refresh failed: $error');
    }
  }

  void _handlePeerPresenceEvent(Map<String, dynamic> event) {
    if (!mounted) return;

    final cid = '${event['conversationId'] ?? ''}';
    final userId = '${event['userId'] ?? ''}';

    if (cid != _conversationId) return;
    if (userId.isNotEmpty && _otherUserId.isNotEmpty &&
        userId != _otherUserId) {
      return;
    }

    setState(() {
      _peerOnline = event['online'] == true;
      _peerLastSeen = event['lastSeen']?.toString();
      widget.chat['online'] = _peerOnline;
    });
  }

  String _peerPresenceLabel() {
    if (_peerOnline) return 'Online · E2EE';

    final lastSeen = DateTime.tryParse(_peerLastSeen ?? '');
    if (lastSeen == null) return 'Offline · E2EE';

    return 'Last seen ${_time(lastSeen.toLocal().toIso8601String())} · E2EE';
  }

  void _onTypingEventHandler(Map<String, dynamic> data) {
    final cid = '${data['conversationId'] ?? ''}';

    if (cid.isNotEmpty && cid != _conversationId) return;

    final sender = '${data['userId'] ?? data['senderId'] ?? ''}';

    if (sender.isNotEmpty && sender == widget.me) return;

    final typing = data['typing'] == true ||
        data['typing'] == 'true' ||
        '${data['type'] ?? ''}'.toUpperCase() == 'TYPING';

    if (!mounted) return;

    setState(() => _peerTyping = typing);

    _typingExpire?.cancel();

    if (typing) {
      _typingExpire = Timer(
        const Duration(seconds: 3),
        () {
          if (mounted) {
            setState(() => _peerTyping = false);
          }
        },
      );
    }
  }

  void _onInputChanged() {
    final hasText = _input.text.trim().isNotEmpty;

    _typingDebounce?.cancel();

    if (hasText) {
      if (!_iamTyping) {
        _iamTyping = true;
        widget.ws?.sendTyping(_conversationId, true);
      }

      _typingDebounce = Timer(
        const Duration(milliseconds: 1200),
        _stopTyping,
      );
    } else {
      _stopTyping();
    }
  }

  void _stopTyping() {
    _typingDebounce?.cancel();

    if (_iamTyping) {
      _iamTyping = false;
      widget.ws?.sendTyping(_conversationId, false);
    }
  }

  void _applyStatus(String messageId, String newStatus) {
    if (messageId.isEmpty) return;

    final next = _normalizeStatus(newStatus);

    setState(() {
      _messages = _messages.map((m) {
        if (m is! Map) return m;

        final map = Map<String, dynamic>.from(m);

        final mid = '${map['id'] ?? map['messageId'] ?? ''}';

        if (mid != messageId) return m;

        final current = _normalizeStatus(map['status']);

        if (_statusRank(next) >= _statusRank(current)) {
          map['status'] = next;
        }

        return map;
      }).toList();
    });
  }

  void _handleStatusEvent(Map<String, dynamic> data) {
    if (!mounted) return;

    final cid = '${data['conversationId'] ?? ''}';

    if (cid.isNotEmpty && cid != _conversationId) return;

    final status = _normalizeStatus(
      data['status'] ?? data['messageStatus'] ?? data['type'],
    );

    final ids = <String>[];

    final single = '${data['messageId'] ?? data['id'] ?? ''}';

    if (single.isNotEmpty) ids.add(single);

    final rawList = data['messageIds'] ?? data['ids'];

    if (rawList is List) {
      for (final item in rawList) {
        final id = '$item';

        if (id.isNotEmpty) ids.add(id);
      }
    }

    if (ids.isEmpty && status == 'READ') {
      setState(() {
        _messages = _messages.map((m) {
          if (m is! Map) return m;

          final map = Map<String, dynamic>.from(m);

          if ('${map['senderId']}' != widget.me) return m;

          final current = _normalizeStatus(map['status']);

          if (_statusRank('READ') >= _statusRank(current)) {
            map['status'] = 'READ';
          }

          return map;
        }).toList();
      });

      return;
    }

    for (final id in ids) {
      _applyStatus(id, status);
    }
  }

  void _handleInbound(Map<String, dynamic> data) {
    final cid = '${data['conversationId'] ?? ''}';

    if (cid.isNotEmpty && cid != _conversationId) return;

    if (!mounted) return;

    final maybeStatus =
        '${data['status'] ?? data['messageStatus'] ?? ''}';

    final hasContent =
        '${data['content'] ?? ''}'.isNotEmpty;

    if (maybeStatus.isNotEmpty && !hasContent) {
      _handleStatusEvent(data);
      return;
    }

    _ingestInbound(Map<String, dynamic>.from(data));
  }

  Future<void> _ingestInbound(Map<String, dynamic> data) async {
    final id = '${data['id'] ?? data['messageId'] ?? ''}';

    final decrypted = await _withDecryptedContent(data);

    if (!mounted) return;

    final plain = '${decrypted['content'] ?? ''}';

    final senderId =
        '${decrypted['senderId'] ?? data['fromUserId'] ?? ''}';

    if (id.isNotEmpty &&
        _messages.any(
          (m) => m is Map && '${m['id'] ?? ''}' == id,
        )) {
      setState(() {
        _messages = _messages.map((m) {
          if (m is Map && '${m['id']}' == id) {
            final merged = {
              ...Map<String, dynamic>.from(m),
              ...decrypted,
            };

            if (data['status'] != null) {
              merged['status'] =
                  _normalizeStatus(data['status']);
            }

            return merged;
          }

          return m;
        }).toList();
      });

      return;
    }

    if (senderId == widget.me) {
      final localIdx = _messages.indexWhere(
        (m) =>
            m is Map &&
            '${m['id']}'.startsWith('local-') &&
            '${m['senderId']}' == widget.me &&
            ('${m['content']}' == plain || plain.isEmpty),
      );

      final idx = localIdx >= 0
          ? localIdx
          : _messages.indexWhere(
              (m) =>
                  m is Map &&
                  '${m['id']}'.startsWith('local-') &&
                  '${m['senderId']}' == widget.me,
            );

      if (idx >= 0) {
        final serverMsg =
            Map<String, dynamic>.from(decrypted);

        if ('${serverMsg['content']}'.startsWith('Cannot decrypt') &&
            _messages[idx] is Map) {
          serverMsg['content'] =
              '${(_messages[idx] as Map)['content']}';
        }

        serverMsg['status'] =
            _normalizeStatus(serverMsg['status'] ?? 'SENT');

        setState(() {
          _messages = [
            ..._messages.sublist(0, idx),
            serverMsg,
            ..._messages.sublist(idx + 1),
          ];
        });

        return;
      }
    }

    if (decrypted['status'] != null) {
      decrypted['status'] =
          _normalizeStatus(decrypted['status']);
    } else if (senderId != widget.me) {
      decrypted['status'] = 'DELIVERED';
    } else {
      decrypted['status'] = 'SENT';
    }

    setState(() {
      _messages = [..._messages, decrypted];
    });

    _scrollToEnd();

    if (id.isNotEmpty && senderId != widget.me) {
      widget.ws?.markDelivered(id);
      widget.ws?.markConversationRead(_conversationId);
    }
  }

  Future<void> _load({bool silent = false}) async {
    try {
      List rawList;

      try {
        final typed = await widget.api.getMessages(_conversationId);

        rawList = typed
            .map((m) => {
                  'id': m.id,
                  'conversationId': m.conversationId,
                  'senderId': m.senderId,
                  'content': m.content,
                  'status': _normalizeStatus(m.status),
                  'sentAt': m.createdAt,
                  'createdAt': m.createdAt,
                })
            .toList();
      } catch (_) {
        rawList = await _call(
          'GET',
          '/chat/conversations/$_conversationId/messages',
        ) as List? ?? [];
      }

      final decrypted = <Map<String, dynamic>>[];

      for (final item in rawList) {
        final map = item is Map
            ? Map<String, dynamic>.from(item)
            : <String, dynamic>{};

        decrypted.add(await _withDecryptedContent(map));
      }

      if (mounted) {
        setState(() {
          _messages = decrypted;
          _loading = false;
        });

        if (!silent) _scrollToEnd();

        widget.ws?.markConversationRead(_conversationId);
      }
    } catch (e) {
      if (mounted && !silent) {
        setState(() => _loading = false);
        _toast(context, e);
      }
    }
  }

  void _scrollToEnd() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (_scroll.hasClients) {
        _scroll.animateTo(
          _scroll.position.maxScrollExtent,
          duration: const Duration(milliseconds: 200),
          curve: Curves.easeOut,
        );
      }
    });
  }

  Future<void> _send() async {
    final text = _input.text.trim();

    if (text.isEmpty || _sending) return;

    _stopTyping();
    _input.clear();

    setState(() => _sending = true);

    final tempId =
        'local-${DateTime.now().millisecondsSinceEpoch}';

    final optimistic = {
      'id': tempId,
      'conversationId': _conversationId,
      'senderId': widget.me,
      'content': text,
      'contentRaw': text,
      'encrypted': false,
      'status': 'SENT',
      'sentAt': DateTime.now().toIso8601String(),
    };

    setState(() {
      _messages = [..._messages, optimistic];
    });

    _scrollToEnd();

    try {
      if (_cidInt == 0 || _otherIdInt == 0) {
        throw StateError(
          'Cannot send securely: conversation or recipient ID is missing.',
        );
      }

      // E2EE is mandatory. Never fall back to sending plaintext.
      final payload = await e2ee.encrypt(
        _cidInt,
        _otherIdInt,
        text,
      );

      if (!payload.startsWith('e2ee:v1:')) {
        throw StateError('Message encryption did not produce a valid envelope.');
      }

      final ws = widget.ws;

      if (ws != null) {
        ws.sendChatMessage(_conversationId, payload);

        if (!ws.isConnected) {
          await Future<void>.delayed(
            const Duration(milliseconds: 400),
          );

          await _load(silent: true);
        }
      } else {
        await _call(
          'POST',
          '/chat/conversations/$_conversationId/messages',
        );

        await _load(silent: true);
      }
    } catch (e) {
      if (mounted) {
        setState(() {
          _messages = _messages
              .where(
                (m) => '${m is Map ? m['id'] : ''}' != tempId,
              )
              .toList();
        });

        _input.text = text;
        _toast(context, e);
      }
    } finally {
      if (mounted) {
        setState(() => _sending = false);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final cs = theme.colorScheme;
    final isDark = theme.brightness == Brightness.dark;
    return Scaffold(
      appBar: AppBar(
        titleSpacing: 0,
        title: Row(
          children: [
            AvatarBadge(
              name: _title,
              radius: 18,
              online: _peerOnline || _peerTyping,
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Flexible(
                        child: Text(
                          _title,
                          style: theme.textTheme.titleMedium,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                      const SizedBox(width: 6),
                      Icon(
                        Icons.lock_rounded,
                        size: 14,
                        color: ConnectlyTheme.brandCyan.withValues(
                          alpha: 0.85,
                        ),
                      ),
                    ],
                  ),
                  Text(
                    _peerTyping
                        ? 'typing…'
                        : _peerPresenceLabel(),
                    style: theme.textTheme.labelMedium?.copyWith(
                      color: _peerTyping || _peerOnline
                          ? ConnectlyTheme.brandCyan
                          : cs.onSurface.withValues(alpha: 0.45),
                      fontSize: 11,
                      fontStyle:
                          _peerTyping ? FontStyle.italic : FontStyle.normal,
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
      body: Column(
        children: [
          Expanded(
            child: _loading
                ? const Center(
                    child: CircularProgressIndicator(),
                  )
                : _messages.isEmpty
                    ? Center(
                        child: Text(
                          'Say hello 👋',
                          style: theme.textTheme.bodyMedium?.copyWith(
                            color: cs.onSurface.withValues(alpha: 0.45),
                          ),
                        ),
                      )
                    : ListView.builder(
                        controller: _scroll,
                        padding: const EdgeInsets.fromLTRB(
                          12,
                          12,
                          12,
                          8,
                        ),
                        itemCount: _messages.length,
                        itemBuilder: (_, i) {
                          final m = _messages[i] is Map
                              ? Map<String, dynamic>.from(_messages[i])
                              : <String, dynamic>{};

                          final senderId =
                              '${m['senderId'] ?? m['fromUserId'] ?? ''}';

                          final mine = senderId == widget.me;

                          final content = '${m['content'] ?? ''}';

                          final status = '${m['status'] ?? ''}';

                          return Align(
                            alignment: mine
                                ? Alignment.centerRight
                                : Alignment.centerLeft,
                            child: Container(
                              constraints: BoxConstraints(
                                maxWidth:
                                    MediaQuery.of(context).size.width * 0.78,
                              ),
                              margin: const EdgeInsets.only(bottom: 8),
                              padding: const EdgeInsets.fromLTRB(
                                14,
                                10,
                                12,
                                8,
                              ),
                              decoration: BoxDecoration(
                                gradient: mine
                                    ? ConnectlyTheme.brandGradient(cs.primary)
                                    : null,
                                color: mine
                                    ? null
                                    : (isDark
                                        ? ConnectlyTheme.nightCard
                                        : cs.surfaceContainerHighest),
                                borderRadius: BorderRadius.only(
                                  topLeft: const Radius.circular(18),
                                  topRight: const Radius.circular(18),
                                  bottomLeft:
                                      Radius.circular(mine ? 18 : 4),
                                  bottomRight:
                                      Radius.circular(mine ? 4 : 18),
                                ),
                              ),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.end,
                                children: [
                                  Text(
                                    content,
                                    style: TextStyle(
                                      color:
                                          mine ? Colors.white : cs.onSurface,
                                      fontSize: 15,
                                      height: 1.35,
                                    ),
                                  ),
                                  const SizedBox(height: 4),
                                  Row(
                                    mainAxisSize: MainAxisSize.min,
                                    children: [
                                      Text(
                                        _time(
                                          m['sentAt'] ?? m['createdAt'],
                                        ),
                                        style: TextStyle(
                                          color: mine
                                              ? Colors.white70
                                              : cs.onSurface.withValues(
                                                  alpha: 0.45,
                                                ),
                                          fontSize: 10,
                                        ),
                                      ),
                                      if (mine) ...[
                                        const SizedBox(width: 4),
                                        _ReceiptIcon(status: status),
                                      ],
                                    ],
                                  ),
                                ],
                              ),
                            ),
                          );
                        },
                      ),
          ),
          SafeArea(
            top: false,
            child: Container(
              padding: const EdgeInsets.fromLTRB(6, 8, 8, 8),
              decoration: BoxDecoration(
                color: cs.surface,
                border: Border(
                  top: BorderSide(
                    color: cs.outlineVariant.withValues(alpha: 0.5),
                  ),
                ),
              ),
              child: Row(
                children: [
                  PopupMenuButton<String>(
                    tooltip: 'Emoji',
                    icon: Icon(
                      Icons.emoji_emotions_outlined,
                      color: cs.onSurface.withValues(alpha: 0.55),
                    ),
                    onSelected: (e) => _input.text += e,
                    itemBuilder: (_) => [
                      for (final e in [
                        '😀',
                        '😂',
                        '😍',
                        '👍',
                        '🙏',
                        '❤️',
                        '🎉',
                        '😢',
                      ])
                        PopupMenuItem(
                          value: e,
                          child: Text(
                            e,
                            style: const TextStyle(fontSize: 22),
                          ),
                        ),
                    ],
                  ),
                  Expanded(
                    child: TextField(
                      controller: _input,
                      onSubmitted: (_) => _send(),
                      textCapitalization: TextCapitalization.sentences,
                      minLines: 1,
                      maxLines: 4,
                      decoration: InputDecoration(
                        hintText: 'Message',
                        contentPadding: const EdgeInsets.symmetric(
                          horizontal: 18,
                          vertical: 12,
                        ),
                        border: OutlineInputBorder(
                          borderRadius: BorderRadius.circular(28),
                          borderSide: BorderSide.none,
                        ),
                        enabledBorder: OutlineInputBorder(
                          borderRadius: BorderRadius.circular(28),
                          borderSide: BorderSide.none,
                        ),
                        focusedBorder: OutlineInputBorder(
                          borderRadius: BorderRadius.circular(28),
                          borderSide: BorderSide(
                            color: cs.primary,
                            width: 1.2,
                          ),
                        ),
                        filled: true,
                      ),
                    ),
                  ),
                  const SizedBox(width: 6),
                  IconButton.filled(
                    style: IconButton.styleFrom(
                      backgroundColor: cs.primary,
                      foregroundColor: Colors.white,
                      padding: const EdgeInsets.all(12),
                    ),
                    onPressed: _sending ? null : _send,
                    icon: const Icon(
                      Icons.send_rounded,
                      size: 20,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// Message delivery/read receipt indicator.
class _ReceiptIcon extends StatelessWidget {
  final String status;

  const _ReceiptIcon({
    required this.status,
  });

  @override
  Widget build(BuildContext context) {
    final normalized = status.toUpperCase().trim();

    if (normalized == 'READ' || normalized == 'SEEN') {
      return const Icon(
        Icons.done_all_rounded,
        size: 16,
        color: Color(0xFF80D8FF),
      );
    }

    if (normalized == 'DELIVERED' || normalized == 'RECEIVED') {
      return const Icon(
        Icons.done_all_rounded,
        size: 16,
        color: Colors.white70,
      );
    }

    return const Icon(
      Icons.done_rounded,
      size: 16,
      color: Colors.white70,
    );
  }
}
