
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.ChatMessageRequest;
import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.service.ChatService;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;

@Controller
@Validated
public class ChatWebSocketController {

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatWebSocketController(
            ChatService chatService,
            SimpMessagingTemplate messagingTemplate) {

        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat.send")
    public void sendMessage(
            @Valid @Payload ChatMessageRequest request,
            Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {
            throw new IllegalArgumentException(
                    "User is not authenticated"
            );
        }

        String email = authentication.getName();

        MessageResponse savedMessage =
                chatService.sendMessage(email, request);

        messagingTemplate.convertAndSend(
                "/topic/conversations/" + request.conversationId(),
                savedMessage
        );
    }
}
