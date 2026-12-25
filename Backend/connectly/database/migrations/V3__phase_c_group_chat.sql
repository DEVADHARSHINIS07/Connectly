-- Connectly Phase C: group conversations and membership roles
-- Existing conversations are marked DIRECT and existing members are MEMBER.
ALTER TABLE conversations
    ADD COLUMN type VARCHAR(20) NOT NULL DEFAULT 'DIRECT',
    ADD COLUMN name VARCHAR(100) NULL;

ALTER TABLE conversation_members
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'MEMBER';
