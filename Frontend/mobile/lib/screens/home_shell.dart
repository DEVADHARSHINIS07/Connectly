import 'package:flutter/material.dart';
import '../models/user.dart';
import '../services/api_service.dart';
import '../services/ws_service.dart';
import '../theme/connectly_theme.dart';
import 'chats_screen.dart';
import 'contacts_screen.dart';
import 'settings_screen.dart';
import 'stories_screen.dart';

/// Authenticated home: bottom navigation + preserved tab state via [IndexedStack].
class HomeShell extends StatefulWidget {
  final UserProfile user;
  final ApiService api;
  final WsService ws;
  final String activeThemeColor;
  final ValueChanged<String> onThemeColorChanged;
  final VoidCallback onToggleBrightness;
  final Future<void> Function() onLogout;

  const HomeShell({
    super.key,
    required this.user,
    required this.api,
    required this.ws,
    required this.activeThemeColor,
    required this.onThemeColorChanged,
    required this.onToggleBrightness,
    required this.onLogout,
  });

  @override
  State<HomeShell> createState() => HomeShellState();
}

class HomeShellState extends State<HomeShell> {
  int _tabIndex = 0;
  int _chatsRefreshToken = 0;

  /// Switch tab programmatically (e.g. Contacts → Chats after starting a chat).
  void goToTab(int index) {
    if (index < 0 || index > 3) return;
    setState(() => _tabIndex = index);
  }

  void goToChats({bool refresh = false}) {
    setState(() {
      if (refresh) _chatsRefreshToken++;
      _tabIndex = 0;
    });
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;

    return Scaffold(
      body: IndexedStack(
        index: _tabIndex,
        children: [
          ChatsScreen(
            api: widget.api,
            ws: widget.ws,
            currentUserId: widget.user.id,
            refreshToken: _chatsRefreshToken,
          ),
          StoriesScreen(api: widget.api),
          ContactsScreen(
            api: widget.api,
            onConversationStarted: () => goToChats(refresh: true),
          ),
          SettingsScreen(
            user: widget.user,
            api: widget.api,
            activeThemeColor: widget.activeThemeColor,
            onThemeColorChanged: widget.onThemeColorChanged,
            onToggleBrightness: widget.onToggleBrightness,
            onLogout: widget.onLogout,
          ),
        ],
      ),
      bottomNavigationBar: Container(
        decoration: BoxDecoration(
          border: Border(
            top: BorderSide(
              color: cs.outlineVariant.withValues(alpha: 0.45),
            ),
          ),
        ),
        child: NavigationBar(
          selectedIndex: _tabIndex,
          onDestinationSelected: goToTab,
          labelBehavior: NavigationDestinationLabelBehavior.alwaysShow,
          destinations: [
            NavigationDestination(
              icon: const Icon(Icons.chat_bubble_outline_rounded),
              selectedIcon: Icon(Icons.chat_bubble_rounded, color: cs.primary),
              label: 'Chats',
            ),
            NavigationDestination(
              icon: const Icon(Icons.auto_awesome_outlined),
              selectedIcon: Icon(Icons.auto_awesome_rounded, color: cs.primary),
              label: 'Stories',
            ),
            NavigationDestination(
              icon: const Icon(Icons.people_outline_rounded),
              selectedIcon: Icon(Icons.people_rounded, color: cs.primary),
              label: 'Contacts',
            ),
            NavigationDestination(
              icon: const Icon(Icons.settings_outlined),
              selectedIcon: Icon(Icons.settings_rounded, color: cs.primary),
              label: 'Settings',
            ),
          ],
        ),
      ),
    );
  }
}

/// Compact branded splash while session is restored.
class ConnectlySplash extends StatelessWidget {
  final bool isDark;

  const ConnectlySplash({super.key, required this.isDark});

  @override
  Widget build(BuildContext context) {
    final textColor = isDark
        ? ConnectlyTheme.textPrimaryDark
        : ConnectlyTheme.textPrimaryLight;

    return Scaffold(
      body: Center(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 72,
              height: 72,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                gradient: ConnectlyTheme.brandGradient(),
              ),
              child: const Icon(
                Icons.chat_bubble_rounded,
                color: Colors.white,
                size: 34,
              ),
            ),
            const SizedBox(height: 20),
            Text(
              'Connectly',
              style: TextStyle(
                fontSize: 22,
                fontWeight: FontWeight.w700,
                color: textColor,
                letterSpacing: -0.4,
              ),
            ),
            const SizedBox(height: 8),
            Text(
              'Chat • Connect • Belong',
              style: TextStyle(
                fontSize: 13,
                color: textColor.withValues(alpha: 0.55),
              ),
            ),
            const SizedBox(height: 28),
            SizedBox(
              width: 28,
              height: 28,
              child: CircularProgressIndicator(
                strokeWidth: 2.5,
                color: ConnectlyTheme.brandCyan,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
