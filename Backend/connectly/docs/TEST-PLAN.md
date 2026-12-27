# Connectly end-to-end test plan

Use two different verified accounts in two browser tabs. Keep port 8080 and use different device IDs for the tabs/accounts.

1. **Regression:** login, create/open a direct conversation, connect STOMP, send messages both ways, verify history, typing, SENT/DELIVERED/READ, edit, delete-for-me, and delete-for-everyone.
2. **Reply / forward / reactions:** reply to a message; forward text and attachment messages to another conversation; add the same emoji twice (should not duplicate for the same user); remove a reaction; verify live updates in the other tab.
3. **Search / pagination:** create more than 30 messages; load older messages; search a word; repeat with `from` and `to` date-time filters.
4. **Media:** upload a small JPG, MP4, PDF, DOCX, MP3, and WEBM voice note; verify preview/download; try a disallowed extension and an oversized file; verify both are rejected.
5. **Two-person only:** `/api/chat/groups` must no longer exist; an old GROUP conversation id must be rejected everywhere.
6. **Conversation management:** archive and unarchive; pin and unpin conversation; mute and unmute; clear chat and verify only the current user's history/preview is cleared; delete and restore conversation.
7. **Privacy:** block a direct-chat user; verify direct message send, typing, and presence are unavailable; unblock; set online/last-seen visibility to NOBODY and verify presence is hidden.
8. **Notifications:** save preferences; allow browser notifications; receive a message while the tab is hidden; verify mute and disabled preferences suppress notifications.
9. **Advanced:** set disappearing duration to a short interval and verify expiry placeholder + attachment cleanup; schedule a message one minute ahead, verify delivery; cancel another pending scheduled message; pin and unpin a message.
10. **Authorization:** try reading another user's conversation, downloading an attachment without membership, editing another user's message, deleting another user's message for everyone, and using group-admin routes as a member; each must be rejected.
11. **Database:** inspect that the new tables/columns exist and that original users, conversations, messages, and device sessions remain.

Do not mark runtime tests complete until each test is actually executed against the user's MySQL database and server.

## New features (not yet executed)

12. **E2EE:** publish keys for both users; plaintext send, edit, schedule and upload must fail; envelope from `e2ee-client-reference.mjs` must succeed; an old key id must be rejected after key rotation.
13. **Account:** logout then log in on another device; 5 wrong passwords lock login; forgot/reset password; change password; delete account.
14. **Profile:** update name/about/avatar; a blocked user cannot read the profile.
15. **Stories:** contact sees it, stranger and blocked user do not; view list; expiry after 24 h.
16. **Chat extras:** star/unstar, unread counts, media list; cleared and delete-for-me messages stay hidden.
17. **Calls:** invite, accept, offer/answer/ICE, end; reject; busy; missed after 45 s; blocked user cannot call.
