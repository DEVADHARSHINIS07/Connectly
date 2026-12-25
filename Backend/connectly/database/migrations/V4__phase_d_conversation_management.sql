-- Connectly Phase D: per-user archive, pin, mute, clear and delete state
CREATE TABLE IF NOT EXISTS conversation_user_settings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    archived BIT(1) NOT NULL DEFAULT b'0',
    pinned BIT(1) NOT NULL DEFAULT b'0',
    muted BIT(1) NOT NULL DEFAULT b'0',
    cleared_at DATETIME(6) NULL,
    deleted_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_conversation_user_setting UNIQUE (conversation_id, user_id),
    CONSTRAINT fk_conversation_settings_conversation FOREIGN KEY (conversation_id) REFERENCES conversations(id),
    CONSTRAINT fk_conversation_settings_user FOREIGN KEY (user_id) REFERENCES users(id),
    INDEX idx_conversation_settings_user (user_id)
) ENGINE=InnoDB;
