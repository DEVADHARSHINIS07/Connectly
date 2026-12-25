# Connectly added feature API reference

All REST routes below require the existing JWT bearer token. JSON request examples use `Content-Type: application/json` unless the route is multipart.

## Phase A – chat improvements

| Feature | Route / destination | Request |
|---|---|---|
| Reply | STOMP `/app/chat.send` | `{ "conversationId": 1, "content": "Reply text", "replyToMessageId": 10 }` |
| Forward | `POST /api/chat/messages/{messageId}/forward` | `{ "targetConversationId": 2 }` |
| Add reaction | STOMP `/app/chat.react` | `{ "messageId": 10, "emoji": "👍" }` |
| Add reaction (REST) | `POST /api/chat/messages/{messageId}/reactions` | `{ "emoji": "👍" }` |
| Remove reaction | `DELETE /api/chat/messages/{messageId}/reactions?emoji=👍` | — |
| Paginated history | `GET /api/chat/conversations/{id}/messages/page?page=0&size=30` | — |
| Search | `GET /api/chat/conversations/{id}/messages/search?q=hello&page=0&size=30` | Optional `from` and `to` ISO local date-time query parameters |

The original unpaginated history route remains available for compatibility. The test page uses paginated history and can load older pages.

## Phase B – attachments and voice

| Feature | Route | Request |
|---|---|---|
| Upload file | `POST /api/chat/conversations/{id}/attachments` | multipart fields: `file`, `type` (`IMAGE`, `VIDEO`, `DOCUMENT`, `AUDIO`, `VOICE`), optional `caption` |
| Download/view | `GET /api/chat/attachments/{attachmentId}` | Bearer token required; conversation membership is checked |

Accepted extensions: JPG/JPEG, PNG, GIF, WEBP, MP4, WEBM, PDF, TXT, DOC/DOCX, XLS/XLSX, PPT/PPTX, MP3, WAV, OGG, M4A, AAC. Maximum size is configured through `app.upload.max-file-size` (default 100 MiB). File extension, content type, and file signature are checked. The test page supports media previews and browser voice recording where `MediaRecorder` is available.

## Phase C – groups

| Feature | Route | Request |
|---|---|---|
| Create group | `POST /api/chat/groups` | `{ "name": "Project Team", "memberIds": [12, 13] }` (creator is added automatically) |
| List members | `GET /api/chat/groups/{id}/members` | — |
| Add member | `POST /api/chat/groups/{id}/members` | `{ "userId": 12 }` |
| Remove member | `DELETE /api/chat/groups/{id}/members/{userId}` | — |
| Change role | `PATCH /api/chat/groups/{id}/members/{userId}/role` | `{ "role": "ADMIN" }` or `{ "role": "MEMBER" }` |
| Rename group | `PATCH /api/chat/groups/{id}/name` | `{ "name": "New name" }` |
| Group presence | `GET /api/presence/conversations/{id}/members` | — |

Group creator becomes `ADMIN`. Only group admins can add/remove members, rename a group, or change roles. A group must retain at least one admin. Group messages use the existing conversation WebSocket topic; typing events are broadcast to group members. Group delivery/read state is aggregated from per-recipient receipt rows.

## Phase D – conversation management

| Feature | Route | Request |
|---|---|---|
| Archive / unarchive | `PATCH /api/chat/conversations/{id}/settings` | `{ "archived": true }` |
| Pin / unpin conversation | same | `{ "pinned": true }` |
| Mute / unmute | same | `{ "muted": true }` |
| Clear chat for current user | `POST /api/chat/conversations/{id}/clear` | — |
| Hide conversation for current user | `DELETE /api/chat/conversations/{id}` | — |
| Restore hidden conversation | `POST /api/chat/conversations/{id}/restore` | — |
| List archived conversations | `GET /api/chat/conversations/archived` | — |

Archive, pin, mute, clear, and delete state are per-user. Clear and delete do not physically remove shared messages.

## Phase E – privacy and notifications

| Feature | Route | Request |
|---|---|---|
| Block | `POST /api/privacy/blocks/{userId}` | — |
| Unblock | `DELETE /api/privacy/blocks/{userId}` | — |
| List blocked users | `GET /api/privacy/blocks` | — |
| Read privacy settings | `GET /api/privacy/settings` | — |
| Update privacy | `PUT /api/privacy/settings` | `{ "onlineVisibility": "NOBODY", "lastSeenVisibility": "EVERYONE" }` |
| Read notification preferences | `GET /api/notifications/preferences` | — |
| Update notification preferences | `PUT /api/notifications/preferences` | `{ "messageNotifications": true, "browserNotifications": true, "soundEnabled": false }` |

Visibility values currently supported are `EVERYONE` and `NOBODY`. Blocking prevents new direct messages and hides the blocked relationship's presence. Browser notifications require browser permission; conversation mute and notification preferences are respected by the test page.

## Phase F – advanced messages

| Feature | Route | Request |
|---|---|---|
| Configure disappearing messages | `PUT /api/chat/conversations/{id}/disappearing` | `{ "seconds": 60 }`; use `0` to disable; maximum 30 days |
| Read disappearing setting | `GET /api/chat/conversations/{id}/disappearing` | — |
| Schedule a message | `POST /api/chat/scheduled-messages` | `{ "conversationId": 1, "content": "Reminder", "scheduledAt": "2026-12-23T09:00:00" }` |
| List scheduled messages | `GET /api/chat/scheduled-messages` | — |
| Cancel pending scheduled message | `DELETE /api/chat/scheduled-messages/{id}` | — |
| Pin message | `POST /api/chat/messages/{messageId}/pin` | — |
| Unpin message | `DELETE /api/chat/messages/{messageId}/pin` | — |
| List pinned messages | `GET /api/chat/conversations/{id}/pinned-messages` | — |

Disappearing messages are expired by a server scheduler; cleanup may occur up to about 10 seconds after the expiry time. Scheduled messages are processed by a server scheduler and are marked `FAILED` if the sender is no longer authorized to send when the due time arrives.

## Phase G – security and performance

The existing JWT signature/expiry validation and device-session authorization remain in place. New REST and WebSocket actions verify conversation membership; group administration verifies the caller's role; file downloads verify membership and use generated storage keys outside the public directory. SQL indexes and paginated message queries are included in migrations V1 and V7.
