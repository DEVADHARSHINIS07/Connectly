import 'dart:convert';
import 'package:flutter/foundation.dart';
import 'package:stomp_dart_client/stomp_dart_client.dart';
import '../config/app_config.dart';

/// Shared STOMP client for the authenticated session.
///
/// Connect once from the app shell; screens register listeners without opening
/// additional WebSocket connections.
class WsService {
  StompClient? _client;
  bool _connected = false;
  String? _token;

  final Map<String, void Function(Map<String, dynamic>)> _subscriptions = {};

  /// Values are unsubscribe callbacks returned by [StompClient.subscribe].
  final Map<String, dynamic> _unsubscribers = {};
  final List<MapEntry<String, Map<String, dynamic>>> _pendingSends = [];

  final List<void Function(Map<String, dynamic>)> _messageListeners = [];
  final List<void Function(Map<String, dynamic>)> _statusListeners = [];
  final List<void Function(Map<String, dynamic>)> _typingListeners = [];
  final List<void Function(Map<String, dynamic>)> _presenceListeners = [];

  void Function(String message)? onError;

  bool get isConnected => _connected;

  void connect(String token) {
    if (_connected && _token == token && _client != null) return;
    disconnect();
    _token = token;

    final client = StompClient(
      config: StompConfig(
        url: AppConfig.wsBaseUrl,
        stompConnectHeaders: {'Authorization': 'Bearer $token'},
        webSocketConnectHeaders: {'Authorization': 'Bearer $token'},
        onConnect: (_) {
          _connected = true;
          debugPrint('Connectly WS connected');

          _client?.subscribe(
            destination: '/user/queue/messages',
            callback: (frame) {
              final event = _decode(frame.body);
              if (event == null) return;
              for (final listener in List.of(_messageListeners)) {
                listener(event);
              }
            },
          );

          _client?.subscribe(
            destination: '/user/queue/presence',
            callback: (frame) {
              final event = _decode(frame.body);
              if (event == null) return;

              for (final listener in List.of(_presenceListeners)) {
                listener(event);
              }
            },
          );

          _client?.subscribe(
            destination: '/user/queue/message-status',
            callback: (frame) {
              final event = _decode(frame.body);
              if (event == null) return;
              for (final listener in List.of(_statusListeners)) {
                listener(event);
              }
            },
          );

          _client?.subscribe(
            destination: '/user/queue/typing',
            callback: (frame) {
              final event = _decode(frame.body);
              if (event == null) return;
              for (final listener in List.of(_typingListeners)) {
                listener(event);
              }
            },
          );

          _client?.subscribe(
            destination: '/user/queue/errors',
            callback: (frame) {
              final event = _decode(frame.body);
              final msg = event?['error']?.toString() ??
                  event?['message']?.toString() ??
                  frame.body ??
                  'STOMP error';
              onError?.call(msg);
            },
          );

          for (final entry in _subscriptions.entries) {
            _subscribeNow(entry.key, entry.value);
          }

          for (final entry in List.of(_pendingSends)) {
            _client?.send(
              destination: entry.key,
              body: jsonEncode(entry.value),
            );
          }
          _pendingSends.clear();
        },
        onWebSocketError: (dynamic error) {
          _connected = false;
          onError?.call('WebSocket connection failed: $error');
        },
        onStompError: (frame) => onError?.call(frame.body ?? 'STOMP error'),
        onDisconnect: (_) {
          _connected = false;
          debugPrint('Connectly WS disconnected');
        },
      ),
    );

    _client = client;
    client.activate();
  }

  void addMessageListener(void Function(Map<String, dynamic>) listener) {
    _messageListeners.add(listener);
  }

  void removeMessageListener(void Function(Map<String, dynamic>) listener) {
    _messageListeners.remove(listener);
  }

  void addStatusListener(void Function(Map<String, dynamic>) listener) {
    _statusListeners.add(listener);
  }

  void removeStatusListener(void Function(Map<String, dynamic>) listener) {
    _statusListeners.remove(listener);
  }

  void addTypingListener(void Function(Map<String, dynamic>) listener) {
    _typingListeners.add(listener);
  }

  void removeTypingListener(void Function(Map<String, dynamic>) listener) {
    _typingListeners.remove(listener);
  }

  void addPresenceListener(
  void Function(Map<String, dynamic>) listener,
) {
  _presenceListeners.add(listener);
}

void removePresenceListener(
  void Function(Map<String, dynamic>) listener,
) {
  _presenceListeners.remove(listener);
}

  void subscribeConversation(
    String conversationId,
    void Function(Map<String, dynamic>) onEvent,
  ) {
    final destination = '/topic/conversations/$conversationId';
    _subscriptions[destination] = onEvent;
    if (_connected) _subscribeNow(destination, onEvent);
  }

  void unsubscribeConversation(String conversationId) {
    final destination = '/topic/conversations/$conversationId';
    _subscriptions.remove(destination);
    final unsub = _unsubscribers.remove(destination);
    try {
      unsub?.call();
    } catch (_) {}
  }

  void _subscribeNow(
    String destination,
    void Function(Map<String, dynamic>) onEvent,
  ) {
    try {
      _unsubscribers[destination]?.call();
    } catch (_) {}
    _unsubscribers[destination] = _client?.subscribe(
      destination: destination,
      callback: (frame) {
        final decoded = _decode(frame.body);
        if (decoded != null) onEvent(decoded);
      },
    );
  }

  Map<String, dynamic>? _decode(String? body) {
    if (body == null || body.isEmpty) return null;
    try {
      final decoded = jsonDecode(body);
      return decoded is Map ? Map<String, dynamic>.from(decoded) : null;
    } catch (e) {
      onError?.call('Unable to read WebSocket event: $e');
      return null;
    }
  }

  void sendChatMessage(String conversationId, String content) => _send(
        '/app/chat.send',
        {
          'conversationId': int.tryParse(conversationId) ?? conversationId,
          'content': content,
        },
      );

  void markConversationRead(String conversationId) => _send(
        '/app/chat.read',
        {
          'conversationId': int.tryParse(conversationId) ?? conversationId,
        },
      );

  void markDelivered(String messageId) => _send(
        '/app/chat.delivered',
        {
          'messageId': int.tryParse(messageId) ?? messageId,
        },
      );

  void sendTyping(String conversationId, bool typing) => _send(
        '/app/chat.typing',
        {
          'conversationId': int.tryParse(conversationId) ?? conversationId,
          'typing': typing,
        },
      );

  void _send(String destination, Map<String, dynamic> payload) {
    if (_connected && _client != null) {
      _client!.send(destination: destination, body: jsonEncode(payload));
    } else {
      _pendingSends.add(MapEntry(destination, payload));
    }
  }

  void disconnect() {
    _connected = false;
    _token = null;
    for (final unsub in _unsubscribers.values) {
      try {
        unsub?.call();
      } catch (_) {}
    }
    _unsubscribers.clear();
    _subscriptions.clear();
    _pendingSends.clear();
    final client = _client;
    _client = null;
    if (client != null) {
      try {
        client.deactivate();
      } catch (_) {}
    }
  }
}
