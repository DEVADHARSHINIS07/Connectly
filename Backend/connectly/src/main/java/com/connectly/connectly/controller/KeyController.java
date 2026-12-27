package com.connectly.connectly.controller;

import com.connectly.connectly.crypto.PublicKeys;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.entity.UserKey;
import com.connectly.connectly.repository.UserKeyRepository;
import com.connectly.connectly.service.ContactService;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/keys")
public class KeyController {
    public record PublishKeyRequest(String publicKey) {}
    public record KeyResponse(Long keyId, Long userId, String publicKey, String fingerprint, boolean active) {}

    private final UserKeyRepository keys;
    private final ContactService contacts;
    private final SimpMessagingTemplate messaging;

    public KeyController(UserKeyRepository keys, ContactService contacts, SimpMessagingTemplate messaging) {
        this.keys = keys;
        this.contacts = contacts;
        this.messaging = messaging;
    }

    @PutMapping("/me")
    @Transactional
    public KeyResponse publish(@RequestBody PublishKeyRequest request, Authentication auth) {
        User me = contacts.me(auth.getName());
        String publicKey = request == null || request.publicKey() == null ? "" : request.publicKey().trim();
        String fingerprint = PublicKeys.fingerprint(publicKey);
        UserKey current = keys.findFirstByUserIdAndActiveTrueOrderByIdDesc(me.getId()).orElse(null);
        if (current != null && current.getFingerprint().equals(fingerprint)) return response(current);
        keys.findByUserIdAndActiveTrue(me.getId()).forEach(k -> k.setActive(false));
        UserKey key = new UserKey();
        key.setUserId(me.getId());
        key.setPublicKey(publicKey);
        key.setFingerprint(fingerprint);
        KeyResponse saved = response(keys.save(key));
        // Peers should warn their user that the safety fingerprint changed.
        contacts.contacts(me.getId()).forEach(peer -> messaging.convertAndSendToUser(
                peer.getEmail(), "/queue/key-changes", Map.of("userId", me.getId(), "keyId", saved.keyId())));
        return saved;
    }

    @GetMapping("/me")
    public KeyResponse mine(Authentication auth) {
        return active(contacts.me(auth.getName()).getId());
    }

    @GetMapping("/users/{userId}")
    public KeyResponse ofUser(@PathVariable Long userId, Authentication auth) {
        requireAccess(auth, userId);
        return active(userId);
    }

    /** Older keys, needed to decrypt history after a key change. */
    @GetMapping("/{keyId}")
    public KeyResponse byId(@PathVariable Long keyId, Authentication auth) {
        UserKey key = keys.findById(keyId).orElseThrow(() -> new IllegalArgumentException("Key not found"));
        requireAccess(auth, key.getUserId());
        return response(key);
    }

    private void requireAccess(Authentication auth, Long ownerId) {
        User me = contacts.me(auth.getName());
        if (!me.getId().equals(ownerId) && !contacts.isContact(me.getId(), ownerId)) {
            throw new IllegalArgumentException("Key not available");
        }
    }

    private KeyResponse active(Long userId) {
        return keys.findFirstByUserIdAndActiveTrueOrderByIdDesc(userId).map(this::response)
                .orElseThrow(() -> new IllegalArgumentException("This user has not set up encryption yet"));
    }

    private KeyResponse response(UserKey k) {
        return new KeyResponse(k.getId(), k.getUserId(), k.getPublicKey(), k.getFingerprint(), k.isActive());
    }
}
