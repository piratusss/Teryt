-- Enable pgvector extension for vector similarity search and embeddings
CREATE EXTENSION IF NOT EXISTS vector;

-- Table storing BGE-M3 (1024-dim) semantic embeddings for TERC territorial units
-- Note: `terc` uses a temporal (SCD Type 2) schema where PK is `id (UUID)` and `code` is non-unique across years.
-- `terc_code` provides a unique logical link to `terc.code` (consistent with `border.terc_code`),
-- while `terc_id` provides an optional FK to a specific temporal `terc` record with ON DELETE CASCADE.
CREATE TABLE IF NOT EXISTS terc_embeddings
(
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    terc_code  CHAR(7)      NOT NULL,
    terc_id    UUID         NULL,
    content    TEXT         NOT NULL,
    embedding  vector(1024) NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_terc_embeddings_terc_code UNIQUE (terc_code),
    CONSTRAINT fk_terc_embeddings_terc FOREIGN KEY (terc_id)
        REFERENCES terc (id)
        ON DELETE CASCADE
);

-- Index supporting FK lookups and cascade deletes on terc_id
CREATE INDEX IF NOT EXISTS idx_terc_embeddings_terc_id
    ON terc_embeddings (terc_id);

-- HNSW index for fast approximate nearest neighbor cosine similarity search (bge-m3)
CREATE INDEX IF NOT EXISTS idx_terc_embeddings_embedding_hnsw
    ON terc_embeddings
    USING hnsw (embedding vector_cosine_ops);
