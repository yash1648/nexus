# ADR-001: PostgreSQL with PGVector for Vector Storage

## Status
Accepted

## Context
The Nexus project required a vector database solution for implementing semantic search capabilities. Several options were evaluated including dedicated vector databases (Pinecone, Weaviate, Qdrant, Milvus) and extending the existing PostgreSQL installation with the PGVector extension.

The key considerations were:
- Infrastructure complexity and operational overhead
- Integration with existing Spring Boot application
- Performance characteristics for 768-dimensional embeddings (from nomic-embed-text)
- ACID transaction guarantees for data consistency
- Cost considerations for both development and production environments

## Decision
We decided to use PostgreSQL with the PGVector extension as our vector storage solution.

### Key Reasons:
1. **Infrastructure Simplicity**: Uses existing PostgreSQL instance, eliminating need for additional infrastructure components
2. **Spring AI Integration**: Native support for PGVector in Spring AI reduces integration complexity
3. **Performance**: HNSW index support provides efficient approximate nearest neighbor search for 768-dimensional vectors
4. **ACID Compliance**: Vector data benefits from same transactional guarantees as application data
5. **Operational Simplicity**: Single database system to monitor, backup, and maintain
6. **Cost Efficiency**: No additional licensing or managed service costs

### Configuration Details:
- Distance metric: COSINE_DISTANCE (optimal for text embeddings)
- Index type: HNSW (Hierarchical Navigable Small World) for efficient similarity search
- Dimensions: 768 (matching nomic-embed-text embedding dimensions)
- Table structure: Embeddings stored in dedicated table with foreign key references to content entities

## Consequences

### Positive:
- Zero additional infrastructure to provision and maintain
- Simplified backup and disaster recovery procedures
- Consistent performance characteristics with existing PostgreSQL usage
- Familiar operational tooling and monitoring
- Transactional consistency between vector data and application metadata

### Negative:
- Limited access to advanced vector database features (hybrid search, multi-tenant isolation, horizontal sharding)
- Potential performance limitations at extreme scale compared to purpose-built vector databases
- Manual index maintenance required for optimal performance

### Mitigation Strategies:
- Monitor query performance and adjust HNSW parameters as needed
- Consider horizontal partitioning strategies if single-instance limits are approached
- Evaluate migration path to dedicated vector database if requirements outgrow PostgreSQL capabilities