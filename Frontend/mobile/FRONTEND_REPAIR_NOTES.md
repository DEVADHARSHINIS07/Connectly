# Connectly frontend repair notes

This repair aligns the Flutter mobile/web client with the Spring Boot API included in this repository.

## Implemented in this repair

- Registration sends the backend DTO fields: `name`, `email`, `password`.
- Email verification sends `otp` and correctly treats the backend response as a success message (verification does not issue a JWT).
- Login and Google login parse the backend `AuthResponse` fields (`userId`, `name`, `email`, `connectId`, `token`).
- Current-user restoration uses `GET /api/users/me`.
- Conversation and message history use `/api/chat/...` routes and parse the backend's flat response records.
- Contact lookup uses the backend's exact ConnectID search endpoint and can create a direct conversation.
- Stories use `/api/stories/feed` and `/api/stories/me`; text-story creation and story view marking are connected.
- Chat uses STOMP over `/ws`, the backend's `/app/chat.*` destinations, and authenticated `/topic/conversations/{id}` subscriptions.
- E2EE key setup is connected to the authenticated session. Chat text is encrypted before sending and decrypted after history/event receipt, matching the backend's `app.e2ee.required=true` policy.
- Message delivery/read status events are subscribed from `/user/queue/message-status`.
- Settings include local theme selection, active device sessions, session revocation, password change, account deletion, and sign out.
- API base URL selection supports Flutter Web (`localhost`) and Android emulator (`10.0.2.2`), with `API_BASE_URL` override.

## Run locally

From `Frontend/mobile`:

```powershell
flutter pub get
flutter analyze
flutter run -d chrome
```

For Android emulator:

```powershell
flutter run
```

For a physical Android device, pass the computer's LAN address:

```powershell
flutter run --dart-define=API_BASE_URL=http://YOUR_COMPUTER_LAN_IP:8080
```

Keep the Spring Boot backend running on port 8080 and ensure MySQL is running. Email registration/OTP and password recovery also require the backend mail configuration to be valid. Google sign-in requires the configured OAuth client ID and the Flutter Web origin to be allowed in the Google Cloud OAuth configuration.

## Device-session behavior

The backend enforces one active device session per account. A `409 Conflict` can mean that another device still owns the account's active session, or that the browser/device ID is associated with a different account. Sign out on the previous device or revoke its session from Settings > Active device sessions. Do not delete database rows manually.

## Validation note

The source was reviewed and updated against the backend controllers and DTOs in this ZIP. This execution environment does not have the Flutter SDK installed, so it cannot honestly certify a local `flutter analyze` or platform build. Run the commands above on the development machine and resolve any environment-specific OAuth, mail, database, or platform configuration errors that remain.

## Not yet implemented in this frontend

The backend contains additional endpoints for media attachments, image/video story upload, calls/WebRTC, profile/avatar editing, privacy/block controls, pinned/scheduled messages, and other chat actions. Those backend capabilities are not represented as complete Flutter screens in this repair. They should be added as separate feature slices and tested against the existing backend contracts rather than simulated with placeholder endpoints.
