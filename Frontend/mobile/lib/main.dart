import 'package:flutter/material.dart';

import 'models/user.dart';
import 'screens/auth_screen.dart';
import 'screens/home_shell.dart';
import 'services/api_service.dart';
import 'services/api.dart' as legacyApi;
import 'services/e2ee.dart' as e2ee;
import 'services/ws_service.dart';
import 'storage/session_storage.dart';
import 'theme/connectly_theme.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const ConnectlyApp());
}

class ConnectlyApp extends StatefulWidget {
  const ConnectlyApp({super.key});

  @override
  State<ConnectlyApp> createState() => _ConnectlyAppState();
}

class _ConnectlyAppState extends State<ConnectlyApp> {
  final _api = ApiService();
  final _ws = WsService();
  final _storage = const SessionStorage();

  UserProfile? _user;
  bool _bootstrapping = true;
  bool _isDark = true;
  String _themeColor = 'connectly';

  @override
  void initState() {
    super.initState();
    _bootstrap();
  }

  @override
  void dispose() {
    _ws.disconnect();
    super.dispose();
  }

  Future<void> _bootstrap() async {
    try {
      final deviceId = await _storage.getOrCreateDeviceId();
      _api.setDeviceId(deviceId);

      final token = await _storage.readToken();
      final savedColor = await _storage.readThemeColor();
      final savedThemeMode = await _storage.readThemeMode();
      if (savedThemeMode != null) _isDark = savedThemeMode;
      if (savedColor != null) _themeColor = savedColor;

      if (token != null && token.isNotEmpty) {
        _api.setToken(token);
        legacyApi.token = token;

        final profile = await _api.me();
        await _ensureE2eeSetup(profile);
        _ws.connect(token);

        if (mounted) {
          setState(() {
            _user = profile;
            _themeColor = savedColor ?? profile.themeColor;
          });
        }
      }
    } catch (e) {
      debugPrint('Connectly bootstrap error: $e');
      await _storage.clearToken();
      _api.setToken(null);
      legacyApi.token = '';
    } finally {
      if (mounted) setState(() => _bootstrapping = false);
    }
  }

  Future<void> _ensureE2eeSetup(UserProfile user) async {
    final userId = int.parse(user.id);
    final status = await e2ee.getRecoveryStatus(userId);
    if (!status.requiresPassword) {
      await e2ee.completeKeySetup(userId);
      return;
    }

    final password = await showDialog<String>(
      context: context,
      barrierDismissible: false,
      builder: (dialogContext) {
        final controller = TextEditingController();
        final confirmController = TextEditingController();
        String? error;
        bool busy = false;
        return StatefulBuilder(
          builder: (context, setDialogState) => AlertDialog(
            title: Text(status.isRestore ? 'Restore encrypted chats' : 'Create recovery password'),
            content: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(status.isRestore
                    ? 'Enter your E2EE Recovery Password to restore your existing encryption keys on this device.'
                    : 'Create a separate recovery password. It encrypts your private keys before backup. Connectly cannot read this password.'),
                const SizedBox(height: 14),
                TextField(
                  controller: controller,
                  obscureText: true,
                  decoration: const InputDecoration(labelText: 'E2EE Recovery Password'),
                ),
                if (!status.isRestore) ...[
                  const SizedBox(height: 10),
                  TextField(
                    controller: confirmController,
                    obscureText: true,
                    decoration: const InputDecoration(labelText: 'Confirm recovery password'),
                  ),
                ],
                if (error != null) ...[
                  const SizedBox(height: 10),
                  Text(error!, style: const TextStyle(color: Colors.red)),
                ],
              ],
            ),
            actions: [
              TextButton(
                onPressed: busy ? null : () => Navigator.pop(dialogContext),
                child: const Text('Cancel'),
              ),
              FilledButton(
                onPressed: busy ? null : () async {
                  final value = controller.text;
                  String? problem;
                  if (value.length < 12) {
                    problem = 'Use at least 12 characters.';
                  } else if (!status.isRestore && value != confirmController.text) {
                    problem = 'Recovery passwords do not match.';
                  }
                  if (problem != null) {
                    setDialogState(() => error = problem);
                    return;
                  }
                  setDialogState(() => busy = true);
                  Navigator.pop(dialogContext, value);
                },
                child: const Text('Continue'),
              ),
            ],
          ),
        );
      },
    );

    if (password == null) {
      throw StateError('E2EE recovery setup was cancelled.');
    }
    await e2ee.completeKeySetup(userId, recoveryPassword: password);
  }

  Future<void> _handleAuthenticated(UserProfile user, String token) async {
    await _storage.saveToken(token);
    _api.setToken(token);
    legacyApi.token = token;
    await _ensureE2eeSetup(user);
    _ws.connect(token);

    if (mounted) {
      setState(() {
        _user = user;
        _themeColor = user.themeColor;
      });
    }
  }

  Future<void> _handleLogout() async {
    try {
      await _api.logout();
    } catch (e) {
      debugPrint('Logout API error: $e');
    }

    _ws.disconnect();
    await _storage.clearToken();
    _api.setToken(null);
    legacyApi.token = '';

    if (mounted) setState(() => _user = null);
  }

  @override
  Widget build(BuildContext context) {
    final palette = ConnectlyTheme.resolvePreset(_themeColor);

    return MaterialApp(
      title: 'Connectly',
      debugShowCheckedModeBanner: false,
      theme: ConnectlyTheme.light(palette.accent),
      darkTheme: ConnectlyTheme.dark(palette.accent),
      themeMode: _isDark ? ThemeMode.dark : ThemeMode.light,
      themeAnimationDuration: const Duration(milliseconds: 280),
      themeAnimationCurve: Curves.easeInOut,
      home: _bootstrapping
          ? ConnectlySplash(isDark: _isDark)
          : _user == null
              ? AuthScreen(
                  api: _api,
                  onAuthenticated: _handleAuthenticated,
                )
              : HomeShell(
                  user: _user!,
                  api: _api,
                  ws: _ws,
                  activeThemeColor: _themeColor,
                  onThemeColorChanged: (color) {
                    setState(() => _themeColor = color);
                    _storage.saveThemeColor(color);
                  },
                  onToggleBrightness: () {
                    setState(() => _isDark = !_isDark);
                    _storage.saveThemeMode(_isDark);
                  },
                  onLogout: _handleLogout,
                ),
    );
  }
}
