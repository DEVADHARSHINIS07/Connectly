import 'user.dart';

class ChatMessage {
  final String id;
  final String conversationId;
  final String senderId;
  final String content;
  final String status;
  final String createdAt;

  const ChatMessage({
    required this.id, required this.conversationId, required this.senderId,
    required this.content, required this.status, required this.createdAt,
  });

  ChatMessage withContent(String value) => ChatMessage(
    id: id, conversationId: conversationId, senderId: senderId,
    content: value, status: status, createdAt: createdAt,
  );

  ChatMessage withStatus(String value) => ChatMessage(
    id: id, conversationId: conversationId, senderId: senderId,
    content: content, status: value, createdAt: createdAt,
  );

  factory ChatMessage.fromJson(Map<String, dynamic> json) => ChatMessage(
    id: json['id']?.toString() ?? '',
    conversationId: json['conversationId']?.toString() ?? '',
    senderId: json['senderId']?.toString() ?? '',
    content: json['content']?.toString() ?? '',
    status: json['status']?.toString() ?? 'SENT',
    createdAt: json['createdAt']?.toString() ?? json['sentAt']?.toString() ?? '',
  );
}

class ConversationSummary {
  final String id;
  final PublicUserSummary participant;
  final ChatMessage? lastMessage;
  final String? lastMessageText;
  final int unreadCount;
  final String updatedAt;

  const ConversationSummary({
    required this.id, required this.participant, this.lastMessage,
    this.lastMessageText, required this.unreadCount, required this.updatedAt,
  });

  factory ConversationSummary.fromJson(Map<String, dynamic> json) {
    final rawLast = json['lastMessage'];
    return ConversationSummary(
      id: json['id']?.toString() ?? '',
      participant: PublicUserSummary.fromJson({
        'id': json['otherUserId'],
        'name': json['otherUserName'],
        'connectId': json['otherUserConnectId'],
      }),
      lastMessage: rawLast is Map
          ? ChatMessage.fromJson(Map<String, dynamic>.from(rawLast))
          : null,
      lastMessageText: rawLast is String ? rawLast : null,
      unreadCount: (json['unreadCount'] as num?)?.toInt() ?? 0,
      updatedAt: json['lastMessageAt']?.toString() ?? json['createdAt']?.toString() ?? '',
    );
  }
}
