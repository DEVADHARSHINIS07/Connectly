
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.ConversationResponse;
import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.dto.MessageChangeEvent;
import com.connectly.connectly.dto.ForwardMessageRequest;
import com.connectly.connectly.dto.ReactionRequest;
import com.connectly.connectly.dto.PagedMessagesResponse;
import com.connectly.connectly.dto.ConversationSettingsRequest;
import com.connectly.connectly.dto.ConversationSettingsResponse;
import com.connectly.connectly.dto.DisappearingSettingsRequest;
import com.connectly.connectly.service.ChatService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatController(ChatService chatService, SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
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
    // Paginated history (newest first). Existing history endpoint remains unchanged.
    @GetMapping("/conversations/{conversationId}/messages/page")
    public ResponseEntity<PagedMessagesResponse> getMessagesPage(
            @PathVariable Long conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            Authentication authentication) {
        return ResponseEntity.ok(chatService.getMessagesPage(
                authentication.getName(), conversationId, page, size));
    }

    // Search messages with optional date range (ISO-8601 local date-time).
    @GetMapping("/conversations/{conversationId}/messages/search")
    public ResponseEntity<PagedMessagesResponse> searchMessages(
            @PathVariable Long conversationId,
            @RequestParam String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            Authentication authentication) {
        return ResponseEntity.ok(chatService.searchMessages(
                authentication.getName(), conversationId, q, from, to, page, size));
    }

    @PostMapping("/messages/{messageId}/forward")
    public ResponseEntity<MessageResponse> forwardMessage(
            @PathVariable Long messageId,
            @RequestBody ForwardMessageRequest request,
            Authentication authentication) {
        if (request == null || request.targetConversationId() == null) {
            throw new IllegalArgumentException("Target conversation id is required");
        }
        MessageResponse forwarded = chatService.forwardMessage(
                authentication.getName(), messageId, request.targetConversationId(), request.content());
        messagingTemplate.convertAndSend("/topic/conversations/" + request.targetConversationId(), forwarded);
        return ResponseEntity.ok(forwarded);
    }

    @PostMapping("/messages/{messageId}/reactions")
    public ResponseEntity<MessageResponse> addReaction(
            @PathVariable Long messageId,
            @RequestBody ReactionRequest request,
            Authentication authentication) {
        MessageResponse updated = chatService.addReaction(
                authentication.getName(), messageId, request == null ? null : request.emoji());
        Long conversationId = chatService.getMessageConversationId(messageId);
        messagingTemplate.convertAndSend("/topic/conversations/" + conversationId,
                new MessageChangeEvent("REACTION_UPDATED", conversationId, messageId, updated));
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/messages/{messageId}/reactions")
    public ResponseEntity<MessageResponse> removeReaction(
            @PathVariable Long messageId,
            @RequestParam String emoji,
            Authentication authentication) {
        MessageResponse updated = chatService.removeReaction(authentication.getName(), messageId, emoji);
        Long conversationId = chatService.getMessageConversationId(messageId);
        messagingTemplate.convertAndSend("/topic/conversations/" + conversationId,
                new MessageChangeEvent("REACTION_UPDATED", conversationId, messageId, updated));
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/conversations/archived")
    public ResponseEntity<List<ConversationResponse>> getArchivedConversations(Authentication authentication) {
        return ResponseEntity.ok(chatService.getArchivedConversations(authentication.getName()));
    }

    @PatchMapping("/conversations/{conversationId}/settings")
    public ResponseEntity<ConversationSettingsResponse> updateConversationSettings(
            @PathVariable Long conversationId, @RequestBody ConversationSettingsRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(chatService.updateConversationSettings(authentication.getName(), conversationId, request));
    }

    @PostMapping("/conversations/{conversationId}/clear")
    public ResponseEntity<ConversationSettingsResponse> clearConversation(
            @PathVariable Long conversationId, Authentication authentication) {
        return ResponseEntity.ok(chatService.clearConversation(authentication.getName(), conversationId));
    }

    @DeleteMapping("/conversations/{conversationId}")
    public ResponseEntity<ConversationSettingsResponse> deleteConversation(
            @PathVariable Long conversationId, Authentication authentication) {
        return ResponseEntity.ok(chatService.deleteConversationForUser(authentication.getName(), conversationId));
    }

    @PutMapping("/conversations/{conversationId}/disappearing")
    public ResponseEntity<Integer> updateDisappearing(
            @PathVariable Long conversationId, @RequestBody DisappearingSettingsRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(chatService.updateDisappearingSeconds(authentication.getName(), conversationId,
                request == null ? null : request.seconds()));
    }

    @GetMapping("/conversations/{conversationId}/disappearing")
    public ResponseEntity<Integer> getDisappearing(
            @PathVariable Long conversationId, Authentication authentication) {
        return ResponseEntity.ok(chatService.getDisappearingSeconds(authentication.getName(), conversationId));
    }

    @PostMapping("/conversations/{conversationId}/restore")
    public ResponseEntity<ConversationSettingsResponse> restoreConversation(
            @PathVariable Long conversationId, Authentication authentication) {
        return ResponseEntity.ok(chatService.restoreConversationForUser(authentication.getName(), conversationId));
    }

}
