-- pgvector extension + embedding column. Only applied on PostgreSQL
-- (this location is excluded from the test profile which uses H2).
CREATE EXTENSION IF NOT EXISTS vector;

ALTER TABLE document_chunks
    ADD COLUMN embedding vector(1536);

CREATE INDEX idx_doc_chunks_embedding
    ON document_chunks
    USING hnsw (embedding vector_cosine_ops);
