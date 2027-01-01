import 'dart:convert';
import 'package:http/http.dart' as http;
import '../config/app_config.dart';
import '../models/message.dart';
import '../models/story.dart';
import '../models/user.dart';

class ApiException implements Exception {
  final String message;
  final int statusCode;
  final Map<String, dynamic> data;
  ApiException(this.message, this.statusCode, [this.data = const {}]);
  @override
  String toString() => message;
}

class ApiService {
  String? _token;
  String? _deviceId;
  void setToken(String? token) => _token = token;
  void setDeviceId(String deviceId) => _deviceId = deviceId;

  Map<String, String> _headers() => {
    'Content-Type': 'application/json',
    'Accept': 'application/json',
    if (_deviceId != null && _deviceId!.isNotEmpty) 'X-Device-Id': _deviceId!,
    if (_token != null && _token!.isNotEmpty) 'Authorization': 'Bearer $_token',
  };

  Future<dynamic> _request(String method, String path, {Map<String, dynamic>? body}) async {
    final uri = Uri.parse('${AppConfig.apiBaseUrl}$path');
    final headers = _headers();
    final encoded = body == null ? null : jsonEncode(body);
    late http.Response response;
    switch (method) {
      case 'POST': response = await http.post(uri, headers: headers, body: encoded); break;
      case 'PUT': response = await http.put(uri, headers: headers, body: encoded); break;
      case 'PATCH': response = await http.patch(uri, headers: headers, body: encoded); break;
      case 'DELETE': response = await http.delete(uri, headers: headers); break;
      default: response = await http.get(uri, headers: headers);
    }
    dynamic data;
    if (response.body.isNotEmpty) {
      try { data = jsonDecode(response.body); } catch (_) { data = response.body; }
    }
    if (response.statusCode < 200 || response.statusCode >= 300) {
      final map = data is Map ? Map<String, dynamic>.from(data) : <String, dynamic>{};
      final message = map['message']?.toString() ?? map['error']?.toString() ??
          (data is String && data.isNotEmpty ? data : 'Request failed (${response.statusCode})');
      throw ApiException(message, response.statusCode, map);
    }
    return data;
  }

  Map<String, dynamic> _map(dynamic value) =>
      value is Map ? Map<String, dynamic>.from(value) : <String, dynamic>{};

  Future<UserProfile> me() async =>
      UserProfile.fromJson(_map(await _request('GET', '/api/users/me')));

  Future<Map<String, dynamic>> login({required String email, required String password}) async =>
      _map(await _request('POST', '/api/auth/login', body: {
        'email': email.trim().toLowerCase(), 'password': password,
      }));

  /// Register with name, email, password and a user-chosen Connect ID.
  Future<String> register({
    required String displayName,
    required String email,
    required String password,
    required String connectId,
  }) async {
    final body = <String, dynamic>{
      'name': displayName.trim(),
      'email': email.trim().toLowerCase(),
      'password': password,
      'connectId': connectId.trim(),
    };
    final result = await _request('POST', '/api/auth/register', body: body);
    return result?.toString() ?? 'Registration successful. Verify your email.';
  }

  Future<bool> isConnectIdAvailable(String connectId) async {
    final result = _map(await _request(
      'GET',
      '/api/auth/connect-id/availability/${Uri.encodeComponent(connectId.trim())}',
    ));
    return result['available'] == true;
  }

  Future<String> verifyOtp(String email, String code) async {
    final result = await _request('POST', '/api/auth/verify-otp', body: {
      'email': email.trim().toLowerCase(), 'otp': code.trim(),
    });
    return result?.toString() ?? 'Email verified successfully.';
  }

  Future<void> resendOtp(String email) async {
    await _request('POST', '/api/auth/resend-otp', body: {'email': email.trim().toLowerCase()});
  }

  Future<void> forgotPassword(String email) async {
    await _request('POST', '/api/auth/forgot-password', body: {'email': email.trim().toLowerCase()});
  }

  Future<void> resetPassword(String email, String otp, String newPassword) async {
    await _request('POST', '/api/auth/reset-password', body: {
      'email': email.trim().toLowerCase(), 'otp': otp.trim(), 'newPassword': newPassword,
    });
  }

  Future<void> logout() async { await _request('POST', '/api/account/logout'); }

  Future<List<ConversationSummary>> getConversations() async {
    final result = await _request('GET', '/api/chat/conversations');
    final items = result is List ? result : const [];
    return items.map((e) => ConversationSummary.fromJson(_map(e))).toList();
  }

  Future<ConversationSummary> createConversation(String receiverId) async =>
      ConversationSummary.fromJson(_map(await _request('POST', '/api/chat/conversations/$receiverId')));

  Future<Map<String, dynamic>> getPresence(String conversationId) async =>
      _map(await _request('GET', '/api/presence/conversations/$conversationId'));

  Future<List<ChatMessage>> getMessages(String conversationId) async {
    final result = await _request('GET', '/api/chat/conversations/$conversationId/messages');
    final items = result is List ? result : const [];
    return items.map((e) => ChatMessage.fromJson(_map(e))).toList();
  }

  Future<List<StoryItem>> getStories() async {
    final result = await _request('GET', '/api/stories/feed');
    final items = result is List ? result : const [];
    return items.map((e) => StoryItem.fromJson(_map(e))).toList();
  }

  Future<List<StoryItem>> getMyStories() async {
    final result = await _request('GET', '/api/stories/me');
    final items = result is List ? result : const [];
    return items.map((e) => StoryItem.fromJson(_map(e))).toList();
  }

  Future<StoryItem> createTextStory(String text) async {
    final request = http.MultipartRequest('POST', Uri.parse('${AppConfig.apiBaseUrl}/api/stories'));
    request.headers.addAll({
      'Accept': 'application/json',
      if (_token != null && _token!.isNotEmpty) 'Authorization': 'Bearer $_token',
      if (_deviceId != null && _deviceId!.isNotEmpty) 'X-Device-Id': _deviceId!,
    });
    request.fields['text'] = text.trim();
    final streamed = await request.send();
    final response = await http.Response.fromStream(streamed);
    dynamic data;
    try { data = response.body.isEmpty ? null : jsonDecode(response.body); }
    catch (_) { data = response.body; }
    if (response.statusCode < 200 || response.statusCode >= 300) {
      final map = data is Map ? Map<String, dynamic>.from(data) : <String, dynamic>{};
      throw ApiException(map['message']?.toString() ?? map['error']?.toString() ?? 'Story creation failed (${response.statusCode})', response.statusCode, map);
    }
    return StoryItem.fromJson(_map(data));
  }

  Future<void> markStoryViewed(String storyId) async {
    await _request('POST', '/api/stories/$storyId/view');
  }

  Future<UserSearchResult> searchByConnectId(String connectId) async =>
      UserSearchResult.fromJson(_map(await _request(
        'GET', '/api/connect-id/search/${Uri.encodeComponent(connectId.trim())}',
      )));

  Future<String> getMyConnectId() async =>
      _map(await _request('GET', '/api/connect-id/me'))['connectId']?.toString() ?? '';

  Future<List<Map<String, dynamic>>> getSessions() async {
    final result = await _request('GET', '/api/account/sessions');
    final items = result is List ? result : const [];
    return items.map((e) => _map(e)).toList();
  }

  Future<void> revokeSession(String sessionId) async {
    await _request('DELETE', '/api/account/sessions/$sessionId');
  }

  Future<void> changePassword(String currentPassword, String newPassword) async {
    await _request('POST', '/api/account/change-password', body: {
      'currentPassword': currentPassword,
      'newPassword': newPassword,
    });
  }

  Future<void> deleteAccount(String password) async {
    await _request('POST', '/api/account/delete', body: {'password': password});
  }
}
