import 'dart:convert';
import 'package:stomp_dart_client/stomp_dart_client.dart';
import '../config/app_config.dart';

class WsService {
  StompClient? _client;
  bool _connected = false;
  final Map<String, void Function(Map<String, dynamic>)> _subscriptions = {};
  final Map<String, dynamic> _unsubscribers = {};
  final List<MapEntry<String, Map<String, dynamic>>> _pendingSends = [];
  void Function(String message)? onError;
  void Function(Map<String, dynamic> event)? onStatusEvent;
  bool get isConnected => _connected;

  void connect(String token) {
    disconnect();
    final client = StompClient(
      config: StompConfig(
        url: AppConfig.wsBaseUrl,
        stompConnectHeaders: {'Authorization': 'Bearer $token'},
        webSocketConnectHeaders: {'Authorization': 'Bearer $token'},
        onConnect: (_) {
          _connected = true;
          _unsubscribers.clear();
          _client?.subscribe(destination: '/user/queue/message-status', callback: (frame) {
            final event = _decode(frame.body);
            if (event != null) onStatusEvent?.call(event);
          });
          for (final entry in _subscriptions.entries) {
            _subscribeNow(entry.key, entry.value);
          }
          for (final entry in List<MapEntry<String, Map<String, dynamic>>>.from(_pendingSends)) {
            _client?.send(destination: entry.key, body: jsonEncode(entry.value));
          }
          _pendingSends.clear();
        },
        onWebSocketError: (dynamic error) {
          _connected = false;
          onError?.call('WebSocket connection failed: $error');
        },
        onStompError: (frame) => onError?.call(frame.body ?? 'STOMP error'),
        onDisconnect: (_) => _connected = false,
      ),
    );
    _client = client;
    client.activate();
  }

  void subscribeConversation(
    String conversationId,
    void Function(Map<String, dynamic> event) onEvent,
  ) {
    final destination = '/topic/conversations/$conversationId';
    _subscriptions[destination] = onEvent;
    if (_connected) _subscribeNow(destination, onEvent);
  }

  void _subscribeNow(String destination, void Function(Map<String, dynamic>) onEvent) {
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

  void unsubscribeConversation(String conversationId) {
    final destination = '/topic/conversations/$conversationId';
    _subscriptions.remove(destination);
    final unsubscribe = _unsubscribers.remove(destination);
    if (_connected && unsubscribe != null) {
      try { unsubscribe(); } catch (_) { /* A reconnect may already have replaced this subscription. */ }
    }
  }

  void sendChatMessage(String conversationId, String content) =>
      _send('/app/chat.send', {'conversationId': int.tryParse(conversationId), 'content': content});

  void markConversationRead(String conversationId) =>
      _send('/app/chat.read', {'conversationId': int.tryParse(conversationId)});

  void markDelivered(String messageId) =>
      _send('/app/chat.delivered', {'messageId': int.tryParse(messageId)});

  void sendTyping(String conversationId, bool typing) =>
      _send('/app/chat.typing', {'conversationId': int.tryParse(conversationId), 'typing': typing});

  void _send(String destination, Map<String, dynamic> payload) {
    if (_connected && _client != null) {
      _client!.send(destination: destination, body: jsonEncode(payload));
    } else {
      _pendingSends.add(MapEntry(destination, payload));
    }
  }

  void disconnect() {
    _connected = false;
    _subscriptions.clear();
    _unsubscribers.clear();
    _pendingSends.clear();
    final client = _client;
    _client = null;
    if (client != null) client.deactivate();
  }
}
