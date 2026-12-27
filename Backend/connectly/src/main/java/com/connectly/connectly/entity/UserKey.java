package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Public keys only. Old keys are kept so earlier messages stay decryptable. */
@Entity
@Table(name = "user_keys", indexes = @Index(name = "idx_user_keys_user", columnList = "user_id,active"))
public class UserKey {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "user_id", nullable = false) private Long userId;
    @Column(name = "public_key", nullable = false, length = 512) private String publicKey;
    @Column(nullable = false, length = 64) private String fingerprint;
    @Column(nullable = false) private boolean active = true;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long v) { userId = v; }
    public String getPublicKey() { return publicKey; }
    public void setPublicKey(String v) { publicKey = v; }
    public String getFingerprint() { return fingerprint; }
    public void setFingerprint(String v) { fingerprint = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { active = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
