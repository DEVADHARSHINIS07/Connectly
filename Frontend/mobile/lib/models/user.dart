class UserPrivacySettings {
  final String lastSeenVisibility;
  final String profilePhotoVisibility;
  final String aboutVisibility;
  final String storyVisibility;
  final bool readReceiptsEnabled;
  final bool loginAlertsEnabled;

  const UserPrivacySettings({
    this.lastSeenVisibility = 'EVERYONE',
    this.profilePhotoVisibility = 'EVERYONE',
    this.aboutVisibility = 'EVERYONE',
    this.storyVisibility = 'CONTACTS',
    this.readReceiptsEnabled = true,
    this.loginAlertsEnabled = true,
  });

  factory UserPrivacySettings.fromJson(Map<String, dynamic> json) => UserPrivacySettings(
    lastSeenVisibility: json['lastSeenVisibility']?.toString() ?? 'EVERYONE',
    profilePhotoVisibility: json['profilePhotoVisibility']?.toString() ?? 'EVERYONE',
    aboutVisibility: json['aboutVisibility']?.toString() ?? 'EVERYONE',
    storyVisibility: json['storyVisibility']?.toString() ?? 'CONTACTS',
    readReceiptsEnabled: json['readReceiptsEnabled'] as bool? ?? true,
    loginAlertsEnabled: json['loginAlertsEnabled'] as bool? ?? true,
  );
}

String _stringId(dynamic value) => value?.toString() ?? '';

class UserProfile {
  final String id;
  final String email;
  final String username;
  final String displayName;
  final String about;
  final String? avatarUrl;
  final bool emailVerified;
  final bool twoFactorEnabled;
  final bool online;
  final String lastSeenAt;
  final String themeColor;
  final bool isAdmin;
  final UserPrivacySettings privacy;

  const UserProfile({
    required this.id, required this.email, required this.username,
    required this.displayName, required this.about, this.avatarUrl,
    required this.emailVerified, required this.twoFactorEnabled,
    required this.online, required this.lastSeenAt,
    this.themeColor = 'connectly', this.isAdmin = false,
    this.privacy = const UserPrivacySettings(),
  });

  factory UserProfile.fromJson(Map<String, dynamic> json) => UserProfile(
    id: _stringId(json['id'] ?? json['userId']),
    email: json['email']?.toString() ?? '',
    username: json['username']?.toString() ?? json['connectId']?.toString() ?? '',
    displayName: json['displayName']?.toString() ?? json['name']?.toString() ?? '',
    about: json['about']?.toString() ?? '',
    avatarUrl: json['avatarUrl']?.toString(),
    emailVerified: json['emailVerified'] as bool? ?? false,
    twoFactorEnabled: json['twoFactorEnabled'] as bool? ?? false,
    online: json['online'] as bool? ?? false,
    lastSeenAt: json['lastSeenAt']?.toString() ?? '',
    themeColor: json['themeColor']?.toString() ?? 'connectly',
    isAdmin: json['isAdmin'] as bool? ?? false,
    privacy: json['privacy'] is Map
        ? UserPrivacySettings.fromJson(Map<String, dynamic>.from(json['privacy'] as Map))
        : const UserPrivacySettings(),
  );
}

class PublicUserSummary {
  final String id;
  final String username;
  final String displayName;
  final String about;
  final String? avatarUrl;
  final bool online;
  final String lastSeenAt;

  const PublicUserSummary({
    required this.id, required this.username, required this.displayName,
    required this.about, this.avatarUrl, required this.online, required this.lastSeenAt,
  });

  factory PublicUserSummary.fromJson(Map<String, dynamic> json) => PublicUserSummary(
    id: _stringId(json['id'] ?? json['otherUserId']),
    username: json['username']?.toString() ?? json['connectId']?.toString() ?? '',
    displayName: json['displayName']?.toString() ?? json['name']?.toString() ?? '',
    about: json['about']?.toString() ?? '',
    avatarUrl: json['avatarUrl']?.toString(),
    online: json['online'] as bool? ?? false,
    lastSeenAt: json['lastSeenAt']?.toString() ?? '',
  );
}

class UserSearchResult {
  final String id;
  final String name;
  final String connectId;
  const UserSearchResult({required this.id, required this.name, required this.connectId});
  factory UserSearchResult.fromJson(Map<String, dynamic> json) => UserSearchResult(
    id: _stringId(json['id']), name: json['name']?.toString() ?? '',
    connectId: json['connectId']?.toString() ?? '',
  );
}
