package com.connectly.connectly.service;

import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.ConversationMemberRepository;
import com.connectly.connectly.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/** A contact is someone you share a two-person conversation with and have no block with. */
@Service
public class ContactService {
    private final UserRepository users;
    private final ConversationMemberRepository members;
    private final PrivacyService privacy;

    public ContactService(UserRepository users, ConversationMemberRepository members, PrivacyService privacy) {
        this.users = users;
        this.members = members;
        this.privacy = privacy;
    }

    public User me(String email) {
        return users.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    @Transactional(readOnly = true)
    public List<User> contacts(Long userId) {
        return members.findByUser_Id(userId).stream()
                .filter(m -> "DIRECT".equals(m.getConversation().getType()))
                .flatMap(m -> members.findByConversation_Id(m.getConversation().getId()).stream())
                .map(m -> m.getUser())
                .filter(u -> !u.getId().equals(userId) && u.isEnabled() && !privacy.isBlocked(userId, u.getId()))
                .distinct()
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean isContact(Long userId, Long otherId) {
        return contacts(userId).stream().anyMatch(u -> u.getId().equals(otherId));
    }
}
