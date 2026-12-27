import 'dart:async';
import 'package:flutter/material.dart';

/// Shows the 5-minute OTP expiry and allows a resend after 60 seconds.
class OtpTimer extends StatefulWidget {
  final Future<void> Function() onResend;
  const OtpTimer({super.key, required this.onResend});
  @override
  State<OtpTimer> createState() => _OtpTimerState();
}

class _OtpTimerState extends State<OtpTimer> {
  DateTime sentAt = DateTime.now();
  late final Timer timer = Timer.periodic(const Duration(seconds: 1), (_) => setState(() {}));

  @override
  void initState() {
    super.initState();
    timer;
  }

  @override
  void dispose() {
    timer.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final passed = DateTime.now().difference(sentAt).inSeconds;
    final left = 300 - passed;
    return Column(children: [
      Text(left > 0 ? 'Code expires in ${left ~/ 60}:${(left % 60).toString().padLeft(2, '0')}' : 'Code expired. Request a new one.'),
      TextButton(
        onPressed: passed < 60
            ? null
            : () async {
                await widget.onResend();
                if (mounted) setState(() => sentAt = DateTime.now());
              },
        child: Text(passed < 60 ? 'Resend code in ${60 - passed}s' : 'Resend code'),
      ),
    ]);
  }
}
