# Connectly v2 (backend)

## Setup order
1. Back up the database.
2. Run `database/migrations/V9__profile_security_e2ee_stories_calls.sql` BEFORE starting the new code.
3. `./mvnw clean test`, then `./mvnw spring-boot:run`.

`chat-test.html` encrypts in the browser, so keep E2EE enabled. Open it from `http://localhost:8080` (or https).

## Removed
Group endpoints (`/api/chat/groups/**`), group presence (`/api/presence/conversations/{id}/members`), group receipts. Old group rows stay in the DB but are inaccessible.

## E2EE
Message format: `e2ee:v1:{senderKeyId}:{recipientKeyId}:{iv}:{ciphertext}`. Client code: `e2ee-client-reference.mjs`.

| API | Purpose |
|---|---|
| `PUT /api/keys/me` `{publicKey}` | publish or rotate key |
| `GET /api/keys/me`, `/api/keys/users/{userId}`, `/api/keys/{keyId}` | fetch public keys |

Changes to existing APIs when E2EE is required:
- send/edit/schedule: `content` must be an envelope.
- forward: body `{targetConversationId, content}` where content is re-encrypted for the target.
- attachment upload: encrypt the file on the client, send as `application/octet-stream` with `encrypted=true`; `caption` is an envelope holding file name, MIME type and file key. When forwarding, keep the same file key inside the new envelope.
- server search is disabled (search on the device).

Limits: no forward secrecy; one key per account (losing the device's private key loses history); a malicious server could substitute public keys, so the UI should show key fingerprints and warn on `/user/queue/key-changes`. Stories, profiles, reactions, file sizes and who-talks-to-whom are not encrypted. Messages saved before this change remain plaintext.

## Account and security
| API | Body |
|---|---|
| `POST /api/auth/forgot-password` | `{email}` |
| `POST /api/auth/reset-password` | `{email, otp, newPassword}` |
| `POST /api/account/change-password` | `{currentPassword, newPassword}` |
| `GET /api/account/sessions`, `DELETE /api/account/sessions/{id}` | |
| `POST /api/account/logout` | |
| `POST /api/account/delete` | `{password}` |

## Profile
`GET|PUT /api/profile/me` `{name, about}`; `POST|DELETE /api/profile/me/avatar` (`file`); `GET /api/profile/users/{id}[/avatar]`.

## Stories
`POST /api/stories` (multipart `text`, `file`); `GET /api/stories/feed`, `/me`, `/{id}/media`, `/{id}/viewers`; `POST /{id}/view`; `DELETE /{id}`.

## Chat extras
`POST|DELETE /api/chat/messages/{id}/star`; `GET /api/chat/starred`; `GET /api/chat/unread`; `GET /api/chat/conversations/{id}/media`.

## Calls (WebRTC signaling)
Send to `/app/call.signal`: `{action, conversationId, callId, callType, payload}`.
Actions: `INVITE` (conversationId, AUDIO|VIDEO), then with callId: `ACCEPT`, `REJECT`, `END`, `OFFER`, `ANSWER`, `ICE`.
Subscribe `/user/queue/calls` (caller receives `CREATED` with the callId) and `/user/queue/errors`.
REST: `GET /api/calls`, `GET /api/calls/ice-servers`. Set `TURN_URL`, `TURN_USERNAME`, `TURN_CREDENTIAL` for real networks. Signaling (SDP) is visible to the server.
