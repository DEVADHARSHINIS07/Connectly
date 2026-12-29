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
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final primaryText = isDark ? Colors.white : ConnectlyTheme.textPrimaryLight;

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
            text: TextSpan(
              style: TextStyle(
                fontSize: 36,
                fontWeight: FontWeight.w700,
                letterSpacing: -0.6,
                color: primaryText,
              ),
              children: const [
                TextSpan(text: 'Connect'),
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
