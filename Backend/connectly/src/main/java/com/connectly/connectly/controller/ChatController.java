
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.ConversationResponse;
import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.dto.MessageChangeEvent;
import com.connectly.connectly.dto.ForwardMessageRequest;
import com.connectly.connectly.dto.ReactionRequest;
import com.connectly.connectly.dto.PagedMessagesResponse;
import com.connectly.connectly.dto.CreateGroupRequest;
import com.connectly.connectly.dto.AddGroupMemberRequest;
import com.connectly.connectly.dto.UpdateGroupRoleRequest;
import com.connectly.connectly.dto.GroupMemberResponse;
import com.connectly.connectly.dto.RenameGroupRequest;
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
                authentication.getName(), messageId, request.targetConversationId());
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

    @PostMapping("/groups")
    public ResponseEntity<ConversationResponse> createGroup(
            @RequestBody CreateGroupRequest request, Authentication authentication) {
        if (request == null) throw new IllegalArgumentException("Group details are required");
        return ResponseEntity.ok(chatService.createGroup(authentication.getName(), request.name(), request.memberIds()));
    }

    @GetMapping("/groups/{conversationId}/members")
    public ResponseEntity<List<GroupMemberResponse>> getGroupMembers(
            @PathVariable Long conversationId, Authentication authentication) {
        return ResponseEntity.ok(chatService.getGroupMembers(authentication.getName(), conversationId));
    }

    @PostMapping("/groups/{conversationId}/members")
    public ResponseEntity<GroupMemberResponse> addGroupMember(
            @PathVariable Long conversationId, @RequestBody AddGroupMemberRequest request,
            Authentication authentication) {
        if (request == null || request.userId() == null) throw new IllegalArgumentException("User id is required");
        return ResponseEntity.ok(chatService.addGroupMember(authentication.getName(), conversationId, request.userId()));
    }

    @DeleteMapping("/groups/{conversationId}/members/{userId}")
    public ResponseEntity<Void> removeGroupMember(
            @PathVariable Long conversationId, @PathVariable Long userId, Authentication authentication) {
        chatService.removeGroupMember(authentication.getName(), conversationId, userId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/groups/{conversationId}/members/{userId}/role")
    public ResponseEntity<GroupMemberResponse> updateGroupRole(
            @PathVariable Long conversationId, @PathVariable Long userId,
            @RequestBody UpdateGroupRoleRequest request, Authentication authentication) {
        return ResponseEntity.ok(chatService.updateGroupRole(authentication.getName(), conversationId, userId,
                request == null ? null : request.role()));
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

    @PatchMapping("/groups/{conversationId}/name")
    public ResponseEntity<ConversationResponse> renameGroup(
            @PathVariable Long conversationId, @RequestBody RenameGroupRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(chatService.renameGroup(authentication.getName(), conversationId,
                request == null ? null : request.name()));
    }

}
