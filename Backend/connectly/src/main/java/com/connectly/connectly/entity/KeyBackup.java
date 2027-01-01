package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "key_backups",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_key_backup_user",
        columnNames = "user_id"
    )
)
public class KeyBackup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "encrypted_private_key", nullable = false, length = 4096)
    private String encryptedPrivateKey;

    @Column(nullable = false, length = 128)
    private String salt;

    @Column(nullable = false, length = 128)
    private String nonce;

    @Column(nullable = false)
    private Integer version = 1;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long value) { userId = value; }

    public String getEncryptedPrivateKey() { return encryptedPrivateKey; }
    public void setEncryptedPrivateKey(String value) {
        encryptedPrivateKey = value;
    }

    public String getSalt() { return salt; }
    public void setSalt(String value) { salt = value; }

    public String getNonce() { return nonce; }
    public void setNonce(String value) { nonce = value; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer value) { version = value; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

    @PreUpdate
    public void updateTimestamp() {
        updatedAt = LocalDateTime.now();
    }
}