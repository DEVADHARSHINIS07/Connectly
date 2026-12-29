import 'package:flutter/material.dart';
import '../theme/connectly_theme.dart';

class AvatarBadge extends StatelessWidget {
  final String name;
  final double radius;
  final bool online;

  const AvatarBadge({
    super.key,
    required this.name,
    this.radius = 22,
    this.online = false,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    final initials = name
        .trim()
        .split(RegExp(r'\s+'))
        .take(2)
        .map((part) => part.isNotEmpty ? part[0].toUpperCase() : '')
        .join();

    return Stack(
      clipBehavior: Clip.none,
      children: [
        CircleAvatar(
          radius: radius,
          backgroundColor: cs.primary.withValues(alpha: 0.15),
          child: Text(
            initials.isEmpty ? '?' : initials,
            style: TextStyle(
              fontWeight: FontWeight.w700,
              fontSize: radius * 0.62,
              color: cs.primary,
            ),
          ),
        ),
        if (online)
          Positioned(
            right: 0,
            bottom: 0,
            child: Container(
              width: radius * 0.48,
              height: radius * 0.48,
              decoration: BoxDecoration(
                color: ConnectlyTheme.brandCyan,
                shape: BoxShape.circle,
                border: Border.all(
                  color: Theme.of(context).scaffoldBackgroundColor,
                  width: 2,
                ),
              ),
            ),
          ),
      ],
    );
  }
}
