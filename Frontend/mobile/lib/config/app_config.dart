import 'package:flutter/foundation.dart';

class AppConfig {
  const AppConfig._();

  static const String appName = 'Connectly';
  static const String tagline = 'Chat • Connect • Belong';
  static const String _configuredApiBaseUrl = String.fromEnvironment('API_BASE_URL');

  static String get apiBaseUrl {
    if (_configuredApiBaseUrl.isNotEmpty) return _configuredApiBaseUrl;
    if (kIsWeb) return 'http://localhost:8080';
    switch (defaultTargetPlatform) {
      case TargetPlatform.android:
        return 'http://10.0.2.2:8080';
      case TargetPlatform.iOS:
      case TargetPlatform.macOS:
      case TargetPlatform.windows:
      case TargetPlatform.linux:
      case TargetPlatform.fuchsia:
        return 'http://localhost:8080';
    }
  }

  static String get wsBaseUrl {
    final base = apiBaseUrl;
    if (base.startsWith('https://')) return '${base.replaceFirst('https://', 'wss://')}/ws';
    return '${base.replaceFirst('http://', 'ws://')}/ws';
  }

  static const String sessionTokenKey = 'connectly_session_token';
  static const String themeModeKey = 'connectly_theme_mode';
  static const String themeColorKey = 'connectly_theme_color';
}
