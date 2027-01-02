import 'dart:convert';

import 'package:http/http.dart' as http;

import '../config/app_config.dart';
import '../storage/token_storage.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

const storage = FlutterSecureStorage(
  aOptions: AndroidOptions(encryptedSharedPreferences: true),
  iOptions: IOSOptions(
    accessibility: KeychainAccessibility.first_unlock,
  ),
);

String token = '';

Future<String> _deviceId() async {
  return TokenStorage.getOrCreateDeviceId();
}

Future<dynamic> api(String path, {String method = 'GET', Object? body}) async {
  final request = http.Request(method, Uri.parse('${AppConfig.apiBaseUrl}$path'));
  request.headers.addAll({
    'Accept': 'application/json',
    'Content-Type': 'application/json',
    'X-Device-Id': await _deviceId(),
    if (token.isNotEmpty) 'Authorization': 'Bearer $token',
  });
  if (body != null) request.body = jsonEncode(body);
  final response = await http.Response.fromStream(await request.send());
  final text = utf8.decode(response.bodyBytes);
  dynamic data;
  try {
    data = text.isEmpty ? null : jsonDecode(text);
  } catch (_) {
    data = text;
  }
  if (response.statusCode < 200 || response.statusCode >= 300) {
    final message = data is Map
        ? data['message'] ?? data['error'] ?? 'Request failed (${response.statusCode})'
        : 'Request failed (${response.statusCode}): $data';
    throw Exception(message);
  }
  return data;
}