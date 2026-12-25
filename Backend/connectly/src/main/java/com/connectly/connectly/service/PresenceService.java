
package com.connectly.connectly.service;

import com.connectly.connectly.dto.PresenceEvent;
import com.connectly.connectly.entity.ConversationMember;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.ConversationMemberRepository;
import com.connectly.connectly.repository.UserRepository;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PresenceService {

    private final UserRepository userRepository;
    private final ConversationMemberRepository memberRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final PrivacyService privacyService;

    // User email -> active WebSocket session IDs
    private final ConcurrentHashMap<String, Set<String>> userSessions =
            new ConcurrentHashMap<>();

    // WebSocket session ID -> user email
    private final ConcurrentHashMap<String, String> sessionUsers =
            new ConcurrentHashMap<>();

    public PresenceService(
            UserRepository userRepository,
            ConversationMemberRepository memberRepository,
            SimpMessagingTemplate messagingTemplate,
            PrivacyService privacyService
    ) {
        this.userRepository = userRepository;
        this.memberRepository = memberRepository;
        this.messagingTemplate = messagingTemplate;
        this.privacyService = privacyService;
    }

    @Transactional
    public synchronized void userConnected(String email, String sessionId) {

        if (email == null || sessionId == null) {
            return;
        }

        // Prevent duplicate session registration
        if (sessionUsers.containsKey(sessionId)) {
            return;
        }

        User user = userRepository.findByEmail(email).orElse(null);

        if (user == null) {
            return;
        }

        Set<String> sessions = userSessions.computeIfAbsent(
                email,
                key -> new HashSet<>()
        );

        boolean firstConnection = sessions.isEmpty();

        sessions.add(sessionId);
        sessionUsers.put(sessionId, email);

        // Only broadcast when the user's first session connects
        if (firstConnection) {

            user.setOnline(true);
            userRepository.save(user);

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

        Set<String> sessions = userSessions.get(email);

        if (sessions == null) {
            return;
        }

        sessions.remove(sessionId);

        // Another browser tab/device is still connected
        if (!sessions.isEmpty()) {
            return;
        }

        userSessions.remove(email);

        User user = userRepository.findByEmail(email).orElse(null);

        if (user == null) {
            return;
        }

        LocalDateTime lastSeen = LocalDateTime.now();

        user.setOnline(false);
        user.setLastSeen(lastSeen);

        userRepository.save(user);

        broadcastPresence(user, false, lastSeen);
    }

    private void broadcastPresence(
            User user,
            boolean online,
            LocalDateTime lastSeen
    ) {

        List<ConversationMember> memberships = memberRepository.findByUser_Id(user.getId());
        for (ConversationMember membership : memberships) {
            Long conversationId = membership.getConversation().getId();
            List<ConversationMember> viewers = memberRepository.findByConversation_Id(conversationId);
            for (ConversationMember viewerMembership : viewers) {
                User viewer = viewerMembership.getUser();
                if (viewer.getId().equals(user.getId())) continue;
                boolean blocked = privacyService.isBlocked(user.getId(), viewer.getId());
                boolean showOnline = !blocked && privacyService.canSeeOnline(user.getId());
                boolean showLastSeen = !blocked && privacyService.canSeeLastSeen(user.getId());
                PresenceEvent event = new PresenceEvent(
                        "PRESENCE", conversationId, user.getId(), user.getName(),
                        showOnline && online, showLastSeen ? lastSeen : null);
                // Presence is user-specific so a blocked viewer cannot learn status
                // through a shared conversation topic.
                messagingTemplate.convertAndSendToUser(viewer.getEmail(), "/queue/presence", event);
            }
        }
    }
}
