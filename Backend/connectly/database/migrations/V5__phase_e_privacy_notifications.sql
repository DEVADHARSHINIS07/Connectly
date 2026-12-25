-- Connectly Phase E: block lists, privacy controls and notification preferences
CREATE TABLE IF NOT EXISTS user_blocks (
    id BIGINT NOT NULL AUTO_INCREMENT,
    blocker_id BIGINT NOT NULL,
    blocked_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_block UNIQUE (blocker_id, blocked_id),
    CONSTRAINT fk_user_blocks_blocker FOREIGN KEY (blocker_id) REFERENCES users(id),
    CONSTRAINT fk_user_blocks_blocked FOREIGN KEY (blocked_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_privacy_settings (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    online_visibility VARCHAR(20) NOT NULL DEFAULT 'EVERYONE',
    last_seen_visibility VARCHAR(20) NOT NULL DEFAULT 'EVERYONE',
    PRIMARY KEY (id),
    CONSTRAINT uk_user_privacy_user UNIQUE (user_id),
    CONSTRAINT fk_user_privacy_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notification_preferences (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    message_notifications BIT(1) NOT NULL DEFAULT b'1',
    browser_notifications BIT(1) NOT NULL DEFAULT b'1',
    sound_enabled BIT(1) NOT NULL DEFAULT b'1',
    PRIMARY KEY (id),
    CONSTRAINT uk_notification_preferences_user UNIQUE (user_id),
    CONSTRAINT fk_notification_preferences_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;
