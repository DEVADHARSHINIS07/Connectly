-- Group chat delivery/read receipts per recipient.
CREATE TABLE IF NOT EXISTS message_recipient_receipts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    message_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SENT',
    delivered_at DATETIME(6) NULL,
    read_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_message_recipient_receipt UNIQUE (message_id, user_id),
    CONSTRAINT fk_receipts_message FOREIGN KEY (message_id) REFERENCES messages(id),
    CONSTRAINT fk_receipts_user FOREIGN KEY (user_id) REFERENCES users(id),
    INDEX idx_receipts_user_status (user_id, status)
) ENGINE=InnoDB;
