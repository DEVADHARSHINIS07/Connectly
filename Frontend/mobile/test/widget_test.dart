import 'package:flutter_test/flutter_test.dart';
import 'package:connectly_mobile/theme/connectly_theme.dart';

void main() {
  test('Default Connectly palette resolves cleanly', () {
    final palette = ConnectlyTheme.resolvePreset('connectly');
    expect(palette.label, 'Connectly');
  });
}
