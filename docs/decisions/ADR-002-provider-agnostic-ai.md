# ADR-002: Provider-Agnostic AI via OpenAI-Compatible API

## Status
Accepted

## Context
The Nexus project required an AI provider strategy for accessing large language models and embedding models. Several approaches were considered:
1. Hardcoding to a specific provider (e.g., OpenAI)
2. Supporting multiple provider-specific SDKs/adapters
3. Standardizing on OpenAI-compatible API interface only

Key considerations included:
- Development complexity and maintenance overhead
- Flexibility to switch between providers
- Access to provider-specific features
- Maturity of integration libraries (particularly with Spring AI)
- Industry standardization trends
- Future-proofing against provider lock-in

## Decision
We decided to support only OpenAI-compatible APIs, but explicitly allow ANY provider that implements this interface.

### Key Reasons:
1. **Spring AI Maturity**: Spring AI's OpenAI module is the most mature and well-supported integration
2. **Industry Standard**: OpenAI-compatible API has become a de facto standard supported by Ollama, vLLM, LM Studio, Azure OpenAI, and many others
3. **Reduced Complexity**: Avoids maintaining multiple provider adapters and dealing with different SDKs
4. **Provider Independence**: Chat and embedding providers can be different services (e.g., local Ollama for chat, remote API for embeddings)
5. **Simplified Configuration**: Single configuration approach regardless of underlying provider
6. **Future Flexibility**: Easy to switch providers by changing environment variables only

### Configuration Approach:
- AI_CHAT_BASE_URL: Base URL for chat/completions endpoint
- AI_CHAT_API_KEY: Authentication key for chat service
- AI_CHAT_MODEL: Model identifier for chat completions
- AI_EMBEDDING_BASE_URL: Base URL for embeddings endpoint
- AI_EMBEDDING_API_KEY: Authentication key for embedding service
- AI_EMBEDDING_MODEL: Model identifier for embeddings

This allows configurations like:
- Chat: Local Ollama (http://localhost:11434/v1) with llama3
- Embeddings: Remote API (https://api.example.com/v1) with nomic-embed-text