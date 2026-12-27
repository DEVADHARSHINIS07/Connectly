import 'package:flutter/material.dart';

import 'models/user.dart';
import 'screens/auth_screen.dart';
import 'screens/chats_screen.dart';
import 'screens/calls_screen.dart';
import 'screens/settings_screen.dart';
import 'screens/stories_screen.dart';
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
  int _tabIndex = 0;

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
      // Initialize persistent device ID
      final deviceId = await _storage.getOrCreateDeviceId();
      _api.setDeviceId(deviceId);

      // Read saved session
      final token = await _storage.readToken();
      final savedColor = await _storage.readThemeColor();
      final savedThemeMode = await _storage.readThemeMode();
      if (savedThemeMode != null) _isDark = savedThemeMode;

      if (savedColor != null) {
        _themeColor = savedColor;
      }

      // Restore authenticated session
      if (token != null && token.isNotEmpty) {
        _api.setToken(token);
        legacyApi.token = token;

        final profile = await _api.me();
        await _setupKeys(profile.id);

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

      // Keep the session unless the server rejects the token.
      if (e is ApiException && (e.statusCode == 401 || e.statusCode == 403)) {
        await _storage.clearToken();
        _api.setToken(null);
        legacyApi.token = '';
      }
    } finally {
      if (mounted) {
        setState(() {
          _bootstrapping = false;
        });
      }
    }
  }

  // A key upload failure must not log the user out.
  Future<void> _setupKeys(String id) async {
    try {
      await e2ee.setupKeys(int.parse(id));
    } catch (e) {
      debugPrint('Key setup error: $e');
    }
  }

  // Called after successful login or authentication
  Future<void> _handleAuthenticated(
    UserProfile user,
    String token,
  ) async {
    await _storage.saveToken(token);

    _api.setToken(token);
    legacyApi.token = token;
    await _setupKeys(user.id);

    _ws.connect(token);

    if (mounted) {
      setState(() {
        _user = user;
        _themeColor = user.themeColor;
        _tabIndex = 0;
      });
    }
  }

  // Logout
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

    if (mounted) {
      setState(() {
        _user = null;
        _tabIndex = 0;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final palette = ConnectlyTheme.resolvePreset(_themeColor);

    return MaterialApp(
      title: 'Connectly',
      debugShowCheckedModeBanner: false,

      // One Connectly look for every screen.
      theme: ConnectlyTheme.dark(palette.accent).copyWith(
        scaffoldBackgroundColor: const Color(0xFF07112E),
        canvasColor: const Color(0xFF07112E),
        appBarTheme: const AppBarTheme(
            backgroundColor: Color(0xFF07112E), foregroundColor: Colors.white),
        navigationBarTheme: NavigationBarThemeData(
            backgroundColor: const Color(0xFF182342),
            indicatorColor: palette.accent.withOpacity(0.35)),
        cardColor: const Color(0xFF182342),
        dialogBackgroundColor: const Color(0xFF182342),
      ),

      home: _bootstrapping
          ? const Scaffold(
              body: Center(
                child: CircularProgressIndicator(),
              ),
            )
          : _user == null
              ? AuthScreen(
                  api: _api,
                  onAuthenticated: _handleAuthenticated,
                )
              : Scaffold(
                  body: IndexedStack(
                    index: _tabIndex,
                    children: [
                      ChatsScreen(
                        api: _api,
                        ws: _ws,
                        currentUserId: _user!.id,
                      ),

                      StoriesScreen(
                        api: _api,
                      ),

                      // Built only when open, so the history is fresh.
                      _tabIndex == 2
                          ? CallsScreen(currentUserId: _user!.id)
                          : const SizedBox.shrink(),

                      SettingsScreen(
                        user: _user!,
                        api: _api,
                        activeThemeColor: _themeColor,

                        onThemeColorChanged: (color) {
                          setState(() {
                            _themeColor = color;
                          });

                          _storage.saveThemeColor(color);
                        },

                        onToggleBrightness: () {
                          setState(() {
                            _isDark = !_isDark;
                          });
                          _storage.saveThemeMode(_isDark);
                        },

                        onLogout: _handleLogout,
                      ),
                    ],
                  ),

                  bottomNavigationBar: NavigationBar(
                    selectedIndex: _tabIndex,

                    onDestinationSelected: (index) {
                      setState(() {
                        _tabIndex = index;
                      });
                    },

                    destinations: const [
                      NavigationDestination(
                        icon: Icon(Icons.chat_bubble_outline),
                        label: 'Chats',
                      ),
                      NavigationDestination(
                        icon: Icon(Icons.donut_large),
                        label: 'Status',
                      ),
                      NavigationDestination(
                        icon: Icon(Icons.call_outlined),
                        label: 'Calls',
                      ),
                      NavigationDestination(
                        icon: Icon(Icons.settings_outlined),
                        label: 'Settings',
                      ),
                    ],
                  ),
                ),
    );
  }
}