-- MySQL 8+. Take a backup first. Run once, after V1..V8.
ALTER TABLE users
  ADD COLUMN about VARCHAR(140) NULL,
  ADD COLUMN avatar_key VARCHAR(100) NULL;

ALTER TABLE conversations ADD COLUMN direct_key VARCHAR(41) NULL;

-- Backfill one key per pair (the oldest conversation wins if duplicates exist).
UPDATE conversations c
JOIN (
  SELECT MIN(p.conversation_id) AS id, p.pair_key
  FROM (
    SELECT cm.conversation_id, CONCAT(MIN(cm.user_id), ':', MAX(cm.user_id)) AS pair_key
    FROM conversation_members cm
    JOIN conversations d ON d.id = cm.conversation_id AND d.type = 'DIRECT'
    GROUP BY cm.conversation_id
    HAVING COUNT(*) = 2
  ) p
  GROUP BY p.pair_key
) k ON k.id = c.id
SET c.direct_key = k.pair_key;

ALTER TABLE conversations ADD CONSTRAINT uk_conversations_direct_key UNIQUE (direct_key);

CREATE TABLE IF NOT EXISTS user_keys (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  public_key VARCHAR(512) NOT NULL,
  fingerprint VARCHAR(64) NOT NULL,
  active BIT(1) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  INDEX idx_user_keys_user (user_id, active)
);

CREATE TABLE IF NOT EXISTS stories (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  owner_id BIGINT NOT NULL,
  text VARCHAR(700) NULL,
  storage_key VARCHAR(100) NULL,
  content_type VARCHAR(100) NULL,
  created_at DATETIME(6) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  INDEX idx_stories_owner_expiry (owner_id, expires_at)
);

CREATE TABLE IF NOT EXISTS story_views (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  story_id BIGINT NOT NULL,
  viewer_id BIGINT NOT NULL,
  viewed_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_story_view UNIQUE (story_id, viewer_id)
);

CREATE TABLE IF NOT EXISTS starred_messages (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  message_id BIGINT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_star UNIQUE (user_id, message_id)
);

CREATE TABLE IF NOT EXISTS call_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT NOT NULL,
  caller_id BIGINT NOT NULL,
  callee_id BIGINT NOT NULL,
  call_type VARCHAR(10) NOT NULL,
  status VARCHAR(20) NOT NULL,
  started_at DATETIME(6) NOT NULL,
  answered_at DATETIME(6) NULL,
  ended_at DATETIME(6) NULL,
  INDEX idx_calls_caller (caller_id, status),
  INDEX idx_calls_callee (callee_id, status)
);

-- Old GROUP conversations are no longer accessible through the API. Their rows are kept.
-- The old group receipt table (from V8) is unused and can be dropped later if you wish.
