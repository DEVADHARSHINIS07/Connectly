import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../models/user.dart';
import '../services/api_service.dart';
import '../theme/connectly_theme.dart';
import '../widgets/avatar_badge.dart';

class SettingsScreen extends StatefulWidget {
  final UserProfile user;
  final ApiService api;
  final String activeThemeColor;
  final ValueChanged<String> onThemeColorChanged;
  final VoidCallback onToggleBrightness;
  final Future<void> Function() onLogout;

  const SettingsScreen({
    super.key,
    required this.user,
    required this.api,
    required this.activeThemeColor,
    required this.onThemeColorChanged,
    required this.onToggleBrightness,
    required this.onLogout,
  });

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  late Future<List<Map<String, dynamic>>> _sessions;
  late UserProfile _profile;
  String _connectId = '';
  bool _loadingProfile = true;

  @override
  void initState() {
    super.initState();
    _profile = widget.user;
    _connectId = widget.user.username;
    _sessions = widget.api.getSessions();
    _loadProfile();
  }

  @override
  void didUpdateWidget(covariant SettingsScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.user.id != widget.user.id) {
      _profile = widget.user;
      _connectId = widget.user.username;
      _loadProfile();
    }
  }

  Future<void> _loadProfile() async {
    setState(() => _loadingProfile = true);
    try {
      final me = await widget.api.me();
      String connectId = me.username;
      if (connectId.isEmpty) {
        connectId = await widget.api.getMyConnectId();
      }
      if (!mounted) return;
      setState(() {
        _profile = me;
        _connectId = connectId;
        _loadingProfile = false;
      });
    } catch (e) {
      debugPrint('Profile load error: $e');
      if (!mounted) return;
      // Fall back to Connect ID endpoint only.
      try {
        final id = await widget.api.getMyConnectId();
        if (mounted) {
          setState(() {
            _connectId = id.isNotEmpty ? id : _connectId;
            _loadingProfile = false;
          });
        }
      } catch (_) {
        if (mounted) setState(() => _loadingProfile = false);
      }
    }
  }

  void _reloadSessions() =>
      setState(() => _sessions = widget.api.getSessions());

  Future<void> _copyConnectId() async {
    if (_connectId.isEmpty) return;
    await Clipboard.setData(ClipboardData(text: _connectId));
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(content: Text('Connectly ID copied')),
    );
  }

  Future<void> _revoke(String id) async {
    try {
      await widget.api.revokeSession(id);
      _reloadSessions();
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Device session revoked.')),
        );
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text('$e')));
      }
    }
  }

  Future<void> _changePassword() async {
    final current = TextEditingController();
    final next = TextEditingController();
    final formKey = GlobalKey<FormState>();
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Change password'),
        content: Form(
          key: formKey,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextFormField(
                controller: current,
                obscureText: true,
                decoration:
                    const InputDecoration(labelText: 'Current password'),
                validator: (v) =>
                    (v == null || v.isEmpty) ? 'Enter current password' : null,
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: next,
                obscureText: true,
                decoration: const InputDecoration(labelText: 'New password'),
                validator: (v) => (v == null || v.length < 8 || v.length > 72)
                    ? 'Use 8 to 72 characters'
                    : null,
              ),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialogContext, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () {
              if (formKey.currentState!.validate()) {
                Navigator.pop(dialogContext, true);
              }
            },
            child: const Text('Update'),
          ),
        ],
      ),
    );
    if (confirmed == true) {
      try {
        await widget.api.changePassword(current.text, next.text);
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
            const SnackBar(
              content: Text(
                  'Password changed. Other sessions were signed out.'),
            ),
          );
        }
        await widget.onLogout();
      } catch (e) {
        if (mounted) {
          ScaffoldMessenger.of(context)
              .showSnackBar(SnackBar(content: Text('$e')));
        }
      }
    }
    current.dispose();
    next.dispose();
  }

  Future<void> _deleteAccount() async {
    final password = TextEditingController();
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Delete account?'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Text(
              'This will deactivate your Connectly account. This action cannot be undone.',
            ),
            const SizedBox(height: 16),
            TextField(
              controller: password,
              obscureText: true,
              decoration:
                  const InputDecoration(labelText: 'Confirm with password'),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(dialogContext, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: Colors.redAccent),
            onPressed: () => Navigator.pop(dialogContext, true),
            child: const Text('Delete'),
          ),
        ],
      ),
    );
    if (confirmed == true) {
      try {
        await widget.api.deleteAccount(password.text);
        if (mounted) await widget.onLogout();
      } catch (e) {
        if (mounted) {
          ScaffoldMessenger.of(context)
              .showSnackBar(SnackBar(content: Text('$e')));
        }
      }
    }
    password.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final cs = theme.colorScheme;
    final isDark = theme.brightness == Brightness.dark;
    final profile = _profile;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Settings'),
        actions: [
          IconButton(
            tooltip: 'Refresh profile',
            onPressed: _loadingProfile ? null : _loadProfile,
            icon: _loadingProfile
                ? const SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Icon(Icons.refresh_rounded),
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(20, 8, 20, 40),
        children: [
          // ── Profile ──────────────────────────────────────────────
          Text('Profile', style: theme.textTheme.titleMedium),
          const SizedBox(height: 10),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      AvatarBadge(
                        name: profile.displayName.isNotEmpty
                            ? profile.displayName
                            : profile.email,
                        radius: 32,
                        online: profile.online,
                      ),
                      const SizedBox(width: 16),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              profile.displayName.isNotEmpty
                                  ? profile.displayName
                                  : 'Connectly user',
                              style: theme.textTheme.titleLarge,
                            ),
                            const SizedBox(height: 2),
                            Text(
                              profile.email,
                              style: theme.textTheme.bodySmall,
                            ),
                            if (profile.online) ...[
                              const SizedBox(height: 6),
                              Row(
                                children: [
                                  Container(
                                    width: 8,
                                    height: 8,
                                    decoration: const BoxDecoration(
                                      color: ConnectlyTheme.brandCyan,
                                      shape: BoxShape.circle,
                                    ),
                                  ),
                                  const SizedBox(width: 6),
                                  Text(
                                    'Online',
                                    style: theme.textTheme.labelMedium?.copyWith(
                                      color: ConnectlyTheme.brandCyan,
                                      fontWeight: FontWeight.w600,
                                    ),
                                  ),
                                ],
                              ),
                            ] else if (profile.lastSeenAt.isNotEmpty) ...[
                              const SizedBox(height: 4),
                              Text(
                                'Last seen ${_formatLastSeen(profile.lastSeenAt)}',
                                style: theme.textTheme.labelMedium,
                              ),
                            ],
                          ],
                        ),
                      ),
                    ],
                  ),
                  if (profile.about.isNotEmpty) ...[
                    const SizedBox(height: 16),
                    Text('About', style: theme.textTheme.labelMedium),
                    const SizedBox(height: 4),
                    Text(profile.about, style: theme.textTheme.bodyMedium),
                  ],
                  const SizedBox(height: 16),
                  const Divider(height: 1),
                  const SizedBox(height: 14),
                  Text('Connectly ID', style: theme.textTheme.labelMedium),
                  const SizedBox(height: 8),
                  Material(
                    color: cs.surfaceContainerHighest.withValues(alpha: 0.65),
                    borderRadius: BorderRadius.circular(14),
                    child: InkWell(
                      onTap: _connectId.isEmpty ? null : _copyConnectId,
                      borderRadius: BorderRadius.circular(14),
                      child: Padding(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 14,
                          vertical: 12,
                        ),
                        child: Row(
                          children: [
                            Icon(
                              Icons.badge_outlined,
                              color: ConnectlyTheme.brandCyan,
                              size: 22,
                            ),
                            const SizedBox(width: 12),
                            Expanded(
                              child: Text(
                                _connectId.isEmpty
                                    ? (_loadingProfile
                                        ? 'Loading…'
                                        : 'Not available yet')
                                    : _connectId,
                                style: theme.textTheme.titleSmall?.copyWith(
                                  color: ConnectlyTheme.brandCyan,
                                  fontWeight: FontWeight.w700,
                                  letterSpacing: 0.3,
                                ),
                              ),
                            ),
                            if (_connectId.isNotEmpty)
                              Icon(
                                Icons.copy_rounded,
                                size: 18,
                                color: cs.onSurface.withValues(alpha: 0.55),
                              ),
                          ],
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(height: 8),
                  Text(
                    'Share this ID so others can find you on Connectly.',
                    style: theme.textTheme.bodySmall,
                  ),
                  if (profile.emailVerified) ...[
                    const SizedBox(height: 12),
                    Row(
                      children: [
                        Icon(Icons.verified_rounded,
                            size: 16, color: cs.primary),
                        const SizedBox(width: 6),
                        Text(
                          'Email verified',
                          style: theme.textTheme.labelMedium?.copyWith(
                            color: cs.primary,
                          ),
                        ),
                      ],
                    ),
                  ],
                ],
              ),
            ),
          ),
          const SizedBox(height: 28),

          // ── Appearance ───────────────────────────────────────────
          Text('Appearance', style: theme.textTheme.titleMedium),
          const SizedBox(height: 10),
          Text('Accent color', style: theme.textTheme.bodySmall),
          const SizedBox(height: 10),
          Wrap(
            spacing: 10,
            runSpacing: 10,
            children: ConnectlyTheme.presets.map((p) {
              final selected = widget.activeThemeColor == p.id;
              return GestureDetector(
                onTap: () => widget.onThemeColorChanged(p.id),
                child: AnimatedContainer(
                  duration: const Duration(milliseconds: 180),
                  width: 42,
                  height: 42,
                  decoration: BoxDecoration(
                    color: p.accent,
                    shape: BoxShape.circle,
                    border: Border.all(
                      color: selected ? cs.onSurface : Colors.transparent,
                      width: 2.5,
                    ),
                    boxShadow: selected
                        ? [
                            BoxShadow(
                              color: p.accent.withValues(alpha: 0.4),
                              blurRadius: 8,
                              offset: const Offset(0, 2),
                            ),
                          ]
                        : null,
                  ),
                  child: selected
                      ? const Icon(Icons.check, color: Colors.white, size: 18)
                      : null,
                ),
              );
            }).toList(),
          ),
          const SizedBox(height: 16),
          Card(
            child: ListTile(
              leading: Icon(
                isDark ? Icons.dark_mode_rounded : Icons.light_mode_rounded,
                color: cs.primary,
              ),
              title: Text(isDark ? 'Dark mode' : 'Light mode'),
              subtitle: Text(
                isDark
                    ? 'Comfortable for night use · switch to light'
                    : 'Bright and clear · switch to dark',
              ),
              trailing: Switch(
                value: isDark,
                onChanged: (_) => widget.onToggleBrightness(),
              ),
              onTap: widget.onToggleBrightness,
            ),
          ),
          const SizedBox(height: 28),

          // ── Security ─────────────────────────────────────────────
          Text('Security', style: theme.textTheme.titleMedium),
          const SizedBox(height: 8),
          Card(
            child: Column(
              children: [
                ListTile(
                  leading: Icon(Icons.lock_outline_rounded, color: cs.primary),
                  title: const Text('Change password'),
                  subtitle:
                      const Text('Update password and end other sessions'),
                  trailing: const Icon(Icons.chevron_right_rounded),
                  onTap: _changePassword,
                ),
                Divider(
                  height: 1,
                  color: cs.outlineVariant.withValues(alpha: 0.5),
                ),
                ListTile(
                  leading: Icon(Icons.devices_rounded, color: cs.primary),
                  title: const Text('Active sessions'),
                  trailing: IconButton(
                    onPressed: _reloadSessions,
                    icon: const Icon(Icons.refresh_rounded),
                    tooltip: 'Refresh',
                  ),
                ),
                FutureBuilder<List<Map<String, dynamic>>>(
                  future: _sessions,
                  builder: (context, snapshot) {
                    if (snapshot.connectionState == ConnectionState.waiting) {
                      return const Padding(
                        padding: EdgeInsets.all(16),
                        child: LinearProgressIndicator(),
                      );
                    }
                    if (snapshot.hasError) {
                      return Padding(
                        padding: const EdgeInsets.all(16),
                        child: Text(
                          'Unable to load sessions: ${snapshot.error}',
                          style: TextStyle(color: cs.error, fontSize: 13),
                        ),
                      );
                    }
                    final sessions = snapshot.data ?? [];
                    if (sessions.isEmpty) {
                      return const Padding(
                        padding: EdgeInsets.fromLTRB(16, 0, 16, 16),
                        child: Text('No active sessions.'),
                      );
                    }
                    return Column(
                      children: sessions.map((session) {
                        final id = session['id']?.toString() ?? '';
                        final current = session['current'] == true;
                        return ListTile(
                          leading: Icon(
                            current
                                ? Icons.phone_android_rounded
                                : Icons.devices_other_rounded,
                          ),
                          title: Text(
                            session['deviceName']?.toString() ??
                                'Connectly device',
                          ),
                          subtitle: Text(
                            '${session['deviceType'] ?? 'Unknown'}${current ? ' · This device' : ''}',
                          ),
                          trailing: current
                              ? Chip(
                                  label: const Text('Current'),
                                  visualDensity: VisualDensity.compact,
                                  backgroundColor:
                                      cs.primary.withValues(alpha: 0.15),
                                )
                              : IconButton(
                                  icon: const Icon(Icons.logout_rounded),
                                  tooltip: 'Revoke',
                                  onPressed: () => _revoke(id),
                                ),
                        );
                      }).toList(),
                    );
                  },
                ),
              ],
            ),
          ),
          const SizedBox(height: 32),

          OutlinedButton(
            style: OutlinedButton.styleFrom(
              foregroundColor: Colors.redAccent,
              side: const BorderSide(color: Colors.redAccent),
              minimumSize: const Size.fromHeight(48),
            ),
            onPressed: _deleteAccount,
            child: const Text('Delete account'),
          ),
          const SizedBox(height: 12),
          FilledButton(
            style: FilledButton.styleFrom(
              backgroundColor: Colors.redAccent,
              minimumSize: const Size.fromHeight(48),
            ),
            onPressed: widget.onLogout,
            child: const Text('Sign out'),
          ),
          const SizedBox(height: 20),
          Center(
            child: Text(
              'Connectly · v1.0.0',
              style: theme.textTheme.labelMedium?.copyWith(
                color: cs.onSurface.withValues(alpha: 0.35),
              ),
            ),
          ),
          const SizedBox(height: 8),
        ],
      ),
    );
  }

  String _formatLastSeen(String iso) {
    final t = DateTime.tryParse(iso)?.toLocal();
    if (t == null) return iso;
    final now = DateTime.now();
    final diff = now.difference(t);
    if (diff.inMinutes < 1) return 'just now';
    if (diff.inMinutes < 60) return '${diff.inMinutes}m ago';
    if (diff.inHours < 24) return '${diff.inHours}h ago';
    if (diff.inDays < 7) return '${diff.inDays}d ago';
    return '${t.year}-${t.month.toString().padLeft(2, '0')}-${t.day.toString().padLeft(2, '0')}';
  }
}
