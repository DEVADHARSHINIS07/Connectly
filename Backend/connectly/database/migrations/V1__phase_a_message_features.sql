-- Connectly Phase A: reply, forward, reactions, search and pagination
-- Backup the connectly database before applying this migration.
-- Run once against the existing `connectly` database. Do NOT drop existing tables.

ALTER TABLE messages
    ADD COLUMN reply_to_message_id BIGINT NULL,
    ADD COLUMN forwarded BIT(1) NOT NULL DEFAULT b'0',
    ADD COLUMN forwarded_from_message_id BIGINT NULL;

ALTER TABLE messages
    ADD CONSTRAINT fk_messages_reply_to
    FOREIGN KEY (reply_to_message_id) REFERENCES messages(id);

CREATE INDEX idx_messages_conversation_sent_at
    ON messages (conversation_id, sent_at);

CREATE TABLE IF NOT EXISTS message_reactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    message_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    emoji VARCHAR(16) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_message_reaction_user_emoji
        UNIQUE (message_id, user_id, emoji),
    CONSTRAINT fk_message_reactions_message
        FOREIGN KEY (message_id) REFERENCES messages(id),
    CONSTRAINT fk_message_reactions_user
        FOREIGN KEY (user_id) REFERENCES users(id),
    INDEX idx_message_reactions_message (message_id)
) ENGINE=InnoDB;
