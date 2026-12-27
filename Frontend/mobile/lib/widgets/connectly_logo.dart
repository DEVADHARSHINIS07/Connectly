import 'package:flutter/material.dart';
import '../theme/connectly_theme.dart';

class ConnectlyLogo extends StatelessWidget {
  final double size;
  final bool showWordmark;

  const ConnectlyLogo({
    super.key,
    this.size = 84,
    this.showWordmark = true,
  });

  @override
  Widget build(BuildContext context) {
    return Column(
      mainAxisSize: MainAxisSize.min,
      children: [
        Image.asset(
          'assets/connectly-logo.png',
          width: size,
          height: size,
          fit: BoxFit.contain,
        ),
        if (showWordmark) ...[
          const SizedBox(height: 12),
          RichText(
            text: const TextSpan(
              style: TextStyle(
                fontSize: 36,
                fontWeight: FontWeight.w700,
                letterSpacing: -0.6,
              ),
              children: [
                TextSpan(text: 'Connect', style: TextStyle(color: Colors.white)),
                TextSpan(
                  text: 'ly',
                  style: TextStyle(color: ConnectlyTheme.wordmarkViolet),
                ),
              ],
            ),
          ),
        ],
      ],
    );
  }
}
