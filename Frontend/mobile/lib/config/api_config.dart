import 'package:flutter/foundation.dart';

class ApiConfig {
  static String get baseUrl {
    if (kIsWeb) {
      return 'http://localhost:8080';
    }

    switch (defaultTargetPlatform) {
      case TargetPlatform.android:
        return 'http://10.0.2.2:8080';

      case TargetPlatform.iOS:
        return 'http://localhost:8080';

      case TargetPlatform.windows:
        return 'http://localhost:8080';

      default:
        return 'http://localhost:8080';
    }
  }

  static const String loginEndpoint = '/api/auth/login';

  static String get loginUrl => '$baseUrl$loginEndpoint';
}