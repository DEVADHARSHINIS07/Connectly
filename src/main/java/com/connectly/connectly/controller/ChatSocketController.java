package com.connectly.connectly.controller;

import com.connectly.connectly.dto.ChatMessageRequest;
import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.service.ChatService;

import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;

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

    // Client sends to: /app/chat.send
    // Everyone subscribed to /topic/conversations/{id} receives it
    @MessageMapping("/chat.send")
    public void sendMessage(
            @Payload ChatMessageRequest request,
            Principal principal) {

        if (principal == null) {
            throw new IllegalArgumentException(
                    "Not authenticated"
            );
        }

        // Validate membership + save to database
        MessageResponse saved = chatService.saveMessage(
                principal.getName(),
                request.conversationId(),
                request.content()
        );

        // Push to everyone subscribed to this conversation
        messagingTemplate.convertAndSend(
                "/topic/conversations/" + request.conversationId(),
                saved
        );
    }

    // Errors go only to the sender: /user/queue/errors
    @MessageExceptionHandler
    @SendToUser("/queue/errors")
    public String handleException(Exception exception) {
        return exception.getMessage();
    }
}
