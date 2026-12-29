import 'dart:async';
import 'package:flutter/material.dart';
import '../theme/connectly_theme.dart';

/// OTP countdown: 5-minute code validity, resend enabled after 60 seconds.
class OtpTimer extends StatefulWidget {
  final Future<void> Function() onResend;
  final bool enabled;

  const OtpTimer({
    super.key,
    required this.onResend,
    this.enabled = true,
  });

  @override
  State<OtpTimer> createState() => _OtpTimerState();
}

class _OtpTimerState extends State<OtpTimer> {
  late DateTime _sentAt;
  Timer? _ticker;
  bool _resending = false;

  static const _validFor = Duration(minutes: 5);
  static const _resendAfter = Duration(seconds: 60);

  @override
  void initState() {
    super.initState();
    _sentAt = DateTime.now();
    _ticker = Timer.periodic(const Duration(seconds: 1), (_) {
      if (mounted) setState(() {});
    });
  }

  @override
  void dispose() {
    _ticker?.cancel();
    super.dispose();
  }

  Duration get _elapsed => DateTime.now().difference(_sentAt);

  bool get _canResend =>
      widget.enabled && !_resending && _elapsed >= _resendAfter;

  String get _expiryLabel {
    final left = _validFor - _elapsed;
    if (left.isNegative) return 'Code expired — request a new one';
    final m = left.inMinutes;
    final s = left.inSeconds % 60;
    return 'Code expires in ${m}:${s.toString().padLeft(2, '0')}';
  }

  String get _resendLabel {
    if (_resending) return 'Sending…';
    if (_canResend) return 'Resend code';
    final wait = _resendAfter - _elapsed;
    final s = wait.inSeconds.clamp(0, 60);
    return 'Resend in ${s}s';
  }

  Future<void> _handleResend() async {
    if (!_canResend) return;
    setState(() => _resending = true);
    try {
      await widget.onResend();
      if (mounted) {
        setState(() {
          _sentAt = DateTime.now();
          _resending = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _resending = false);
      rethrow;
    }
  }

  @override
  Widget build(BuildContext context) {
    final expired = _elapsed >= _validFor;
    return Column(
      children: [
        Text(
          _expiryLabel,
          style: TextStyle(
            color: expired ? Colors.orangeAccent : Colors.white60,
            fontSize: 12,
          ),
        ),
        const SizedBox(height: 6),
        TextButton(
          onPressed: _canResend
              ? () async {
                  try {
                    await _handleResend();
                  } catch (e) {
                    if (context.mounted) {
                      ScaffoldMessenger.of(context).showSnackBar(
                        SnackBar(content: Text('$e')),
                      );
                    }
                  }
                }
              : null,
          child: Text(
            _resendLabel,
            style: TextStyle(
              color: _canResend ? ConnectlyTheme.brandCyan : Colors.white38,
              fontWeight: FontWeight.w600,
            ),
          ),
        ),
      ],
    );
  }
}
