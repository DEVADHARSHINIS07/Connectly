
import 'dart:math';

import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import '../config/app_config.dart';

class SessionStorage {
  const SessionStorage();

  static const _storage = FlutterSecureStorage(
    aOptions: AndroidOptions(encryptedSharedPreferences: true),
    iOptions: IOSOptions(accessibility: KeychainAccessibility.first_unlock),
  );

  static const String _deviceIdKey = 'connectly_device_id';

  Future<void> saveToken(String token) async {
    await _storage.write(key: AppConfig.sessionTokenKey, value: token);
  }

  Future<String?> readToken() async {
    return _storage.read(key: AppConfig.sessionTokenKey);
  }

  Future<void> clearToken() async {
    await _storage.delete(key: AppConfig.sessionTokenKey);
  }

  Future<String> getOrCreateDeviceId() async {
    final existingId = await _storage.read(key: _deviceIdKey);

    if (existingId != null && existingId.isNotEmpty) {
      return existingId;
    }

    final random = Random.secure();
    final deviceId = List<int>.generate(
      32,
      (_) => random.nextInt(256),
    ).map((value) => value.toRadixString(16).padLeft(2, '0')).join();

    await _storage.write(key: _deviceIdKey, value: deviceId);
    return deviceId;
  }

  Future<void> saveThemeColor(String colorId) async {
    await _storage.write(key: AppConfig.themeColorKey, value: colorId);
  }

  Future<String?> readThemeColor() async {
    return _storage.read(key: AppConfig.themeColorKey);
  }

  Future<void> saveThemeMode(bool isDark) async {
    await _storage.write(key: AppConfig.themeModeKey, value: isDark ? 'dark' : 'light');
  }

  Future<bool?> readThemeMode() async {
    final value = await _storage.read(key: AppConfig.themeModeKey);
    if (value == null) return null;
    return value == 'dark';
  }
}
