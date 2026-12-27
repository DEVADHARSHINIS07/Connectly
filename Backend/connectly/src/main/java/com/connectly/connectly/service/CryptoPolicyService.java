package com.connectly.connectly.service;

import com.connectly.connectly.crypto.E2eeEnvelope;
import com.connectly.connectly.entity.UserKey;
import com.connectly.connectly.repository.ConversationMemberRepository;
import com.connectly.connectly.repository.UserKeyRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CryptoPolicyService {
    private final UserKeyRepository keys;
    private final ConversationMemberRepository members;
    private final boolean required;

    public CryptoPolicyService(UserKeyRepository keys, ConversationMemberRepository members,
                               @Value("${app.e2ee.required:true}") boolean required) {
        this.keys = keys;
        this.members = members;
        this.required = required;
    }

    public boolean isRequired() { return required; }

    public void checkText(String content, Long senderId, Long conversationId) {
        checkText(content, senderId, conversationId, false);
    }

    public void checkText(String content, Long senderId, Long conversationId, boolean mustEncrypt) {
        if (!required && !mustEncrypt && !E2eeEnvelope.looksEncrypted(content)) {
            if (content.length() > 4000) throw new IllegalArgumentException("Message is too long (max 4000 characters)");
            return;
        }
        E2eeEnvelope envelope = E2eeEnvelope.parse(content);
        Long otherId = members.findByConversation_Id(conversationId).stream()
                .map(m -> m.getUser().getId())
                .filter(id -> !id.equals(senderId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Other participant not found"));
        requireActive(envelope.senderKeyId(), senderId);
        requireActive(envelope.recipientKeyId(), otherId);
    }

    private void requireActive(long keyId, Long ownerId) {
        keys.findById(keyId)
                .filter(k -> k.isActive() && k.getUserId().equals(ownerId))
                .map(UserKey::getId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Encryption key is missing or outdated; fetch the latest keys and encrypt again"));
    }
}
