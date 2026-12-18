
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.ChatMessageRequest;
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

        MessageResponse saved = chatService.saveMessage(
                principal.getName(),
                request.conversationId(),
                request.content()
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

        MessageResponse updated =
                chatService.markMessageDelivered(
                        principal.getName(),
                        request.messageId()
                );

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

        List<MessageResponse> updatedMessages =
                chatService.markConversationRead(
                        principal.getName(),
                        request.conversationId()
                );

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

        String receiverEmail =
                chatService.getOtherMemberEmail(
                        principal.getName(),
                        request.conversationId()
                );

        String senderName =
                chatService.getUserName(principal.getName());

        TypingStatusEvent event = new TypingStatusEvent(
                request.conversationId(),
                senderName,
                request.typing()
        );

        messagingTemplate.convertAndSendToUser(
                receiverEmail,
                "/queue/typing",
                event
        );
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
}
