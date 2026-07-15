-- =============================================================================
-- Nexus initial schema
-- All primary identifiers are UUIDs.
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "vector";

-- -----------------------------------------------------------------------------
-- users
-- -----------------------------------------------------------------------------
CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    username        VARCHAR(64)  NOT NULL UNIQUE,
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- workspaces
-- -----------------------------------------------------------------------------
CREATE TABLE workspaces (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    owner_id        UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name            VARCHAR(128) NOT NULL,
    description     TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- workspace_members (future collaboration)
-- -----------------------------------------------------------------------------
CREATE TABLE workspace_members (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    workspace_id    UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role            VARCHAR(16)  NOT NULL DEFAULT 'MEMBER',
    joined_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (workspace_id, user_id)
);

-- Owner is implicitly an OWNER member.
CREATE TYPE workspace_role AS ENUM ('OWNER', 'ADMIN', 'MEMBER', 'VIEWER');

-- -----------------------------------------------------------------------------
-- knowledge_spaces
-- -----------------------------------------------------------------------------
CREATE TABLE knowledge_spaces (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    workspace_id    UUID NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    name            VARCHAR(128) NOT NULL,
    description     TEXT,
    system_prompt   TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- documents
-- -----------------------------------------------------------------------------
DO $$ BEGIN
    CREATE TYPE document_status AS ENUM (
        'UPLOADED', 'VALIDATING', 'STORED', 'EXTRACTING',
        'NORMALIZING', 'CHUNKING', 'EMBEDDING', 'INDEXING',
        'READY', 'FAILED'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

CREATE TABLE documents (
    id                  UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    knowledge_space_id  UUID NOT NULL REFERENCES knowledge_spaces(id) ON DELETE CASCADE,
    original_filename   VARCHAR(512) NOT NULL,
    stored_filename     VARCHAR(512) NOT NULL,
    mime_type           VARCHAR(128) NOT NULL,
    file_size           BIGINT       NOT NULL,
    checksum            VARCHAR(64)  NOT NULL,
    status              document_status NOT NULL DEFAULT 'UPLOADED',
    page_count          INTEGER,
    chunk_count         INTEGER,
    failure_reason      TEXT,
    uploaded_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    processed_at        TIMESTAMPTZ
);

-- -----------------------------------------------------------------------------
-- document_chunks
-- -----------------------------------------------------------------------------
CREATE TABLE document_chunks (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    document_id     UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    chunk_index     INTEGER NOT NULL,
    content         TEXT NOT NULL,
    page_number     INTEGER,
    section_title   VARCHAR(512),
    token_count     INTEGER,
    start_offset    INTEGER,
    end_offset      INTEGER,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (document_id, chunk_index)
);

-- -----------------------------------------------------------------------------
-- conversations
-- -----------------------------------------------------------------------------
CREATE TABLE conversations (
    id                  UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    knowledge_space_id  UUID NOT NULL REFERENCES knowledge_spaces(id) ON DELETE CASCADE,
    title               VARCHAR(255) NOT NULL DEFAULT 'New Conversation',
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- conversation_documents (explicit source selection)
-- -----------------------------------------------------------------------------
CREATE TABLE conversation_documents (
    conversation_id     UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    document_id         UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    PRIMARY KEY (conversation_id, document_id)
);

-- -----------------------------------------------------------------------------
-- messages
-- -----------------------------------------------------------------------------
DO $$ BEGIN
    CREATE TYPE message_role AS ENUM ('USER', 'ASSISTANT', 'SYSTEM');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

CREATE TABLE messages (
    id                  UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    conversation_id     UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    role                message_role NOT NULL,
    content             TEXT NOT NULL,
    model               VARCHAR(128),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- message_citations
-- -----------------------------------------------------------------------------
CREATE TABLE message_citations (
    id                  UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    message_id          UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    document_id         UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    chunk_id            UUID REFERENCES document_chunks(id) ON DELETE SET NULL,
    citation_number     INTEGER NOT NULL,
    page_number         INTEGER,
    quote               TEXT,
    similarity_score    DOUBLE PRECISION
);

-- -----------------------------------------------------------------------------
-- refresh_tokens
-- -----------------------------------------------------------------------------
CREATE TABLE refresh_tokens (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash      VARCHAR(255) NOT NULL UNIQUE,
    expires_at      TIMESTAMPTZ NOT NULL,
    revoked_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- =============================================================================
-- Indexes
-- =============================================================================
CREATE INDEX idx_documents_knowledge_space ON documents(knowledge_space_id);
CREATE INDEX idx_documents_status          ON documents(status);
CREATE INDEX idx_document_chunks_document  ON document_chunks(document_id);
CREATE INDEX idx_conversations_space       ON conversations(knowledge_space_id);
CREATE INDEX idx_messages_conversation     ON messages(conversation_id);
CREATE INDEX idx_message_citations_message ON message_citations(message_id);
CREATE INDEX idx_workspace_members_ws      ON workspace_members(workspace_id);
CREATE INDEX idx_workspace_members_user    ON workspace_members(user_id);
CREATE INDEX idx_refresh_tokens_user       ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_hash       ON refresh_tokens(token_hash);

-- updated_at maintenance trigger
CREATE OR REPLACE FUNCTION nexus_touch_updated_at() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END $$ LANGUAGE plpgsql;

DO $$
DECLARE t text;
BEGIN
    FOR t IN SELECT unnest(ARRAY[
        'users','workspaces','knowledge_spaces','documents','conversations'
    ]) LOOP
        EXECUTE format(
            'DROP TRIGGER IF EXISTS trg_%I_touch ON %I; '
            'CREATE TRIGGER trg_%I_touch BEFORE UPDATE ON %I '
            'FOR EACH ROW EXECUTE FUNCTION nexus_touch_updated_at();', t, t, t, t);
    END LOOP;
END $$;
