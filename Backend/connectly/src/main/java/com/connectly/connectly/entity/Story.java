package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "stories", indexes = @Index(name = "idx_stories_owner_expiry", columnList = "owner_id,expires_at"))
public class Story {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "owner_id", nullable = false) private Long ownerId;
    @Column(length = 700) private String text;
    @Column(name = "storage_key", length = 100) private String storageKey;
    @Column(name = "content_type", length = 100) private String contentType;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt = LocalDateTime.now();
    @Column(name = "expires_at", nullable = false) private LocalDateTime expiresAt = LocalDateTime.now().plusHours(24);

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long v) { ownerId = v; }
    public String getText() { return text; }
    public void setText(String v) { text = v; }
    public String getStorageKey() { return storageKey; }
    public void setStorageKey(String v) { storageKey = v; }
    public String getContentType() { return contentType; }
    public void setContentType(String v) { contentType = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
}
