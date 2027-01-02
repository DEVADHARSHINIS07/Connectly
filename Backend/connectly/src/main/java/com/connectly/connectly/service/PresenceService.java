
package com.connectly.connectly.service;

import com.connectly.connectly.dto.PresenceEvent;
import com.connectly.connectly.entity.ConversationMember;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.ConversationMemberRepository;
import com.connectly.connectly.repository.UserRepository;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PresenceService {

    private final UserRepository users;
    private final ConversationMemberRepository members;
    private final SimpMessagingTemplate messaging;
    private final PrivacyService privacy;

    private final ConcurrentHashMap<String, Set<String>> userSessions =
            new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, String> sessionUsers =
            new ConcurrentHashMap<>();

    public PresenceService(
            UserRepository users,
            ConversationMemberRepository members,
            SimpMessagingTemplate messaging,
            PrivacyService privacy
    ) {
        this.users = users;
        this.members = members;
        this.messaging = messaging;
        this.privacy = privacy;
    }

    /**
     * Reset stale online statuses after the application is fully started.
     * In-memory session maps are empty after a restart.
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void resetStalePresence() {

        int resetCount = users.resetAllOnlineStatuses();

        System.out.println(
                "Reset stale online statuses: " + resetCount
        );
    }

    @Transactional
    public synchronized void userConnected(
            String email,
            String sessionId
    ) {
        if (email == null || sessionId == null) {
            return;
        }

        if (sessionUsers.containsKey(sessionId)) {
            return;
        }

        User user = users.findByEmail(email).orElse(null);

        if (user == null || !user.isEnabled()) {
            return;
        }

        Set<String> active = userSessions.computeIfAbsent(
                email.toLowerCase(),
                ignored -> ConcurrentHashMap.newKeySet()
        );

        boolean firstConnection = active.isEmpty();

        active.add(sessionId);
        sessionUsers.put(sessionId, email.toLowerCase());

        if (firstConnection) {
            user.setOnline(true);
            users.save(user);

            broadcastPresence(user, true, user.getLastSeen());
        }
    }

    @Transactional
    public synchronized void userDisconnected(String sessionId) {

        if (sessionId == null) {
            return;
        }

        String email = sessionUsers.remove(sessionId);

        if (email == null) {
            return;
        }

        Set<String> active = userSessions.get(email);

        if (active == null) {
            return;
        }

        active.remove(sessionId);

        if (!active.isEmpty()) {
            return;
        }

        userSessions.remove(email);

        User user = users.findByEmail(email).orElse(null);

        if (user == null) {
            return;
        }

        LocalDateTime lastSeen = LocalDateTime.now();

        user.setOnline(false);
        user.setLastSeen(lastSeen);

        users.save(user);

        broadcastPresence(user, false, lastSeen);
    }

    private void broadcastPresence(
            User user,
            boolean online,
            LocalDateTime lastSeen
    ) {

        List<ConversationMember> memberships =
                members.findByUser_Id(user.getId());

        for (ConversationMember membership : memberships) {

            Long conversationId =
                    membership.getConversation().getId();

            List<ConversationMember> viewers =
                    members.findByConversation_Id(conversationId);

            for (ConversationMember viewerMembership : viewers) {

                User viewer = viewerMembership.getUser();

                if (viewer.getId().equals(user.getId())) {
                    continue;
                }

                boolean blocked =
                        privacy.isBlocked(user.getId(), viewer.getId());

                boolean showOnline =
                        !blocked && privacy.canSeeOnline(user.getId());

                boolean showLastSeen =
                        !blocked && privacy.canSeeLastSeen(user.getId());

                PresenceEvent event = new PresenceEvent(
                        "PRESENCE",
                        conversationId,
                        user.getId(),
                        user.getName(),
                        showOnline && online,
                        showLastSeen ? lastSeen : null
                );

                messaging.convertAndSendToUser(
                        viewer.getEmail(),
                        "/queue/presence",
                        event
                );
            }
        }
    }
}
