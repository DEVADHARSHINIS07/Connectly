# Connectly end-to-end test plan

Use two different verified accounts in two browser tabs. Keep port 8080 and use different device IDs for the tabs/accounts.

1. **Regression:** login, create/open a direct conversation, connect STOMP, send messages both ways, verify history, typing, SENT/DELIVERED/READ, edit, delete-for-me, and delete-for-everyone.
2. **Reply / forward / reactions:** reply to a message; forward text and attachment messages to another conversation; add the same emoji twice (should not duplicate for the same user); remove a reaction; verify live updates in the other tab.
3. **Search / pagination:** create more than 30 messages; load older messages; search a word; repeat with `from` and `to` date-time filters.
4. **Media:** upload a small JPG, MP4, PDF, DOCX, MP3, and WEBM voice note; verify preview/download; try a disallowed extension and an oversized file; verify both are rejected.
5. **Groups:** create a group with at least one other user; add a member; test admin/member role changes; verify non-admin cannot add/remove/rename; send group messages and typing events; verify group read status only becomes READ when all current recipients have read.
6. **Conversation management:** archive and unarchive; pin and unpin conversation; mute and unmute; clear chat and verify only the current user's history/preview is cleared; delete and restore conversation.
7. **Privacy:** block a direct-chat user; verify direct message send, typing, and presence are unavailable; unblock; set online/last-seen visibility to NOBODY and verify presence is hidden.
8. **Notifications:** save preferences; allow browser notifications; receive a message while the tab is hidden; verify mute and disabled preferences suppress notifications.
9. **Advanced:** set disappearing duration to a short interval and verify expiry placeholder + attachment cleanup; schedule a message one minute ahead, verify delivery; cancel another pending scheduled message; pin and unpin a message.
10. **Authorization:** try reading another user's conversation, downloading an attachment without membership, editing another user's message, deleting another user's message for everyone, and using group-admin routes as a member; each must be rejected.
11. **Database:** inspect that the new tables/columns exist and that original users, conversations, messages, and device sessions remain.

Do not mark runtime tests complete until each test is actually executed against the user's MySQL database and server.
