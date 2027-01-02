import 'dart:math';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';

class TokenStorage {
  static const FlutterSecureStorage _storage =
      FlutterSecureStorage(
    aOptions: AndroidOptions(encryptedSharedPreferences: true),
    iOptions: IOSOptions(
      accessibility: KeychainAccessibility.first_unlock,
    ),
  );

  static const String _tokenKey = 'connectly_jwt_token';
  static const String _deviceIdKey = 'connectly_device_id';

  static const String _userIdKey = 'connectly_user_id';
  static const String _nameKey = 'connectly_user_name';
  static const String _emailKey = 'connectly_user_email';
  static const String _connectIdKey = 'connectly_connect_id';

  static Future<void> saveAuthData({
    required String token,
    required int userId,
    required String name,
    required String email,
    required String connectId,
  }) async {
    await _storage.write(key: _tokenKey, value: token);
    await _storage.write(key: _userIdKey, value: userId.toString());
    await _storage.write(key: _nameKey, value: name);
    await _storage.write(key: _emailKey, value: email);
    await _storage.write(key: _connectIdKey, value: connectId);
  }

  static Future<String?> getToken() async {
    return _storage.read(key: _tokenKey);
  }

  static Future<String> getOrCreateDeviceId() async {
    String? deviceId = await _storage.read(key: _deviceIdKey);

    if (deviceId != null && deviceId.isNotEmpty) {
      return deviceId;
    }

    final random = Random.secure();
    final suffix = List.generate(
      24,
      (_) => random.nextInt(16).toRadixString(16),
    ).join();

    deviceId = 'connectly-mobile-$suffix';

    await _storage.write(
      key: _deviceIdKey,
      value: deviceId,
    );

    return deviceId;
  }

  static Future<Map<String, String?>> getUserData() async {
    return {
      'userId': await _storage.read(key: _userIdKey),
      'name': await _storage.read(key: _nameKey),
      'email': await _storage.read(key: _emailKey),
      'connectId': await _storage.read(key: _connectIdKey),
    };
  }

  static Future<void> clearAuthData() async {
    await _storage.delete(key: _tokenKey);
    await _storage.delete(key: _userIdKey);
    await _storage.delete(key: _nameKey);
    await _storage.delete(key: _emailKey);
    await _storage.delete(key: _connectIdKey);

    // Device ID is intentionally retained across logout.
  }
}