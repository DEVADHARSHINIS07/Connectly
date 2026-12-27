# Connectly Mobile (Flutter)

Companion Flutter project mirroring the Connectly web frontend inside `src/`.

## Structure
- `lib/config/` — API & WebSocket configuration (`API_BASE_URL` dart-define)
- `lib/models/` — Dart models matching `src/shared/types.ts`
- `lib/screens/` — Auth, Chats, Stories, Contacts, and Settings screens
- `lib/services/` — REST API & WebSocket clients
- `lib/storage/` — Encrypted session storage (`flutter_secure_storage`)
- `lib/theme/` — Exact Connectly logo palette & light/dark themes
- `lib/widgets/` — Reusable logo & avatar widgets
- `android/`, `ios/`, `web/`, `linux/`, `macos/`, `windows/` — Platform targets
- `test/` — Unit/widget tests

## Local setup
```bash
cd mobile
flutter create .
flutter pub get
flutter run --dart-define=API_BASE_URL=https://your-connectly-server
```

Generated caches and build folders (`.idea/`, `.dart_tool/`, `build/`, `.gradle/`, `ephemeral/`) are intentionally excluded.
