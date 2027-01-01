import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../config/app_config.dart';
import '../models/user.dart';
import '../services/api_service.dart';
import '../theme/connectly_theme.dart';
import '../widgets/connectly_logo.dart';
import 'otp_timer.dart';

/// Auth modes for the single auth surface.
enum _AuthMode { login, register, otp, forgot, reset }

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
  _AuthMode _mode = _AuthMode.login;
  bool _obscurePassword = true;
  bool _obscureNewPassword = true;
  bool _busy = false;
  String? _error;
  String? _info;

  final _nameCtrl = TextEditingController();
  final _connectIdCtrl = TextEditingController();
  final _emailCtrl = TextEditingController();
  final _passwordCtrl = TextEditingController();
  final _otpCtrl = TextEditingController();
  final _newPasswordCtrl = TextEditingController();

  final _formKey = GlobalKey<FormState>();

  @override
  void dispose() {
    _nameCtrl.dispose();
    _connectIdCtrl.dispose();
    _emailCtrl.dispose();
    _passwordCtrl.dispose();
    _otpCtrl.dispose();
    _newPasswordCtrl.dispose();
    super.dispose();
  }

  void _setMode(_AuthMode mode, {String? info, String? error}) {
    setState(() {
      _mode = mode;
      _error = error;
      _info = info;
      _busy = false;
      if (mode != _AuthMode.otp && mode != _AuthMode.reset) {
        _otpCtrl.clear();
      }
    });
  }

  String get _primaryLabel {
    if (_busy) return 'Please wait…';
    switch (_mode) {
      case _AuthMode.login:
        return 'Sign In  →';
      case _AuthMode.register:
        return 'Create Account';
      case _AuthMode.otp:
        return 'Verify & Continue';
      case _AuthMode.forgot:
        return 'Send reset code';
      case _AuthMode.reset:
        return 'Reset password';
    }
  }

  Future<void> _submit() async {
    if (_busy) return;
    final email = _emailCtrl.text.trim().toLowerCase();

    if (email.isEmpty || !email.contains('@')) {
      setState(() => _error = 'Enter a valid email address.');
      return;
    }

    setState(() {
      _busy = true;
      _error = null;
      _info = null;
    });

    try {
      switch (_mode) {
        case _AuthMode.login:
          await _doLogin(email);
        case _AuthMode.register:
          await _doRegister(email);
        case _AuthMode.otp:
          await _doVerifyOtp(email);
        case _AuthMode.forgot:
          await _doForgot(email);
        case _AuthMode.reset:
          await _doReset(email);
      }
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        if (e.message.toLowerCase().contains('verify your email')) {
          _mode = _AuthMode.otp;
          _info = 'Enter the 6-digit code sent to your email.';
        }
        _error = e.message;
      });
    } catch (e) {
      debugPrint('Auth error: $e');
      if (mounted) {
        setState(() =>
            _error = 'Unable to connect to server. Is the backend running?');
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _doLogin(String email) async {
    if (_passwordCtrl.text.isEmpty) {
      setState(() {
        _error = 'Enter your password.';
        _busy = false;
      });
      return;
    }
    final res = await widget.api.login(
      email: email,
      password: _passwordCtrl.text,
    );
    final token = res['token']?.toString();
    if (token == null || token.isEmpty) {
      throw ApiException('Login succeeded but no token was returned.', 500);
    }
    await widget.onAuthenticated(
      UserProfile.fromJson({
        'id': '${res['userId'] ?? res['id'] ?? ''}',
        'email': res['email'] ?? email,
        'displayName': res['name'] ?? res['displayName'] ?? '',
        'username': res['connectId'] ?? res['username'] ?? '',
        'emailVerified': true,
        'themeColor': res['themeColor'] ?? 'connectly',
      }),
      token,
    );
  }

  Future<void> _doRegister(String email) async {
    final name = _nameCtrl.text.trim();
    if (name.isEmpty) {
      setState(() {
        _error = 'Enter your display name.';
        _busy = false;
      });
      return;
    }
    if (_passwordCtrl.text.length < 8) {
      setState(() {
        _error = 'Password must be at least 8 characters.';
        _busy = false;
      });
      return;
    }
    final connectId = _connectIdCtrl.text.trim();
    if (!RegExp(r'^[A-Za-z0-9_]{4,20}$').hasMatch(connectId)) {
      setState(() {
        _error = 'Connect ID must be 4–20 characters (letters, numbers or underscore).';
        _busy = false;
      });
      return;
    }

    final available = await widget.api.isConnectIdAvailable(connectId);
    if (!available) {
      setState(() {
        _error = 'This Connect ID is already taken. Please choose another.';
        _busy = false;
      });
      return;
    }

    final message = await widget.api.register(
      displayName: name,
      email: email,
      password: _passwordCtrl.text,
      connectId: connectId,
    );
    if (!mounted) return;
    setState(() {
      _mode = _AuthMode.otp;
      _info = message.isNotEmpty
          ? message
          : 'Enter the 6-digit code sent to your email.';
      _error = null;
    });
  }

  Future<void> _doVerifyOtp(String email) async {
    final code = _otpCtrl.text.trim();
    if (code.length < 4) {
      setState(() {
        _error = 'Enter the verification code from your email.';
        _busy = false;
      });
      return;
    }
    final message = await widget.api.verifyOtp(email, code);
    if (!mounted) return;
    setState(() {
      _mode = _AuthMode.login;
      _info = message.isNotEmpty
          ? message
          : 'Email verified. Sign in with your password.';
      _error = null;
      _otpCtrl.clear();
    });
  }

  Future<void> _doForgot(String email) async {
    await widget.api.forgotPassword(email);
    if (!mounted) return;
    setState(() {
      _mode = _AuthMode.reset;
      _info = 'We sent a code to $email. Enter it with your new password.';
      _error = null;
    });
  }

  Future<void> _doReset(String email) async {
    final code = _otpCtrl.text.trim();
    final next = _newPasswordCtrl.text;
    if (code.length < 4) {
      setState(() {
        _error = 'Enter the reset code from your email.';
        _busy = false;
      });
      return;
    }
    if (next.length < 8) {
      setState(() {
        _error = 'New password must be at least 8 characters.';
        _busy = false;
      });
      return;
    }
    await widget.api.resetPassword(email, code, next);
    if (!mounted) return;
    setState(() {
      _mode = _AuthMode.login;
      _passwordCtrl.text = next;
      _newPasswordCtrl.clear();
      _otpCtrl.clear();
      _info = 'Password updated. Sign in with your new password.';
      _error = null;
    });
  }

  Future<void> _resendOtp() async {
    final email = _emailCtrl.text.trim().toLowerCase();
    if (email.isEmpty) return;
    await widget.api.resendOtp(email);
    if (mounted) {
      setState(() {
        _info = 'A new code was sent to $email.';
        _error = null;
      });
    }
  }

  InputDecoration _inputDecoration(
    String hint,
    IconData icon, {
    Widget? suffix,
  }) {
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
    final showName = _mode == _AuthMode.register;
    final showPassword =
        _mode == _AuthMode.login || _mode == _AuthMode.register;
    final showOtp = _mode == _AuthMode.otp || _mode == _AuthMode.reset;
    final showNewPassword = _mode == _AuthMode.reset;
    final showOtpTimer = _mode == _AuthMode.otp;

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
                padding:
                    const EdgeInsets.symmetric(horizontal: 24, vertical: 24),
                child: ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 380),
                  child: Form(
                    key: _formKey,
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        const ConnectlyLogo(size: 88),
                        const SizedBox(height: 8),
                        const Text(
                          AppConfig.tagline,
                          style:
                              TextStyle(color: Colors.white70, fontSize: 13),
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
                        Text(
                          switch (_mode) {
                            _AuthMode.login => 'Welcome back',
                            _AuthMode.register => 'Create your account',
                            _AuthMode.otp => 'Verify your email',
                            _AuthMode.forgot => 'Forgot password',
                            _AuthMode.reset => 'Set a new password',
                          },
                          style: const TextStyle(
                            color: Colors.white,
                            fontSize: 22,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                        const SizedBox(height: 20),
                        if (_error != null) _banner(_error!, isError: true),
                        if (_info != null) _banner(_info!, isError: false),
                        if (showName) ...[
                          TextField(
                            controller: _nameCtrl,
                            textCapitalization: TextCapitalization.words,
                            textInputAction: TextInputAction.next,
                            style: const TextStyle(color: Colors.white),
                            decoration: _inputDecoration(
                              'Display name',
                              Icons.person_outline,
                            ),
                          ),
                          const SizedBox(height: 12),
                          TextField(
                            controller: _connectIdCtrl,
                            autocorrect: false,
                            textCapitalization: TextCapitalization.none,
                            textInputAction: TextInputAction.next,
                            style: const TextStyle(color: Colors.white),
                            decoration: _inputDecoration(
                              'Choose your Connect ID',
                              Icons.alternate_email_rounded,
                            ).copyWith(
                              helperText: '4–20 characters • letters, numbers, underscore',
                              helperStyle: const TextStyle(
                                color: Colors.white60,
                                fontSize: 10,
                              ),
                            ),
                          ),
                          const SizedBox(height: 12),
                        ],
                        TextField(
                          controller: _emailCtrl,
                          keyboardType: TextInputType.emailAddress,
                          autocorrect: false,
                          textInputAction: TextInputAction.next,
                          enabled: _mode != _AuthMode.otp &&
                              _mode != _AuthMode.reset,
                          style: const TextStyle(color: Colors.white),
                          decoration: _inputDecoration(
                            'Email',
                            Icons.mail_outline,
                          ),
                        ),
                        if (showPassword) ...[
                          const SizedBox(height: 12),
                          TextField(
                            controller: _passwordCtrl,
                            obscureText: _obscurePassword,
                            textInputAction: _mode == _AuthMode.login
                                ? TextInputAction.done
                                : TextInputAction.next,
                            onSubmitted: (_) {
                              if (_mode == _AuthMode.login) _submit();
                            },
                            style: const TextStyle(color: Colors.white),
                            decoration: _inputDecoration(
                              'Password',
                              Icons.lock_outline,
                              suffix: IconButton(
                                icon: Icon(
                                  _obscurePassword
                                      ? Icons.visibility_off_outlined
                                      : Icons.visibility_outlined,
                                  color: Colors.white70,
                                  size: 20,
                                ),
                                onPressed: () => setState(
                                  () => _obscurePassword = !_obscurePassword,
                                ),
                              ),
                            ),
                          ),
                        ],
                        if (showOtp) ...[
                          const SizedBox(height: 12),
                          TextField(
                            controller: _otpCtrl,
                            keyboardType: TextInputType.number,
                            inputFormatters: [
                              FilteringTextInputFormatter.digitsOnly,
                              LengthLimitingTextInputFormatter(8),
                            ],
                            textInputAction: showNewPassword
                                ? TextInputAction.next
                                : TextInputAction.done,
                            onSubmitted: (_) {
                              if (!showNewPassword) _submit();
                            },
                            style: const TextStyle(
                              color: Colors.white,
                              letterSpacing: 6,
                              fontSize: 20,
                              fontWeight: FontWeight.w600,
                            ),
                            textAlign: TextAlign.center,
                            decoration: _inputDecoration(
                              '6-digit code',
                              Icons.pin_outlined,
                            ),
                          ),
                        ],
                        if (showNewPassword) ...[
                          const SizedBox(height: 12),
                          TextField(
                            controller: _newPasswordCtrl,
                            obscureText: _obscureNewPassword,
                            textInputAction: TextInputAction.done,
                            onSubmitted: (_) => _submit(),
                            style: const TextStyle(color: Colors.white),
                            decoration: _inputDecoration(
                              'New password',
                              Icons.lock_outline,
                              suffix: IconButton(
                                icon: Icon(
                                  _obscureNewPassword
                                      ? Icons.visibility_off_outlined
                                      : Icons.visibility_outlined,
                                  color: Colors.white70,
                                  size: 20,
                                ),
                                onPressed: () => setState(
                                  () => _obscureNewPassword =
                                      !_obscureNewPassword,
                                ),
                              ),
                            ),
                          ),
                        ],
                        if (showOtpTimer) ...[
                          const SizedBox(height: 12),
                          OtpTimer(
                            onResend: _resendOtp,
                            enabled: !_busy,
                          ),
                        ],
                        if (_mode == _AuthMode.login) ...[
                          Align(
                            alignment: Alignment.centerRight,
                            child: TextButton(
                              onPressed: _busy
                                  ? null
                                  : () => _setMode(
                                        _AuthMode.forgot,
                                        info:
                                            'Enter your email to receive a reset code.',
                                      ),
                              child: const Text(
                                'Forgot password?',
                                style: TextStyle(
                                  color: ConnectlyTheme.brandCyan,
                                  fontSize: 13,
                                ),
                              ),
                            ),
                          ),
                        ] else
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
                                shape: RoundedRectangleBorder(
                                  borderRadius: BorderRadius.circular(28),
                                ),
                              ),
                              child: Text(
                                _primaryLabel,
                                style: const TextStyle(
                                  fontSize: 16,
                                  fontWeight: FontWeight.w600,
                                ),
                              ),
                            ),
                          ),
                        ),
                        const SizedBox(height: 18),
                        TextButton(
                          onPressed: _busy
                              ? null
                              : () {
                                  switch (_mode) {
                                    case _AuthMode.login:
                                      _setMode(_AuthMode.register);
                                    case _AuthMode.register:
                                      _setMode(_AuthMode.login);
                                    case _AuthMode.otp:
                                      _setMode(_AuthMode.login);
                                    case _AuthMode.forgot:
                                    case _AuthMode.reset:
                                      _setMode(_AuthMode.login);
                                  }
                                },
                          child: Text(
                            switch (_mode) {
                              _AuthMode.login =>
                                "Don't have an account? Create account",
                              _AuthMode.register =>
                                'Already have an account? Sign in',
                              _AuthMode.otp => 'Back to Sign In',
                              _AuthMode.forgot || _AuthMode.reset =>
                                'Back to Sign In',
                            },
                            style: const TextStyle(
                              color: ConnectlyTheme.brandCyan,
                            ),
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
      ),
    );
  }

  Widget _banner(String text, {required bool isError}) {
    return Container(
      width: double.infinity,
      margin: const EdgeInsets.only(bottom: 14),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: isError
            ? Colors.redAccent.withValues(alpha: 0.18)
            : ConnectlyTheme.brandCyan.withValues(alpha: 0.14),
        borderRadius: BorderRadius.circular(12),
      ),
      child: Text(
        text,
        style: TextStyle(
          color: isError ? Colors.redAccent : Colors.white,
          fontSize: 12,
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
).hasMatch(connectId)) {
      setState(() {
        _error = 'Connect ID must be 4–20 characters (letters, numbers or underscore).';
        _busy = false;
      });
      return;
    }

    final available = await widget.api.isConnectIdAvailable(connectId);
    if (!available) {
      setState(() {
        _error = 'This Connect ID is already taken. Please choose another.';
        _busy = false;
      });
      return;
    }

    final message = await widget.api.register(
      displayName: name,
      email: email,
      password: _passwordCtrl.text,
      connectId: connectId,
    );
    if (!mounted) return;
    setState(() {
      _mode = _AuthMode.otp;
      _info = message.isNotEmpty
          ? message
          : 'Enter the 6-digit code sent to your email.';
      _error = null;
    });
  }

  Future<void> _doVerifyOtp(String email) async {
    final code = _otpCtrl.text.trim();
    if (code.length < 4) {
      setState(() {
        _error = 'Enter the verification code from your email.';
        _busy = false;
      });
      return;
    }
    final message = await widget.api.verifyOtp(email, code);
    if (!mounted) return;
    setState(() {
      _mode = _AuthMode.login;
      _info = message.isNotEmpty
          ? message
          : 'Email verified. Sign in with your password.';
      _error = null;
      _otpCtrl.clear();
    });
  }

  Future<void> _doForgot(String email) async {
    await widget.api.forgotPassword(email);
    if (!mounted) return;
    setState(() {
      _mode = _AuthMode.reset;
      _info = 'We sent a code to $email. Enter it with your new password.';
      _error = null;
    });
  }

  Future<void> _doReset(String email) async {
    final code = _otpCtrl.text.trim();
    final next = _newPasswordCtrl.text;
    if (code.length < 4) {
      setState(() {
        _error = 'Enter the reset code from your email.';
        _busy = false;
      });
      return;
    }
    if (next.length < 8) {
      setState(() {
        _error = 'New password must be at least 8 characters.';
        _busy = false;
      });
      return;
    }
    await widget.api.resetPassword(email, code, next);
    if (!mounted) return;
    setState(() {
      _mode = _AuthMode.login;
      _passwordCtrl.text = next;
      _newPasswordCtrl.clear();
      _otpCtrl.clear();
      _info = 'Password updated. Sign in with your new password.';
      _error = null;
    });
  }

  Future<void> _resendOtp() async {
    final email = _emailCtrl.text.trim().toLowerCase();
    if (email.isEmpty) return;
    await widget.api.resendOtp(email);
    if (mounted) {
      setState(() {
        _info = 'A new code was sent to $email.';
        _error = null;
      });
    }
  }

  InputDecoration _inputDecoration(
    String hint,
    IconData icon, {
    Widget? suffix,
  }) {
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
    final showName = _mode == _AuthMode.register;
    final showPassword =
        _mode == _AuthMode.login || _mode == _AuthMode.register;
    final showOtp = _mode == _AuthMode.otp || _mode == _AuthMode.reset;
    final showNewPassword = _mode == _AuthMode.reset;
    final showOtpTimer = _mode == _AuthMode.otp;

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
                padding:
                    const EdgeInsets.symmetric(horizontal: 24, vertical: 24),
                child: ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 380),
                  child: Form(
                    key: _formKey,
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        const ConnectlyLogo(size: 88),
                        const SizedBox(height: 8),
                        const Text(
                          AppConfig.tagline,
                          style:
                              TextStyle(color: Colors.white70, fontSize: 13),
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
                        Text(
                          switch (_mode) {
                            _AuthMode.login => 'Welcome back',
                            _AuthMode.register => 'Create your account',
                            _AuthMode.otp => 'Verify your email',
                            _AuthMode.forgot => 'Forgot password',
                            _AuthMode.reset => 'Set a new password',
                          },
                          style: const TextStyle(
                            color: Colors.white,
                            fontSize: 22,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                        const SizedBox(height: 20),
                        if (_error != null) _banner(_error!, isError: true),
                        if (_info != null) _banner(_info!, isError: false),
                        if (showName) ...[
                          TextField(
                            controller: _nameCtrl,
                            textCapitalization: TextCapitalization.words,
                            textInputAction: TextInputAction.next,
                            style: const TextStyle(color: Colors.white),
                            decoration: _inputDecoration(
                              'Display name',
                              Icons.person_outline,
                            ),
                          ),
                          const SizedBox(height: 12),
                        ],
                        TextField(
                          controller: _emailCtrl,
                          keyboardType: TextInputType.emailAddress,
                          autocorrect: false,
                          textInputAction: TextInputAction.next,
                          enabled: _mode != _AuthMode.otp &&
                              _mode != _AuthMode.reset,
                          style: const TextStyle(color: Colors.white),
                          decoration: _inputDecoration(
                            'Email',
                            Icons.mail_outline,
                          ),
                        ),
                        if (showPassword) ...[
                          const SizedBox(height: 12),
                          TextField(
                            controller: _passwordCtrl,
                            obscureText: _obscurePassword,
                            textInputAction: _mode == _AuthMode.login
                                ? TextInputAction.done
                                : TextInputAction.next,
                            onSubmitted: (_) {
                              if (_mode == _AuthMode.login) _submit();
                            },
                            style: const TextStyle(color: Colors.white),
                            decoration: _inputDecoration(
                              'Password',
                              Icons.lock_outline,
                              suffix: IconButton(
                                icon: Icon(
                                  _obscurePassword
                                      ? Icons.visibility_off_outlined
                                      : Icons.visibility_outlined,
                                  color: Colors.white70,
                                  size: 20,
                                ),
                                onPressed: () => setState(
                                  () => _obscurePassword = !_obscurePassword,
                                ),
                              ),
                            ),
                          ),
                        ],
                        if (showOtp) ...[
                          const SizedBox(height: 12),
                          TextField(
                            controller: _otpCtrl,
                            keyboardType: TextInputType.number,
                            inputFormatters: [
                              FilteringTextInputFormatter.digitsOnly,
                              LengthLimitingTextInputFormatter(8),
                            ],
                            textInputAction: showNewPassword
                                ? TextInputAction.next
                                : TextInputAction.done,
                            onSubmitted: (_) {
                              if (!showNewPassword) _submit();
                            },
                            style: const TextStyle(
                              color: Colors.white,
                              letterSpacing: 6,
                              fontSize: 20,
                              fontWeight: FontWeight.w600,
                            ),
                            textAlign: TextAlign.center,
                            decoration: _inputDecoration(
                              '6-digit code',
                              Icons.pin_outlined,
                            ),
                          ),
                        ],
                        if (showNewPassword) ...[
                          const SizedBox(height: 12),
                          TextField(
                            controller: _newPasswordCtrl,
                            obscureText: _obscureNewPassword,
                            textInputAction: TextInputAction.done,
                            onSubmitted: (_) => _submit(),
                            style: const TextStyle(color: Colors.white),
                            decoration: _inputDecoration(
                              'New password',
                              Icons.lock_outline,
                              suffix: IconButton(
                                icon: Icon(
                                  _obscureNewPassword
                                      ? Icons.visibility_off_outlined
                                      : Icons.visibility_outlined,
                                  color: Colors.white70,
                                  size: 20,
                                ),
                                onPressed: () => setState(
                                  () => _obscureNewPassword =
                                      !_obscureNewPassword,
                                ),
                              ),
                            ),
                          ),
                        ],
                        if (showOtpTimer) ...[
                          const SizedBox(height: 12),
                          OtpTimer(
                            onResend: _resendOtp,
                            enabled: !_busy,
                          ),
                        ],
                        if (_mode == _AuthMode.login) ...[
                          Align(
                            alignment: Alignment.centerRight,
                            child: TextButton(
                              onPressed: _busy
                                  ? null
                                  : () => _setMode(
                                        _AuthMode.forgot,
                                        info:
                                            'Enter your email to receive a reset code.',
                                      ),
                              child: const Text(
                                'Forgot password?',
                                style: TextStyle(
                                  color: ConnectlyTheme.brandCyan,
                                  fontSize: 13,
                                ),
                              ),
                            ),
                          ),
                        ] else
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
                                shape: RoundedRectangleBorder(
                                  borderRadius: BorderRadius.circular(28),
                                ),
                              ),
                              child: Text(
                                _primaryLabel,
                                style: const TextStyle(
                                  fontSize: 16,
                                  fontWeight: FontWeight.w600,
                                ),
                              ),
                            ),
                          ),
                        ),
                        const SizedBox(height: 18),
                        TextButton(
                          onPressed: _busy
                              ? null
                              : () {
                                  switch (_mode) {
                                    case _AuthMode.login:
                                      _setMode(_AuthMode.register);
                                    case _AuthMode.register:
                                      _setMode(_AuthMode.login);
                                    case _AuthMode.otp:
                                      _setMode(_AuthMode.login);
                                    case _AuthMode.forgot:
                                    case _AuthMode.reset:
                                      _setMode(_AuthMode.login);
                                  }
                                },
                          child: Text(
                            switch (_mode) {
                              _AuthMode.login =>
                                "Don't have an account? Create account",
                              _AuthMode.register =>
                                'Already have an account? Sign in',
                              _AuthMode.otp => 'Back to Sign In',
                              _AuthMode.forgot || _AuthMode.reset =>
                                'Back to Sign In',
                            },
                            style: const TextStyle(
                              color: ConnectlyTheme.brandCyan,
                            ),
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
      ),
    );
  }

  Widget _banner(String text, {required bool isError}) {
    return Container(
      width: double.infinity,
      margin: const EdgeInsets.only(bottom: 14),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: isError
            ? Colors.redAccent.withValues(alpha: 0.18)
            : ConnectlyTheme.brandCyan.withValues(alpha: 0.14),
        borderRadius: BorderRadius.circular(12),
      ),
      child: Text(
        text,
        style: TextStyle(
          color: isError ? Colors.redAccent : Colors.white,
          fontSize: 12,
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
