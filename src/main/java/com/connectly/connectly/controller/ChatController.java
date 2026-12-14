
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.ConversationResponse;
import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.service.ChatService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    // Get All Conversations
    @GetMapping("/conversations")
    public ResponseEntity<List<ConversationResponse>>
            getConversations(Authentication authentication) {

        List<ConversationResponse> conversations =
                chatService.getConversations(
                    authentication.getName()
                );

        return ResponseEntity.ok(conversations);
    }

    // Create One-to-One Conversation
    @PostMapping("/conversations/{receiverId}")
    public ResponseEntity<ConversationResponse> createConversation(
            @PathVariable Long receiverId,
            Authentication authentication) {

        ConversationResponse response =
                chatService.createConversation(
                    authentication.getName(),
                    receiverId
                );

        return ResponseEntity.ok(response);
    }

    // Get Message History
    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<List<MessageResponse>> getMessages(
            @PathVariable Long conversationId,
            Authentication authentication) {

        List<MessageResponse> messages =
                chatService.getMessages(
                    authentication.getName(),
                    conversationId
                );

        return ResponseEntity.ok(messages);
    }
}
