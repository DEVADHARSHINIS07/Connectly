import 'package:flutter/material.dart';

class ConnectlyPalette {
  final String id;
  final String label;
  final Color accent;
  final Color cyan;
  final Color violet;

  const ConnectlyPalette({
    required this.id,
    required this.label,
    required this.accent,
    required this.cyan,
    required this.violet,
  });
}

class ConnectlyTheme {
  const ConnectlyTheme._();

  static const Color deepNavy = Color(0xFF0E1936);
  static const Color nightCanvas = Color(0xFF081124);
  static const Color lightCanvas = Color(0xFFF3F6FC);
  static const Color brandBlue = Color(0xFF347AFA);
  static const Color brandCyan = Color(0xFF14C7FE);
  static const Color brandViolet = Color(0xFF9769FA);
  static const Color wordmarkViolet = Color(0xFF9E5CFF);

  static const List<ConnectlyPalette> presets = [
    ConnectlyPalette(
      id: 'connectly',
      label: 'Connectly',
      accent: Color(0xFF347AFA),
      cyan: Color(0xFF14C7FE),
      violet: Color(0xFF9769FA),
    ),
    ConnectlyPalette(
      id: 'cyan',
      label: 'Electric Cyan',
      accent: Color(0xFF0891B2),
      cyan: Color(0xFF14C7FE),
      violet: Color(0xFF3B82F6),
    ),
    ConnectlyPalette(
      id: 'orchid',
      label: 'Orchid Violet',
      accent: Color(0xFF8B5CF6),
      cyan: Color(0xFF6366F1),
      violet: Color(0xFFC084FC),
    ),
    ConnectlyPalette(
      id: 'emerald',
      label: 'Emerald',
      accent: Color(0xFF059669),
      cyan: Color(0xFF14B8A6),
      violet: Color(0xFF10B981),
    ),
    ConnectlyPalette(
      id: 'amber',
      label: 'Amber',
      accent: Color(0xFFD97706),
      cyan: Color(0xFFF59E0B),
      violet: Color(0xFFEA580C),
    ),
    ConnectlyPalette(
      id: 'rose',
      label: 'Rose',
      accent: Color(0xFFE11D48),
      cyan: Color(0xFFF43F5E),
      violet: Color(0xFFA855F7),
    ),
  ];

  static ConnectlyPalette resolvePreset(String? idOrHex) {
    if (idOrHex == null || idOrHex.isEmpty) return presets.first;
    for (final p in presets) {
      if (p.id == idOrHex) return p;
    }
    return presets.first;
  }

  static ThemeData dark(Color accent) {
    return ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      scaffoldBackgroundColor: nightCanvas,
      colorScheme: ColorScheme.dark(
        primary: accent,
        secondary: brandCyan,
        surface: deepNavy,
      ),
      appBarTheme: const AppBarTheme(
        backgroundColor: deepNavy,
        foregroundColor: Colors.white,
        elevation: 0,
      ),
    );
  }

  static ThemeData light(Color accent) {
    return ThemeData(
      useMaterial3: true,
      brightness: Brightness.light,
      scaffoldBackgroundColor: lightCanvas,
      colorScheme: ColorScheme.light(
        primary: accent,
        secondary: brandCyan,
        surface: Colors.white,
      ),
      appBarTheme: const AppBarTheme(
        backgroundColor: Colors.white,
        foregroundColor: Color(0xFF0F172A),
        elevation: 0,
      ),
    );
  }
}
