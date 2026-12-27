class AuthResponse {
  final String token;
  final String tokenType;
  final int userId;
  final String name;
  final String email;
  final String connectId;

  AuthResponse({
    required this.token,
    required this.tokenType,
    required this.userId,
    required this.name,
    required this.email,
    required this.connectId,
  });

  factory AuthResponse.fromJson(Map<String, dynamic> json) {
    return AuthResponse(
      token: json['token'] as String,
      tokenType: json['tokenType'] as String? ?? 'Bearer',
      userId: (json['userId'] as num).toInt(),
      name: json['name'] as String,
      email: json['email'] as String,
      connectId: json['connectId'] as String,
    );
  }
}