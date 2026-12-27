import 'package:flutter/material.dart';
import '../models/user.dart';
import '../services/api_service.dart';
import '../theme/connectly_theme.dart';

class SettingsScreen extends StatefulWidget {
  final UserProfile user;
  final ApiService api;
  final String activeThemeColor;
  final ValueChanged<String> onThemeColorChanged;
  final VoidCallback onToggleBrightness;
  final Future<void> Function() onLogout;

  const SettingsScreen({
    super.key, required this.user, required this.api,
    required this.activeThemeColor, required this.onThemeColorChanged,
    required this.onToggleBrightness, required this.onLogout,
  });

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  late Future<List<Map<String, dynamic>>> _sessions;

  @override
  void initState() {
    super.initState();
    _sessions = widget.api.getSessions();
  }

  void _reloadSessions() => setState(() => _sessions = widget.api.getSessions());

  Future<void> _revoke(String id) async {
    try {
      await widget.api.revokeSession(id);
      _reloadSessions();
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Device session revoked.')));
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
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
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            TextFormField(controller: current, obscureText: true, decoration: const InputDecoration(labelText: 'Current password'),
              validator: (v) => (v == null || v.isEmpty) ? 'Enter current password' : null),
            TextFormField(controller: next, obscureText: true, decoration: const InputDecoration(labelText: 'New password'),
              validator: (v) => (v == null || v.length < 8 || v.length > 72) ? 'Use 8 to 72 characters' : null),
          ]),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(dialogContext, false), child: const Text('Cancel')),
          FilledButton(onPressed: () {
            if (formKey.currentState!.validate()) Navigator.pop(dialogContext, true);
          }, child: const Text('Update')),
        ],
      ),
    );
    if (confirmed == true) {
      try {
        await widget.api.changePassword(current.text, next.text);
        if (mounted) ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Password changed. Other sessions were signed out.')));
        await widget.onLogout();
      } catch (e) {
        if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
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
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          const Text('This will deactivate your Connectly account. This action cannot be undone.'),
          TextField(controller: password, obscureText: true, decoration: const InputDecoration(labelText: 'Confirm with password')),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.pop(dialogContext, false), child: const Text('Cancel')),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: Colors.redAccent),
            onPressed: () => Navigator.pop(dialogContext, true),
            child: const Text('Delete account'),
          ),
        ],
      ),
    );
    if (confirmed == true) {
      try {
        await widget.api.deleteAccount(password.text);
        await widget.onLogout();
      } catch (e) {
        if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('$e')));
      }
    }
    password.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('Settings')),
    body: ListView(
      padding: const EdgeInsets.all(16),
      children: [
        Card(child: ListTile(
          leading: const CircleAvatar(child: Icon(Icons.person_outline)),
          title: Text(widget.user.displayName),
          subtitle: Text('${widget.user.email}\n${widget.user.username}'),
        )),
        const SizedBox(height: 20),
        Text('Appearance', style: Theme.of(context).textTheme.titleMedium),
        const SizedBox(height: 8),
        Wrap(
          spacing: 8, runSpacing: 8,
          children: ConnectlyTheme.presets.map((preset) => ChoiceChip(
            label: Text(preset.label),
            selected: widget.activeThemeColor == preset.id,
            selectedColor: preset.accent.withValues(alpha: 0.22),
            onSelected: (_) => widget.onThemeColorChanged(preset.id),
          )).toList(),
        ),
        const SizedBox(height: 12),
        OutlinedButton.icon(
          onPressed: widget.onToggleBrightness,
          icon: const Icon(Icons.contrast),
          label: const Text('Switch light / dark mode'),
        ),
        const SizedBox(height: 24),
        Text('Security', style: Theme.of(context).textTheme.titleMedium),
        ListTile(
          leading: const Icon(Icons.password),
          title: const Text('Change password'),
          subtitle: const Text('Update your password and end other sessions'),
          onTap: _changePassword,
        ),
        ListTile(
          leading: const Icon(Icons.devices),
          title: const Text('Active device sessions'),
          trailing: IconButton(onPressed: _reloadSessions, icon: const Icon(Icons.refresh)),
        ),
        FutureBuilder<List<Map<String, dynamic>>>(
          future: _sessions,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting) {
              return const Padding(padding: EdgeInsets.all(16), child: LinearProgressIndicator());
            }
            if (snapshot.hasError) return Text('Unable to load sessions: ${snapshot.error}');
            final sessions = snapshot.data ?? [];
            if (sessions.isEmpty) return const Text('No active sessions.');
            return Column(children: sessions.map((session) {
              final id = session['id']?.toString() ?? '';
              final current = session['current'] == true;
              return ListTile(
                leading: Icon(current ? Icons.computer : Icons.devices_other),
                title: Text(session['deviceName']?.toString() ?? 'Connectly device'),
                subtitle: Text('${session['deviceType'] ?? 'Unknown'}${current ? ' · This device' : ''}'),
                trailing: current ? const Chip(label: Text('Current')) :
                  IconButton(icon: const Icon(Icons.logout), onPressed: () => _revoke(id)),
              );
            }).toList());
          },
        ),
        const SizedBox(height: 24),
        OutlinedButton(
          style: OutlinedButton.styleFrom(foregroundColor: Colors.redAccent),
          onPressed: _deleteAccount,
          child: const Text('Delete account'),
        ),
        const SizedBox(height: 10),
        FilledButton(
          style: FilledButton.styleFrom(backgroundColor: Colors.redAccent),
          onPressed: widget.onLogout,
          child: const Text('Sign out'),
        ),
      ],
    ),
  );
}
