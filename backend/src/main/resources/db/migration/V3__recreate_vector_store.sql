-- The vector_store table is owned by Spring AI (PgVectorStore), not Flyway.
-- It was first created with a 1536-dim column (the app default), but the
-- configured embedding model ("auto") returns 3072-dim vectors, causing
-- "expected 1536 dimensions, not 3072" on insert. Drop the stale table so
-- Spring AI's initialize-schema recreates it with the correct dimension
-- (spring.ai.vectorstore.pgvector.dimensions, overridable via
-- AI_EMBEDDING_DIMENSIONS). DROP IF EXISTS is a no-op on a fresh database.
DROP TABLE IF EXISTS vector_store;
