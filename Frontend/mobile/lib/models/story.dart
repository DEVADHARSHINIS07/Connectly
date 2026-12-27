class StoryItem {
  final String id;
  final String authorId;
  final String authorName;
  final String authorUsername;
  final String? authorAvatarUrl;
  final String mediaType;
  final String? mediaUrl;
  final String caption;
  final String privacy;
  final String createdAt;
  final String expiresAt;
  final int viewerCount;
  final bool viewed;

  const StoryItem({
    required this.id, required this.authorId, required this.authorName,
    required this.authorUsername, this.authorAvatarUrl, required this.mediaType,
    this.mediaUrl, required this.caption, required this.privacy,
    required this.createdAt, required this.expiresAt, required this.viewerCount,
    this.viewed = false,
  });

  factory StoryItem.fromJson(Map<String, dynamic> json) => StoryItem(
    id: json['id']?.toString() ?? '',
    authorId: (json['authorId'] ?? json['ownerId'])?.toString() ?? '',
    authorName: json['authorName']?.toString() ?? json['ownerName']?.toString() ?? '',
    authorUsername: json['authorUsername']?.toString() ?? '',
    authorAvatarUrl: json['authorAvatarUrl']?.toString(),
    mediaType: json['contentType']?.toString() ?? (json['hasMedia'] == true ? 'MEDIA' : 'TEXT'),
    mediaUrl: json['hasMedia'] == true ? '/api/stories/${json['id']}/media' : null,
    caption: json['caption']?.toString() ?? json['text']?.toString() ?? '',
    privacy: json['privacy']?.toString() ?? 'CONTACTS',
    createdAt: json['createdAt']?.toString() ?? '',
    expiresAt: json['expiresAt']?.toString() ?? '',
    viewerCount: (json['viewerCount'] as num?)?.toInt() ?? 0,
    viewed: json['viewed'] as bool? ?? false,
  );
}
