
package com.connectly.connectly.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "users",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_user_email",
            columnNames = "email"
        ),
        @UniqueConstraint(
            name = "uk_user_connect_id",
            columnNames = "connect_id"
        )
    }
)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(nullable = false)
    private String password;

    @Column(name = "connect_id", unique = true, length = 20)
    private String connectId;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    @Column(nullable = false)
    private boolean enabled = true;

    // =====================================
    // ONLINE / OFFLINE PRESENCE
    // =====================================

    @Column(nullable = false)
    private boolean online = false;

    @Column(name = "last_seen")
    private LocalDateTime lastSeen;

    // =====================================
    // TIMESTAMPS
    // =====================================

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Column(length = 140)
    private String about;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(name = "avatar_key", length = 100)
    private String avatarKey;

    public String getAbout() { return about; }

    public void setAbout(String about) { this.about = about; }

    public String getAvatarKey() { return avatarKey; }

    public void setAvatarKey(String avatarKey) { this.avatarKey = avatarKey; }

    public User() {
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

    // =====================================
    // ID
    // =====================================

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    // =====================================
    // NAME
    // =====================================

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    // =====================================
    // EMAIL
    // =====================================

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    // =====================================
    // PASSWORD
    // =====================================

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    // =====================================
    // CONNECT ID
    // =====================================

    public String getConnectId() {
        return connectId;
    }

    public void setConnectId(String connectId) {
        this.connectId = connectId;
    }

    // =====================================
    // EMAIL VERIFICATION
    // =====================================

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    // =====================================
    // ACCOUNT STATUS
    // =====================================

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    // =====================================
    // ONLINE STATUS
    // =====================================

    public boolean isOnline() {
        return online;
    }

    public void setOnline(boolean online) {
        this.online = online;
    }

    // =====================================
    // LAST SEEN
    // =====================================

    public LocalDateTime getLastSeen() {
        return lastSeen;
    }

    public void setLastSeen(LocalDateTime lastSeen) {
        this.lastSeen = lastSeen;
    }

    // =====================================
    // CREATED TIMESTAMP
    // =====================================

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    // =====================================
    // UPDATED TIMESTAMP
    // =====================================

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
