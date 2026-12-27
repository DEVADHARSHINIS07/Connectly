import 'dart:convert';
import 'dart:math';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:http/http.dart' as http;
import '../config/app_config.dart';

const storage = FlutterSecureStorage();
String token = '';

Future<String> _deviceId() async {
  var id = await storage.read(key: 'connectly_device_id');
  if (id == null || id.isEmpty) {
    final random = Random.secure();
    id = List.generate(32, (_) => random.nextInt(16).toRadixString(16)).join();
    await storage.write(key: 'connectly_device_id', value: id);
  }
  return id;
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
  try { data = text.isEmpty ? null : jsonDecode(text); } catch (_) { data = text; }
  if (response.statusCode < 200 || response.statusCode >= 300) {
    final message = data is Map
        ? data['message'] ?? data['error'] ?? 'Request failed (${response.statusCode})'
        : 'Request failed (${response.statusCode}): $data';
    throw Exception(message);
  }
  return data;
}
