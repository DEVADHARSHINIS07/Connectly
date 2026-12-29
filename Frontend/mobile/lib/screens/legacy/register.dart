import 'package:flutter/material.dart';
import '../../widgets/connectly_logo.dart';

/// Legacy route retained for compatibility. Registration and OTP verification
/// are handled by AuthScreen so that both flows share the same API/session state.
class RegisterScreen extends StatelessWidget {
  final bool reset;
  const RegisterScreen({super.key, this.reset = false});

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: Text(reset ? 'Password recovery' : 'Create account')),
    body: Center(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          const ConnectlyLogo(size: 76),
          const SizedBox(height: 20),
          Text(
            reset
              ? 'Password recovery is not currently connected to this screen.'
              : 'Please use the Sign In screen to create your Connectly account and verify your email.',
            textAlign: TextAlign.center,
          ),
          const SizedBox(height: 20),
          FilledButton(onPressed: () => Navigator.of(context).pop(), child: const Text('Back')),
        ]),
      ),
    ),
  );
}
