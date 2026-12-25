-- Connectly Phase F: disappearing messages, scheduled messages and pinned messages
ALTER TABLE conversations ADD COLUMN disappearing_seconds INT NULL;
ALTER TABLE messages
    ADD COLUMN expires_at DATETIME(6) NULL,
    ADD COLUMN expired BIT(1) NOT NULL DEFAULT b'0';

CREATE TABLE IF NOT EXISTS scheduled_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    sender_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    scheduled_at DATETIME(6) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    sent_message_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_scheduled_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations(id),
    CONSTRAINT fk_scheduled_messages_sender FOREIGN KEY (sender_id) REFERENCES users(id),
    INDEX idx_scheduled_messages_due (status, scheduled_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS conversation_pinned_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    message_id BIGINT NOT NULL,
    pinned_by_user_id BIGINT NOT NULL,
    pinned_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_pinned_conversation_message UNIQUE (conversation_id, message_id),
    CONSTRAINT fk_pinned_conversation FOREIGN KEY (conversation_id) REFERENCES conversations(id),
    CONSTRAINT fk_pinned_message FOREIGN KEY (message_id) REFERENCES messages(id),
    CONSTRAINT fk_pinned_user FOREIGN KEY (pinned_by_user_id) REFERENCES users(id)
) ENGINE=InnoDB;
