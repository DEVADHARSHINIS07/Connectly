import 'app_config.dart';

/// Thin compatibility layer. Prefer [AppConfig] for new code.
/// Kept so legacy [AuthService] and older imports continue to compile.
class ApiConfig {
  ApiConfig._();

  static String get baseUrl => AppConfig.apiBaseUrl;

  static const String loginEndpoint = '/api/auth/login';

  static String get loginUrl => '$baseUrl$loginEndpoint';
}
