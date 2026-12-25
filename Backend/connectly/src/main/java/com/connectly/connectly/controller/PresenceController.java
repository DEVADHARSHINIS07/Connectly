package com.connectly.connectly.controller;

import com.connectly.connectly.dto.PresenceResponse;
import com.connectly.connectly.dto.PresenceMemberResponse;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.UserRepository;
import com.connectly.connectly.service.ChatService;
import com.connectly.connectly.service.PrivacyService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

@RestController
@RequestMapping("/api/presence")
public class PresenceController {

    private final UserRepository userRepository;
    private final ChatService chatService;
    private final PrivacyService privacyService;

    public PresenceController(
            UserRepository userRepository,
            ChatService chatService,
            PrivacyService privacyService
    ) {
        this.userRepository = userRepository;
        this.chatService = chatService;
        this.privacyService = privacyService;
    }

    @GetMapping("/conversations/{conversationId}")
    public PresenceResponse getConversationPresence(
            @PathVariable Long conversationId,
            Principal principal
    ) {
        // This also verifies that the logged-in user belongs to this conversation.
        String otherUserEmail = chatService.getOtherMemberEmail(
                principal.getName(),
                conversationId
        );

        User otherUser = userRepository.findByEmail(otherUserEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        boolean blocked = privacyService.isBlockedByEmail(principal.getName(), otherUser.getId());
        boolean showOnline = !blocked && privacyService.canSeeOnline(otherUser.getId());
        boolean showLastSeen = !blocked && privacyService.canSeeLastSeen(otherUser.getId());
        return new PresenceResponse(
                otherUser.getId(), otherUser.getName(),
                showOnline && otherUser.isOnline(),
                showLastSeen ? otherUser.getLastSeen() : null
        );
    }

    @GetMapping("/conversations/{conversationId}/members")
    public java.util.List<PresenceMemberResponse> getGroupPresence(
            @PathVariable Long conversationId, Principal principal) {
        return chatService.getGroupPresence(principal.getName(), conversationId);
    }
}