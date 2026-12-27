package com.connectly.connectly.controller;

import com.connectly.connectly.dto.ConversationResponse;
import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.entity.Message;
import com.connectly.connectly.entity.StarredMessage;
import com.connectly.connectly.repository.MessageRepository;
import com.connectly.connectly.repository.StarredMessageRepository;
import com.connectly.connectly.service.ChatService;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatExtrasController {
    public record Starred(Long conversationId, MessageResponse message) {}

    private final ChatService chat;
    private final MessageRepository messages;
    private final StarredMessageRepository stars;

    public ChatExtrasController(ChatService chat, MessageRepository messages, StarredMessageRepository stars) {
        this.chat = chat;
        this.messages = messages;
        this.stars = stars;
    }

    @PostMapping("/messages/{messageId}/star")
    @Transactional
    public void star(@PathVariable Long messageId, Authentication a) {
        Message message = messages.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));
        chat.validateConversationMember(a.getName(), message.getConversation().getId());
        Long me = chat.getUserId(a.getName());
        if (stars.findByUserIdAndMessageId(me, messageId).isEmpty()) stars.save(new StarredMessage(me, messageId));
    }

    @DeleteMapping("/messages/{messageId}/star")
    @Transactional
    public void unstar(@PathVariable Long messageId, Authentication a) {
        stars.findByUserIdAndMessageId(chat.getUserId(a.getName()), messageId).ifPresent(stars::delete);
    }

    @GetMapping("/starred")
    @Transactional(readOnly = true)
    public List<Starred> starred(Authentication a) {
        Map<Long, List<MessageResponse>> visible = new LinkedHashMap<>();
        List<Starred> result = new ArrayList<>();
        for (StarredMessage star : stars.findByUserIdOrderByCreatedAtDesc(chat.getUserId(a.getName()))) {
            messages.findById(star.getMessageId()).ifPresent(m -> {
                Long cid = m.getConversation().getId();
                visible.computeIfAbsent(cid, id -> chat.getMessages(a.getName(), id)).stream()
                        .filter(r -> r.id().equals(m.getId())).findFirst()
                        .ifPresent(r -> result.add(new Starred(cid, r)));
            });
        }
        return result;
    }

    /** Unread count per conversation (archived ones are not included). */
    @GetMapping("/unread")
    public Map<Long, Long> unread(Authentication a) {
        Long me = chat.getUserId(a.getName());
        Map<Long, Long> counts = new LinkedHashMap<>();
        for (ConversationResponse c : chat.getConversations(a.getName())) {
            long n = chat.getMessages(a.getName(), c.id()).stream()
                    .filter(m -> !m.senderId().equals(me) && !"READ".equals(String.valueOf(m.status())))
                    .count();
            if (n > 0) counts.put(c.id(), n);
        }
        return counts;
    }

    /** Messages with attachments, newest first (shared media screen). */
    @GetMapping("/conversations/{conversationId}/media")
    public List<MessageResponse> media(@PathVariable Long conversationId, Authentication a) {
        List<MessageResponse> result = new ArrayList<>(chat.getMessages(a.getName(), conversationId).stream()
                .filter(m -> !m.attachments().isEmpty()).toList());
        java.util.Collections.reverse(result);
        return result;
    }
}
