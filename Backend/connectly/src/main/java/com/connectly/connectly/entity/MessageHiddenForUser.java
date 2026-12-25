
package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "message_hidden_for_users",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_hidden_message_user",
            columnNames = {"message_id", "user_id"}
        )
    }
)
public class MessageHiddenForUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private Message message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, updatable = false)
    private LocalDateTime hiddenAt;

    public MessageHiddenForUser() {
    }

    @PrePersist
    protected void onCreate() {
        hiddenAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Message getMessage() {
        return message;
    }

    public void setMessage(Message message) {
        this.message = message;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public LocalDateTime getHiddenAt() {
        return hiddenAt;
    }
}
