package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "starred_messages", uniqueConstraints = @UniqueConstraint(name = "uk_star", columnNames = {"user_id", "message_id"}))
public class StarredMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "user_id", nullable = false) private Long userId;
    @Column(name = "message_id", nullable = false) private Long messageId;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt = LocalDateTime.now();

    public StarredMessage() {}
    public StarredMessage(Long userId, Long messageId) { this.userId = userId; this.messageId = messageId; }
    public Long getMessageId() { return messageId; }
}
