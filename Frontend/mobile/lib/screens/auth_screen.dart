import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../config/app_config.dart';
import '../models/user.dart';
import '../services/api_service.dart';
import '../theme/connectly_theme.dart';
import '../widgets/connectly_logo.dart';
import 'otp_timer.dart';

enum _AuthMode {
  login,
  register,
  otp,
  forgot,
  reset,
}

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

  bool _busy = false;
  bool _obscurePassword = true;
  bool _obscureNewPassword = true;

  String? _error;
  String? _info;

  final _nameCtrl = TextEditingController();
  final _connectIdCtrl = TextEditingController();
  final _emailCtrl = TextEditingController();
  final _passwordCtrl = TextEditingController();
  final _otpCtrl = TextEditingController();
  final _newPasswordCtrl = TextEditingController();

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

  String get _email => _emailCtrl.text.trim().toLowerCase();

  bool get _showPassword =>
      _mode == _AuthMode.login || _mode == _AuthMode.register;

  bool get _showOtp => _mode == _AuthMode.otp || _mode == _AuthMode.reset;

  bool get _showOtpTimer => _mode == _AuthMode.otp;

  String get _primaryLabel {
    if (_busy) return 'Please wait...';

    switch (_mode) {
      case _AuthMode.login:
        return 'Sign In  →';
      case _AuthMode.register:
        return 'Create Account';
      case _AuthMode.otp:
        return 'Verify & Continue';
      case _AuthMode.forgot:
        return 'Send Reset Code';
      case _AuthMode.reset:
        return 'Reset Password';
    }
  }

  String get _heading {
    switch (_mode) {
      case _AuthMode.login:
        return 'Welcome back';
      case _AuthMode.register:
        return 'Create your account';
      case _AuthMode.otp:
        return 'Verify your email';
      case _AuthMode.forgot:
        return 'Forgot password';
      case _AuthMode.reset:
        return 'Set a new password';
    }
  }

  void _setMode(
    _AuthMode mode, {
    String? info,
    String? error,
  }) {
    if (!mounted) return;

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

  bool _validateEmail() {
    if (_email.isEmpty ||
        !RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$').hasMatch(_email)) {
      setState(() {
        _error = 'Enter a valid email address.';
      });
      return false;
    }

    return true;
  }

  Future<void> _submit() async {
    if (_busy) return;
    if (!_validateEmail()) return;

    setState(() {
      _busy = true;
      _error = null;
      _info = null;
    });

    try {
      switch (_mode) {
        case _AuthMode.login:
          await _doLogin();
          break;
        case _AuthMode.register:
          await _doRegister();
          break;
        case _AuthMode.otp:
          await _doVerifyOtp();
          break;
        case _AuthMode.forgot:
          await _doForgot();
          break;
        case _AuthMode.reset:
          await _doReset();
          break;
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
      debugPrint('Connectly Auth Error: $e');

      if (mounted) {
        setState(() {
          _error = 'Unable to connect to server. Please try again.';
        });
      }
    } finally {
      if (mounted) {
        setState(() {
          _busy = false;
        });
      }
    }
  }

  Future<void> _doLogin() async {
    if (_passwordCtrl.text.isEmpty) {
      setState(() {
        _error = 'Enter your password.';
      });
      return;
    }

    final res = await widget.api.login(
      email: _email,
      password: _passwordCtrl.text,
    );

    final token = res['token']?.toString();

    if (token == null || token.isEmpty) {
      throw ApiException(
        'Login succeeded but no token was returned.',
        500,
      );
    }

    final user = UserProfile.fromJson({
      'id': '${res['userId'] ?? res['id'] ?? ''}',
      'email': res['email'] ?? _email,
      'displayName': res['name'] ?? res['displayName'] ?? '',
      'username': res['connectId'] ?? res['username'] ?? '',
      'emailVerified': true,
      'themeColor': res['themeColor'] ?? 'connectly',
    });

    await widget.onAuthenticated(user, token);
  }

  Future<void> _doRegister() async {
    final name = _nameCtrl.text.trim();
    final connectId = _connectIdCtrl.text.trim();

    if (name.isEmpty) {
      setState(() {
        _error = 'Enter your display name.';
      });
      return;
    }

    if (_passwordCtrl.text.length < 8) {
      setState(() {
        _error = 'Password must be at least 8 characters.';
      });
      return;
    }

    if (!RegExp(r'^[A-Za-z0-9_]{4,20}$').hasMatch(connectId)) {
      setState(() {
        _error =
            'Connect ID must be 4–20 characters (letters, numbers or underscore).';
      });
      return;
    }

    final available = await widget.api.isConnectIdAvailable(connectId);

    if (!available) {
      setState(() {
        _error = 'This Connect ID is already taken. Please choose another.';
      });
      return;
    }

    final message = await widget.api.register(
      displayName: name,
      email: _email,
      password: _passwordCtrl.text,
      connectId: connectId,
    );

    if (!mounted) return;

    _setMode(
      _AuthMode.otp,
      info: message.isNotEmpty
          ? message
          : 'Enter the 6-digit code sent to your email.',
    );
  }

  Future<void> _doVerifyOtp() async {
    final code = _otpCtrl.text.trim();

    if (code.length != 6) {
      setState(() {
        _error = 'Enter the 6-digit verification code.';
      });
      return;
    }

    final message = await widget.api.verifyOtp(_email, code);

    if (!mounted) return;

    _setMode(
      _AuthMode.login,
      info: message.isNotEmpty
          ? message
          : 'Email verified. Sign in with your password.',
    );

    _otpCtrl.clear();
  }

  Future<void> _doForgot() async {
    await widget.api.forgotPassword(_email);

    if (!mounted) return;

    _setMode(
      _AuthMode.reset,
      info:
          'We sent a reset code to $_email. Enter the code and your new password.',
    );
  }

  Future<void> _doReset() async {
    final code = _otpCtrl.text.trim();
    final newPassword = _newPasswordCtrl.text;

    if (code.length < 4) {
      setState(() {
        _error = 'Enter the reset code from your email.';
      });
      return;
    }

    if (newPassword.length < 8) {
      setState(() {
        _error = 'New password must be at least 8 characters.';
      });
      return;
    }

    await widget.api.resetPassword(
      _email,
      code,
      newPassword,
    );

    if (!mounted) return;

    _passwordCtrl.text = newPassword;
    _newPasswordCtrl.clear();
    _otpCtrl.clear();

    _setMode(
      _AuthMode.login,
      info: 'Password updated successfully. Sign in with your new password.',
    );
  }

  Future<void> _resendOtp() async {
    if (_busy) return;

    if (_email.isEmpty) {
      setState(() {
        _error = 'Email address is missing.';
      });
      return;
    }

    try {
      setState(() {
        _busy = true;
        _error = null;
      });

      await widget.api.resendOtp(_email);

      if (!mounted) return;

      setState(() {
        _info = 'A new code was sent to $_email.';
      });
    } catch (e) {
      if (!mounted) return;

      setState(() {
        _error = 'Unable to resend code. Please try again.';
      });
    } finally {
      if (mounted) {
        setState(() {
          _busy = false;
        });
      }
    }
  }

  InputDecoration _inputDecoration(
    String hint,
    IconData icon, {
    Widget? suffix,
    String? helper,
  }) {
    return InputDecoration(
      hintText: hint,
      hintStyle: const TextStyle(
        color: Color(0xFF94A3B8),
      ),
      prefixIcon: Icon(
        icon,
        color: Colors.white70,
        size: 20,
      ),
      suffixIcon: suffix,
      helperText: helper,
      helperStyle: const TextStyle(
        color: Colors.white60,
        fontSize: 10,
      ),
      filled: true,
      fillColor: const Color(0xBF182342),
      contentPadding: const EdgeInsets.symmetric(
        horizontal: 16,
        vertical: 17,
      ),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(16),
        borderSide: const BorderSide(
          color: Color(0x994C6291),
        ),
      ),
      focusedBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(16),
        borderSide: const BorderSide(
          color: ConnectlyTheme.brandCyan,
          width: 1.5,
        ),
      ),
    );
  }

  Widget _textField({
    required TextEditingController controller,
    required String hint,
    required IconData icon,
    TextInputType? keyboardType,
    TextInputAction? textInputAction,
    bool obscure = false,
    bool enabled = true,
    List<TextInputFormatter>? inputFormatters,
    TextCapitalization textCapitalization = TextCapitalization.none,
    Widget? suffix,
    String? helper,
    void Function(String)? onSubmitted,
  }) {
    return TextField(
      controller: controller,
      keyboardType: keyboardType,
      textInputAction: textInputAction,
      obscureText: obscure,
      enabled: enabled,
      autocorrect: false,
      textCapitalization: textCapitalization,
      inputFormatters: inputFormatters,
      onSubmitted: onSubmitted,
      style: const TextStyle(color: Colors.white),
      decoration: _inputDecoration(
        hint,
        icon,
        suffix: suffix,
        helper: helper,
      ),
    );
  }

  Widget _passwordSuffix({
    required bool obscure,
    required VoidCallback onPressed,
  }) {
    return IconButton(
      onPressed: onPressed,
      icon: Icon(
        obscure ? Icons.visibility_off_outlined : Icons.visibility_outlined,
        color: Colors.white70,
        size: 20,
      ),
    );
  }

  Widget _banner(
    String text, {
    required bool isError,
  }) {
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

  Widget _primaryButton() {
    return SizedBox(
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
            disabledBackgroundColor: Colors.transparent,
            shadowColor: Colors.transparent,
            foregroundColor: Colors.white,
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(28),
            ),
          ),
          child: _busy
              ? const SizedBox(
                  height: 21,
                  width: 21,
                  child: CircularProgressIndicator(
                    strokeWidth: 2,
                    color: Colors.white,
                  ),
                )
              : Text(
                  _primaryLabel,
                  style: const TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.w600,
                  ),
                ),
        ),
      ),
    );
  }

  Widget _modeSwitch() {
    String label;

    switch (_mode) {
      case _AuthMode.login:
        label = "Don't have an account? Create account";
        break;
      case _AuthMode.register:
        label = 'Already have an account? Sign in';
        break;
      case _AuthMode.otp:
        label = 'Back to Sign In';
        break;
      case _AuthMode.forgot:
      case _AuthMode.reset:
        label = 'Back to Sign In';
        break;
    }

    return TextButton(
      onPressed: _busy
          ? null
          : () {
              if (_mode == _AuthMode.login) {
                _setMode(_AuthMode.register);
              } else {
                _setMode(_AuthMode.login);
              }
            },
      child: Text(
        label,
        style: const TextStyle(
          color: ConnectlyTheme.brandCyan,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final showName = _mode == _AuthMode.register;
    final showConnectId = _mode == _AuthMode.register;
    final showNewPassword = _mode == _AuthMode.reset;

    return Scaffold(
      body: Container(
        decoration: const BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topCenter,
            end: Alignment.bottomCenter,
            colors: [
              Color(0xFF07112E),
              Color(0xFF09122B),
              Color(0xFF0A0E24),
            ],
          ),
        ),
        child: CustomPaint(
          painter: _WavePainter(),
          child: SafeArea(
            child: Center(
              child: SingleChildScrollView(
                padding: const EdgeInsets.symmetric(
                  horizontal: 24,
                  vertical: 24,
                ),
                child: ConstrainedBox(
                  constraints: const BoxConstraints(
                    maxWidth: 380,
                  ),
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      const ConnectlyLogo(size: 88),
                      const SizedBox(height: 8),
                      const Text(
                        AppConfig.tagline,
                        style: TextStyle(
                          color: Colors.white70,
                          fontSize: 13,
                        ),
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
                        _heading,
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
                        _textField(
                          controller: _nameCtrl,
                          hint: 'Display name',
                          icon: Icons.person_outline,
                          textCapitalization: TextCapitalization.words,
                          textInputAction: TextInputAction.next,
                        ),
                        const SizedBox(height: 12),
                      ],
                      if (showConnectId) ...[
                        _textField(
                          controller: _connectIdCtrl,
                          hint: 'Choose your Connect ID',
                          icon: Icons.alternate_email_rounded,
                          textInputAction: TextInputAction.next,
                          helper:
                              '4–20 characters • letters, numbers, underscore',
                        ),
                        const SizedBox(height: 12),
                      ],
                      _textField(
                        controller: _emailCtrl,
                        hint: 'Email address',
                        icon: Icons.mail_outline,
                        keyboardType: TextInputType.emailAddress,
                        textInputAction: TextInputAction.next,
                        enabled:
                            _mode != _AuthMode.otp && _mode != _AuthMode.reset,
                      ),
                      if (_showPassword) ...[
                        const SizedBox(height: 12),
                        _textField(
                          controller: _passwordCtrl,
                          hint: 'Password',
                          icon: Icons.lock_outline,
                          obscure: _obscurePassword,
                          textInputAction: TextInputAction.done,
                          onSubmitted: (_) {
                            if (_mode == _AuthMode.login) {
                              _submit();
                            }
                          },
                          suffix: _passwordSuffix(
                            obscure: _obscurePassword,
                            onPressed: () {
                              setState(() {
                                _obscurePassword = !_obscurePassword;
                              });
                            },
                          ),
                        ),
                      ],
                      if (_showOtp) ...[
                        const SizedBox(height: 12),
                        _textField(
                          controller: _otpCtrl,
                          hint: '6-digit code',
                          icon: Icons.pin_outlined,
                          keyboardType: TextInputType.number,
                          textInputAction: showNewPassword
                              ? TextInputAction.next
                              : TextInputAction.done,
                          inputFormatters: [
                            FilteringTextInputFormatter.digitsOnly,
                            LengthLimitingTextInputFormatter(8),
                          ],
                          onSubmitted: (_) {
                            if (!showNewPassword) {
                              _submit();
                            }
                          },
                        ),
                      ],
                      if (showNewPassword) ...[
                        const SizedBox(height: 12),
                        _textField(
                          controller: _newPasswordCtrl,
                          hint: 'New password',
                          icon: Icons.lock_outline,
                          obscure: _obscureNewPassword,
                          textInputAction: TextInputAction.done,
                          onSubmitted: (_) => _submit(),
                          suffix: _passwordSuffix(
                            obscure: _obscureNewPassword,
                            onPressed: () {
                              setState(() {
                                _obscureNewPassword = !_obscureNewPassword;
                              });
                            },
                          ),
                        ),
                      ],
                      if (_showOtpTimer) ...[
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
                                : () {
                                    _setMode(
                                      _AuthMode.forgot,
                                      info:
                                          'Enter your email to receive a reset code.',
                                    );
                                  },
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
                      _primaryButton(),
                      const SizedBox(height: 18),
                      _modeSwitch(),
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
    final w = size.width;
    final h = size.height;

    Paint fill(Rect rect) {
      return Paint()
        ..shader = const LinearGradient(
          colors: [
            Color(0xFF0A7CFF),
            Color(0xFF8B4DFF),
          ],
        ).createShader(rect);
    }

    final top = Path()
      ..moveTo(0, 0)
      ..lineTo(w * .36, 0)
      ..quadraticBezierTo(
        w * .26,
        h * .11,
        0,
        h * .15,
      )
      ..close();

    final corner = Path()
      ..moveTo(w * .58, h * .04)
      ..quadraticBezierTo(
        w * .95,
        h * .04,
        w,
        h * .08,
      )
      ..lineTo(w, h * .18)
      ..quadraticBezierTo(
        w * .82,
        h * .15,
        w * .58,
        h * .04,
      )
      ..close();

    final bottom = Path()
      ..moveTo(0, h * .93)
      ..cubicTo(
        w * .25,
        h * .86,
        w * .5,
        h * 1.02,
        w,
        h * .9,
      )
      ..lineTo(w, h)
      ..lineTo(0, h)
      ..close();

    final paint = fill(Offset.zero & size);

    for (final path in [top, corner, bottom]) {
      canvas.drawPath(path, paint);
    }
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) {
    return false;
  }
}
