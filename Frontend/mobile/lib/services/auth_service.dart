import 'dart:convert';

import 'package:http/http.dart' as http;

import '../config/api_config.dart';
import '../models/auth_response.dart';
import '../storage/token_storage.dart';

class AuthService {
  Future<AuthResponse> login({
    required String email,
    required String password,
  }) async {
    final deviceId = await TokenStorage.getOrCreateDeviceId();

    try {
      final response = await http
          .post(
            Uri.parse(ApiConfig.loginUrl),
            headers: {
              'Content-Type': 'application/json',
              'Accept': 'application/json',
              'X-Device-Id': deviceId,
            },
            body: jsonEncode({
              'email': email.trim(),
              'password': password,
            }),
          )
          .timeout(const Duration(seconds: 20));

      final dynamic decodedBody = response.body.isNotEmpty
          ? jsonDecode(response.body)
          : null;

      if (response.statusCode >= 200 &&
          response.statusCode < 300) {
        if (decodedBody is! Map<String, dynamic>) {
          throw Exception('Invalid login response from server.');
        }

        final authResponse = AuthResponse.fromJson(decodedBody);

        await TokenStorage.saveAuthData(
          token: authResponse.token,
          userId: authResponse.userId,
          name: authResponse.name,
          email: authResponse.email,
          connectId: authResponse.connectId,
        );

        return authResponse;
      }

      String message = 'Login failed. Please try again.';

      if (decodedBody is Map<String, dynamic>) {
        message = decodedBody['message']?.toString() ??
            decodedBody['error']?.toString() ??
            message;
      } else if (decodedBody is String &&
          decodedBody.isNotEmpty) {
        message = decodedBody;
      }

      throw Exception(message);
    } on http.ClientException {
      throw Exception(
        'Cannot connect to Connectly server. Check your backend and network.',
      );
    } on FormatException {
      throw Exception('Invalid response received from server.');
    } on Exception {
      rethrow;
    } catch (_) {
      throw Exception(
        'Something went wrong. Please try again.',
      );
    }
  }
}