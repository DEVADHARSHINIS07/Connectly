
package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "conversations")
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime lastMessageAt;

    @Column(nullable = false, length = 20)
    private String type = "DIRECT";

    @Column(length = 100)
    private String name;

    @Column(name = "disappearing_seconds")
    private Integer disappearingSeconds;

    @Column(name = "direct_key", unique = true, length = 41)
    private String directKey;

    public String getDirectKey() { return directKey; }

    public void setDirectKey(String directKey) { this.directKey = directKey; }

    public Conversation() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getLastMessageAt() {
        return lastMessageAt;
    }

    public void setLastMessageAt(LocalDateTime lastMessageAt) {
        this.lastMessageAt = lastMessageAt;
    }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getDisappearingSeconds() { return disappearingSeconds; }
    public void setDisappearingSeconds(Integer disappearingSeconds) { this.disappearingSeconds = disappearingSeconds; }
}
