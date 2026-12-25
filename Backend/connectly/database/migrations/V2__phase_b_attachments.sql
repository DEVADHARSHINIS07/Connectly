-- Connectly Phase B: image, video, documents, audio and voice attachments
-- Run once after V1. Preserve all existing message rows.
CREATE TABLE IF NOT EXISTS message_attachments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    message_id BIGINT NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    storage_key VARCHAR(80) NOT NULL,
    content_type VARCHAR(120) NOT NULL,
    attachment_type VARCHAR(20) NOT NULL,
    file_size BIGINT NOT NULL,
    uploaded_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_message_attachments_storage_key UNIQUE (storage_key),
    CONSTRAINT fk_message_attachments_message
        FOREIGN KEY (message_id) REFERENCES messages(id),
    INDEX idx_message_attachments_message (message_id)
) ENGINE=InnoDB;
