# Connectly Mobile — Architecture

## Stack

- Flutter (Dart 3.4+)
- REST: `http` → Spring Boot (`AppConfig.apiBaseUrl`, default `http://localhost:8080`; Android emulator `10.0.2.2`)
- Realtime: STOMP over WebSocket (`AppConfig.wsBaseUrl`) via `stomp_dart_client`
- Auth: JWT + device id (`Authorization: Bearer`, `X-Device-Id`)
- State: local `setState` in app shell and screens

## Active layout

```
lib/
  main.dart                 # Bootstrap, theme, auth gate → HomeShell
  config/
    app_config.dart         # API/WS URLs, storage keys
    api_config.dart         # Shim → AppConfig
  models/                   # User, Message, Story, AuthResponse
  services/
    api_service.dart        # Primary REST client
    ws_service.dart         # Shared STOMP (messages, status, typing)
    e2ee.dart               # Key helpers
    api.dart / auth_service.dart  # Legacy helpers (prefer ApiService)
    google_button*.dart
  storage/
    session_storage.dart    # Token, theme mode/color, device id
    token_storage.dart
  theme/connectly_theme.dart  # Material 3 dark/light + accent presets
  widgets/                  # Logo, AvatarBadge
  screens/
    auth_screen.dart        # Login / register / OTP
    home_shell.dart         # Tab shell (Chats | Stories | Contacts | Settings)
    chats_screen.dart       # Conversation list + room (WS-backed)
    stories_screen.dart
    contacts_screen.dart    # Connect ID search + create conversation
    settings_screen.dart    # Profile, Connectly ID, theme, sessions
    otp_timer.dart
    legacy/                 # Offline navigation graph
```

## Runtime flow

1. Bootstrap: device id, token, theme from `SessionStorage`
2. Token present → `ApiService.me()` → E2EE setup → `WsService.connect`
3. Else → `AuthScreen`
4. Authenticated → `HomeShell` (`IndexedStack` + `NavigationBar`)
5. Chat room uses **shared** `WsService` (no second STOMP client)

## STOMP destinations (client)

| Direction | Destination |
|-----------|-------------|
| Send message | `/app/chat.send` |
| Mark delivered | `/app/chat.delivered` |
| Mark read | `/app/chat.read` |
| Typing | `/app/chat.typing` |
| Inbound messages | `/user/queue/messages` |
| Status | `/user/queue/message-status` |
| Typing | `/user/queue/typing` |
| Errors | `/user/queue/errors` |
| Conversation topic | `/topic/conversations/{id}` |

## Phase completion

| Phase | Focus | Status |
|-------|--------|--------|
| 1 | Structure & architecture | Done |
| 2 | Login, registration, OTP | Done |
| 3 | Home shell & navigation | Done |
| 4 | Profile & Connectly ID | Done |
| 5 | Search users & create conversations | Done |
| 6 | Real-time chat (shared WS) | Done |
| 7 | Sent / Delivered / Read | Done |
| 8 | Typing & online indicators | Done |
| 9 | Dark / light theme polish | Done |
| 10 | UI polish, testing, bug fixes | Done |

## Rules

- Do not invent backend endpoints; follow `ApiService` and STOMP contracts above.
- Prefer `ApiService` + `WsService` + `SessionStorage`.
- Override host: `--dart-define=API_BASE_URL=http://<host>:8080`
- Theme mode and accent persist across launches.
