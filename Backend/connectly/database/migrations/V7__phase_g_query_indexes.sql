-- Connectly Phase G: indexes for the most frequently used lookup paths.
CREATE INDEX idx_conversation_members_user_conversation
    ON conversation_members (user_id, conversation_id);
CREATE INDEX idx_messages_sender_status
    ON messages (sender_id, status);
CREATE INDEX idx_messages_expires_at
    ON messages (expires_at);
CREATE INDEX idx_hidden_user_message
    ON message_hidden_for_users (user_id, message_id);
