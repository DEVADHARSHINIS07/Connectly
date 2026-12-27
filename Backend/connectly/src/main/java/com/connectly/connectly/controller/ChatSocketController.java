
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.ChatMessageRequest;
import com.connectly.connectly.dto.DeleteMessageRequest;
import com.connectly.connectly.dto.EditMessageRequest;
import com.connectly.connectly.dto.MessageChangeEvent;
import com.connectly.connectly.dto.MessageDeliveredRequest;
import com.connectly.connectly.dto.MessageReadRequest;
import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.dto.MessageStatusEvent;
import com.connectly.connectly.dto.TypingRequest;
import com.connectly.connectly.dto.TypingStatusEvent;

import com.connectly.connectly.service.ChatService;

import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.List;

@Controller
public class ChatSocketController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatSocketController(
            ChatService chatService,
            SimpMessagingTemplate messagingTemplate) {

        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    // =====================================
    // SEND MESSAGE
    // =====================================

    @MessageMapping("/chat.send")
    public void sendMessage(
            @Payload ChatMessageRequest request,
            Principal principal) {

        requirePrincipal(principal);

        if (request == null || request.conversationId() == null) {
            throw new IllegalArgumentException(
                    "Conversation id is required"
            );
        }

        MessageResponse saved = chatService.saveMessage(
                principal.getName(),
                request.conversationId(),
                request.content(),
                request.replyToMessageId()
        );

        messagingTemplate.convertAndSend(
                "/topic/conversations/" + request.conversationId(),
                saved
        );
    }

    // =====================================
    // MESSAGE DELIVERED
    // =====================================

    @MessageMapping("/chat.delivered")
    public void markDelivered(
            @Payload MessageDeliveredRequest request,
            Principal principal) {

        requirePrincipal(principal);
        if (request == null || request.messageId() == null) {
            throw new IllegalArgumentException("Message id is required");
        }

        MessageResponse updated =
                chatService.markMessageDelivered(
                        principal.getName(), request.messageId());

        String senderEmail =
                chatService.getMessageSenderEmail(updated.id());

        MessageStatusEvent event = new MessageStatusEvent(
                updated.id(),
                chatService.getMessageConversationId(updated.id()),
                updated.status(),
                updated.deliveredAt(),
                updated.readAt()
        );

        messagingTemplate.convertAndSendToUser(
                senderEmail,
                "/queue/message-status",
                event
        );
    }

    // =====================================
    // MESSAGE READ
    // =====================================

    @MessageMapping("/chat.read")
    public void markRead(
            @Payload MessageReadRequest request,
            Principal principal) {

        requirePrincipal(principal);
        if (request == null || request.conversationId() == null) {
            throw new IllegalArgumentException("Conversation id is required");
        }

        List<MessageResponse> updatedMessages =
                chatService.markConversationRead(
                        principal.getName(), request.conversationId());

        for (MessageResponse updated : updatedMessages) {

            String senderEmail =
                    chatService.getMessageSenderEmail(updated.id());

            MessageStatusEvent event = new MessageStatusEvent(
                    updated.id(),
                    request.conversationId(),
                    updated.status(),
                    updated.deliveredAt(),
                    updated.readAt()
            );

            messagingTemplate.convertAndSendToUser(
                    senderEmail,
                    "/queue/message-status",
                    event
            );
        }
    }

    // =====================================
    // REAL-TIME TYPING INDICATOR
    // =====================================

    @MessageMapping("/chat.typing")
    public void handleTyping(
            @Payload TypingRequest request,
            Principal principal) {

        requirePrincipal(principal);

        if (request == null || request.conversationId() == null) {
            throw new IllegalArgumentException(
                    "Conversation id is required"
            );
        }

        chatService.validateConversationMember(principal.getName(), request.conversationId());
        String senderName = chatService.getUserName(principal.getName());
        TypingStatusEvent event = new TypingStatusEvent(
                request.conversationId(), senderName, request.typing());

        String receiverEmail = chatService.getOtherMemberEmail(
                principal.getName(), request.conversationId());
        messagingTemplate.convertAndSendToUser(receiverEmail, "/queue/typing", event);
    }

    // =====================================
    // EDIT MESSAGE
    // =====================================

    @MessageMapping("/chat.edit")
    public void editMessage(
            @Payload EditMessageRequest request,
            Principal principal) {

        requirePrincipal(principal);

        if (request == null || request.getMessageId() == null) {
            throw new IllegalArgumentException(
                    "Message id is required"
            );
        }

        MessageResponse updated =
                chatService.editMessage(
                        principal.getName(),
                        request.getMessageId(),
                        request.getContent()
                );

        Long conversationId =
                chatService.getMessageConversationId(updated.id());

        MessageChangeEvent event = new MessageChangeEvent(
                "EDITED",
                conversationId,
                updated.id(),
                updated
        );

        messagingTemplate.convertAndSend(
                "/topic/conversations/" + conversationId,
                event
        );
    }

    // =====================================
    // DELETE MESSAGE FOR ME
    // =====================================

    @MessageMapping("/chat.deleteForMe")
    public void deleteMessageForMe(
            @Payload DeleteMessageRequest request,
            Principal principal) {

        requirePrincipal(principal);

        if (request == null || request.getMessageId() == null) {
            throw new IllegalArgumentException(
                    "Message id is required"
            );
        }

        // Existing service method returns void.
        chatService.deleteMessageForMe(
                principal.getName(),
                request.getMessageId()
        );

        Long conversationId =
                chatService.getMessageConversationId(
                        request.getMessageId()
                );

        MessageChangeEvent event = new MessageChangeEvent(
                "DELETED_FOR_ME",
                conversationId,
                request.getMessageId(),
                null
        );

        // Send only to the user who requested deletion.
        messagingTemplate.convertAndSendToUser(
                principal.getName(),
                "/queue/message-actions",
                event
        );
    }

    // =====================================
    // DELETE MESSAGE FOR EVERYONE
    // =====================================

    @MessageMapping("/chat.deleteForEveryone")
    public void deleteMessageForEveryone(
            @Payload DeleteMessageRequest request,
            Principal principal) {

        requirePrincipal(principal);

        if (request == null || request.getMessageId() == null) {
            throw new IllegalArgumentException(
                    "Message id is required"
            );
        }

        MessageResponse updated =
                chatService.deleteMessageForEveryone(
                        principal.getName(),
                        request.getMessageId()
                );

        Long conversationId =
                chatService.getMessageConversationId(updated.id());

        MessageChangeEvent event = new MessageChangeEvent(
                "DELETED_FOR_EVERYONE",
                conversationId,
                updated.id(),
                updated
        );

        messagingTemplate.convertAndSend(
                "/topic/conversations/" + conversationId,
                event
        );
    }

    // =====================================
    // REAL-TIME MESSAGE REACTION
    // =====================================

    @MessageMapping("/chat.react")
    public void reactToMessage(
            @Payload com.connectly.connectly.dto.ReactionRequest request,
            Principal principal) {
        requirePrincipal(principal);
        if (request == null || request.messageId() == null) {
            throw new IllegalArgumentException("Message id is required");
        }
        MessageResponse updated = chatService.addReaction(
                principal.getName(), request.messageId(), request.emoji());
        Long conversationId = chatService.getMessageConversationId(updated.id());
        MessageChangeEvent event = new MessageChangeEvent(
                "REACTION_UPDATED", conversationId, updated.id(), updated);
        messagingTemplate.convertAndSend(
                "/topic/conversations/" + conversationId, event);
    }

    // =====================================
    // AUTHENTICATION CHECK
    // =====================================

    private void requirePrincipal(Principal principal) {

        if (principal == null) {
            throw new IllegalArgumentException(
                    "Not authenticated"
            );
        }
    }

    // =====================================
    // EXCEPTION HANDLER
    // =====================================

    @MessageExceptionHandler
    @SendToUser("/queue/errors")
    public String handleException(Exception exception) {

        return exception.getMessage();
    }

    // Sends validation errors (bad envelope, blocked user, ...) back to the sender only.
    @org.springframework.messaging.handler.annotation.MessageExceptionHandler(IllegalArgumentException.class)
    @org.springframework.messaging.simp.annotation.SendToUser(destinations = "/queue/errors", broadcast = false)
    public java.util.Map<String, String> handleSocketError(IllegalArgumentException ex) {
        return java.util.Map.of("error", ex.getMessage());
    }
}
