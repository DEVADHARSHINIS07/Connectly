
import 'package:flutter/material.dart';
import '../../storage/token_storage.dart';

class HomeScreen extends StatelessWidget {
  final String name;
  final String email;
  final String connectId;

  const HomeScreen({
    super.key,
    required this.name,
    required this.email,
    required this.connectId,
  });

  Future<void> logout(BuildContext context) async {
    await TokenStorage.clearAuthData();

    if (!context.mounted) return;

    Navigator.of(context).pushNamedAndRemoveUntil(
      '/',
      (route) => false,
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Connectly'),
        actions: [
          IconButton(
            onPressed: () => logout(context),
            icon: const Icon(Icons.logout),
            tooltip: 'Logout',
          ),
        ],
      ),
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              const Icon(
                Icons.verified_user_rounded,
                size: 70,
                color: Colors.green,
              ),
              const SizedBox(height: 20),
              const Text(
                'Login Successful!',
                style: TextStyle(
                  fontSize: 25,
                  fontWeight: FontWeight.bold,
                ),
              ),
              const SizedBox(height: 25),
              Text(
                'Welcome, $name',
                style: const TextStyle(fontSize: 19),
              ),
              const SizedBox(height: 12),
              Text(email),
              const SizedBox(height: 12),
              Text(
                'Connect ID: $connectId',
                style: const TextStyle(
                  fontWeight: FontWeight.w600,
                ),
              ),
              const SizedBox(height: 35),
              const Text(
                'Your Connectly account is connected.',
                textAlign: TextAlign.center,
              ),
            ],
          ),
        ),
      ),
    );
  }
}
