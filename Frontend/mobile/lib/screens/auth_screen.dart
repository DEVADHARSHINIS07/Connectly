import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import '../storage/token_storage.dart';
import '../config/app_config.dart';
import '../models/user.dart';
import '../services/api_service.dart';
import '../theme/connectly_theme.dart';
import '../widgets/connectly_logo.dart';

class AuthScreen extends StatefulWidget {
  final ApiService api;
  final Future<void> Function(UserProfile user, String token) onAuthenticated;

  const AuthScreen({
    super.key,
    required this.api,
    required this.onAuthenticated,
  });

  @override
  State<AuthScreen> createState() => _AuthScreenState();
}

class _AuthScreenState extends State<AuthScreen> {
  bool _isRegister = false;
  bool _awaitingOtp = false;
  bool _obscurePassword = true;
  bool _busy = false;
  String? _error;
  String? _info;

  final _nameCtrl = TextEditingController();
  final _emailCtrl = TextEditingController();
  final _passwordCtrl = TextEditingController();
  final _otpCtrl = TextEditingController();

  @override
  void dispose() {
    _nameCtrl.dispose();
    _emailCtrl.dispose();
    _passwordCtrl.dispose();
    _otpCtrl.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    setState(() {
      _busy = true;
      _error = null;
      _info = null;
    });
    try {
      final email = _emailCtrl.text.trim().toLowerCase();
      if (_awaitingOtp) {
        await _post('verify-otp', {'email': email, 'otp': _otpCtrl.text.trim()});
        setState(() {
          _awaitingOtp = false;
          _isRegister = false;
          _info = 'Email verified. Sign in now.';
        });
      } else if (_isRegister) {
        await _post('register', {
          'name': _nameCtrl.text.trim(),
          'email': email,
          'password': _passwordCtrl.text,
        });
        setState(() {
          _awaitingOtp = true;
          _info = 'Enter the 6-digit code sent to your email.';
        });
      } else {
        final res = await _post(
            'login', {'email': email, 'password': _passwordCtrl.text});
        await widget.onAuthenticated(
          UserProfile.fromJson({
            'id': '${res['userId']}',
            'email': res['email'],
            'displayName': res['name'],
            'username': res['connectId'],
            'emailVerified': true,
          }),
          res['token'] as String,
        );
      }
    } on ApiException catch (e) {
      setState(() {
        if (e.message.contains('verify your email')) _awaitingOtp = true;
        _error = e.message;
      });
    } catch (e) {
      debugPrint('Auth error: $e');
      setState(() => _error = 'Unable to connect to server.');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  /// Calls /api/auth/* and accepts both JSON and plain-text replies.
  Future<Map<String, dynamic>> _post(
      String path, Map<String, String> body) async {
    final res = await http.post(
      Uri.parse('${AppConfig.apiBaseUrl}/api/auth/$path'),
      headers: {
        'Content-Type': 'application/json',
        'X-Device-Id': await TokenStorage.getOrCreateDeviceId(),
      },
      body: jsonEncode(body),
    );
    Map<String, dynamic> json = {};
    try {
      final decoded = jsonDecode(res.body);
      if (decoded is Map<String, dynamic>) json = decoded;
    } catch (_) {}
    if (res.statusCode >= 300) {
      throw ApiException(
          '${json['message'] ?? json['error'] ?? res.body}', res.statusCode, json);
    }
    return json;
  }

  InputDecoration _inputDecoration(String hint, IconData icon, {Widget? suffix}) {
    return InputDecoration(
      hintText: hint,
      hintStyle: const TextStyle(color: Color(0xFF94A3B8)),
      prefixIcon: Icon(icon, color: Colors.white70, size: 20),
      suffixIcon: suffix,
      filled: true,
      fillColor: const Color(0xBF182342),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(16),
        borderSide: const BorderSide(color: Color(0x994C6291)),
      ),
      focusedBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(16),
        borderSide: const BorderSide(color: ConnectlyTheme.brandCyan),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: Container(
        decoration: const BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: [Color(0xFF07112E), Color(0xFF09122B), Color(0xFF0A0E24)],
          ),
        ),
        child: CustomPaint(
         painter: _WavePainter(),
         child: SafeArea(
          child: Center(
            child: SingleChildScrollView(
              padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 24),
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 380),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    const ConnectlyLogo(size: 88),
                    const SizedBox(height: 8),
                    const Text(
                      AppConfig.tagline,
                      style: TextStyle(color: Colors.white70, fontSize: 13),
                    ),
                    const SizedBox(height: 14),
                    Container(
                      height: 3.5,
                      width: 64,
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(4),
                        gradient: const LinearGradient(
                          colors: [
                            ConnectlyTheme.brandCyan,
                            ConnectlyTheme.brandBlue,
                            ConnectlyTheme.brandViolet,
                          ],
                        ),
                      ),
                    ),
                    const SizedBox(height: 28),
                    if (_error != null)
                      Container(
                        width: double.infinity,
                        margin: const EdgeInsets.only(bottom: 14),
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: Colors.redAccent.withOpacity(0.18),
                          borderRadius: BorderRadius.circular(12),
                        ),
                        child: Text(_error!, style: const TextStyle(color: Colors.redAccent, fontSize: 12)),
                      ),
                    if (_info != null)
                      Container(
                        width: double.infinity,
                        margin: const EdgeInsets.only(bottom: 14),
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: ConnectlyTheme.brandCyan.withOpacity(0.14),
                          borderRadius: BorderRadius.circular(12),
                        ),
                        child: Text(_info!, style: const TextStyle(color: Colors.white, fontSize: 12)),
                      ),
                    if (_awaitingOtp) ...[
                      TextField(
                        controller: _otpCtrl,
                        keyboardType: TextInputType.number,
                        maxLength: 6,
                        style: const TextStyle(color: Colors.white, letterSpacing: 6),
                        textAlign: TextAlign.center,
                        decoration: _inputDecoration('6-digit OTP code', Icons.verified_user_outlined),
                      ),
                    ] else ...[
                      if (_isRegister) ...[
                        TextField(
                          controller: _nameCtrl,
                          style: const TextStyle(color: Colors.white),
                          decoration: _inputDecoration('Display name', Icons.person_outline),
                        ),
                        const SizedBox(height: 12),
                      ],
                      TextField(
                        controller: _emailCtrl,
                        keyboardType: TextInputType.emailAddress,
                        style: const TextStyle(color: Colors.white),
                        decoration: _inputDecoration('Email address', Icons.mail_outline),
                      ),
                      const SizedBox(height: 12),
                      TextField(
                        controller: _passwordCtrl,
                        obscureText: _obscurePassword,
                        style: const TextStyle(color: Colors.white),
                        decoration: _inputDecoration(
                          'Password',
                          Icons.lock_outline,
                          suffix: IconButton(
                            icon: Icon(
                              _obscurePassword ? Icons.visibility_off_outlined : Icons.visibility_outlined,
                              color: Colors.white70,
                              size: 20,
                            ),
                            onPressed: () => setState(() => _obscurePassword = !_obscurePassword),
                          ),
                        ),
                      ),
                    ],
                    const SizedBox(height: 16),
                    SizedBox(
                      width: double.infinity,
                      height: 52,
                      child: DecoratedBox(
                        decoration: BoxDecoration(
                          borderRadius: BorderRadius.circular(28),
                          gradient: const LinearGradient(
                            colors: [
                              ConnectlyTheme.brandCyan,
                              ConnectlyTheme.brandBlue,
                              ConnectlyTheme.brandViolet,
                            ],
                          ),
                        ),
                        child: ElevatedButton(
                          onPressed: _busy ? null : _submit,
                          style: ElevatedButton.styleFrom(
                            backgroundColor: Colors.transparent,
                            shadowColor: Colors.transparent,
                            foregroundColor: Colors.white,
                            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(28)),
                          ),
                          child: Text(
                            !_busy && !_awaitingOtp && !_isRegister
                                ? 'Sign In  →'
                                : _busy
                                ? 'Please wait…'
                                : _awaitingOtp
                                    ? 'Verify & Continue'
                                    : _isRegister
                                        ? 'Create Account'
                                        : 'Sign In',
                            style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(height: 18),
                    TextButton(
                      onPressed: () {
                        setState(() {
                          _awaitingOtp = false;
                          _isRegister = !_isRegister;
                          _error = null;
                          _info = null;
                        });
                      },
                      child: Text(
                        _awaitingOtp
                            ? 'Back to Sign In'
                            : _isRegister
                                ? 'Already have an account? Sign in'
                                : "Don't have an account? Create account",
                        style: const TextStyle(color: ConnectlyTheme.brandCyan),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
         ),
        ),
      ),
    );
  }
}

class _WavePainter extends CustomPainter {
  @override
  void paint(Canvas canvas, Size size) {
    final w = size.width, h = size.height;
    Paint fill(Rect r) => Paint()
      ..shader = const LinearGradient(
        colors: [Color(0xFF0A7CFF), Color(0xFF8B4DFF)],
      ).createShader(r);
    final top = Path()
      ..moveTo(0, 0)
      ..lineTo(w * .36, 0)
      ..quadraticBezierTo(w * .26, h * .11, 0, h * .15)
      ..close();
    final corner = Path()
      ..moveTo(w * .58, h * .04)
      ..quadraticBezierTo(w * .95, h * .04, w, h * .08)
      ..lineTo(w, h * .18)
      ..quadraticBezierTo(w * .82, h * .15, w * .58, h * .04)
      ..close();
    final bottom = Path()
      ..moveTo(0, h * .93)
      ..cubicTo(w * .25, h * .86, w * .5, h * 1.02, w, h * .9)
      ..lineTo(w, h)
      ..lineTo(0, h)
      ..close();
    for (final p in [top, corner, bottom]) {
      canvas.drawPath(p, fill(Offset.zero & size));
    }
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) => false;
}