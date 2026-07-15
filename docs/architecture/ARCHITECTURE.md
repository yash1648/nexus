# Nexus Architecture

## A. Title and Overview

Nexus is an open-source, provider-agnostic AI knowledge workspace built with Spring Boot, Spring AI, and React. The system transforms document collections into queryable knowledge bases where users can ask natural-language questions and receive citation-grounded answers based solely on their uploaded documents.

Core capabilities include:
- Isolated knowledge spaces for document collections
- Multi-format document processing (PDF, DOCX, TXT, Markdown)
- Vector embeddings and semantic search via PGVector
- Retrieval-Augmented Generation (RAG) pipeline with query analysis, rewriting, retrieval, reranking, context building, generation, and citation validation
- Streaming AI responses via Server-Sent Events (SSE)
- Workspace and knowledge space organization with access controls
- Provider-agnostic AI integration through OpenAI-compatible APIs

## B. System Context Diagram

```
[Browser/React Client] 
       ↔️ REST/SSE (HTTP/HTTPS) 
       ↕️ 
[Spring Boot Backend] 
       ↔️ [PostgreSQL + PGVector Extension] 
       ↔️ [Local/S3 Object Storage] 
       ↕️ 
[OpenAI-Compatible AI APIs] 
       (Chat & Embedding Providers)
```

## C. Backend Module Architecture

The backend follows a feature-based package structure under `com.nexus`:

- **auth/** - Authentication and authorization
  - JWT token generation, validation, and refresh token handling
  - Registration, login, logout, and session management
  - Security filter chain with stateless JWT authentication
  - Public endpoints for auth, protected endpoints for resources

- **user/** - User entity and profile management
  - User registration, profile updates, and credential management
  - Password encoding with BCrypt

- **workspace/** - Top-level organizational containers
  - Workspace creation, listing, updating, deletion
  - Ownership and membership management
  - Resource isolation at the workspace level

- **knowledge/** - Isolated knowledge spaces (document collections)
  - Knowledge space CRUD operations within workspaces
  - System prompt customization for AI behavior
  - Access control based on workspace membership

- **document/** - Document management and ingestion pipeline
  - Upload, validation, storage, and metadata management
  - Document status tracking (UPLOADED, EXTRACTING, NORMALIZING, CHUNKING, EMBEDDING, INDEXING, READY, FAILED)
  - Background asynchronous processing via Spring `@Async`
  - Integration with StorageService for file persistence

- **conversation/** - Chat conversations and message management
  - Conversation creation, listing, retrieval, update, deletion
  - Message persistence with role tracking (USER, ASSISTANT, SYSTEM)
  - Source selection per conversation (which documents participate)
  - Message citation linking to source document chunks
  - Server-Sent Events (SSE) streaming for AI responses

- **ai/** - AI core: RAG pipeline and supporting components
  - **query/** - Query analysis and rewriting components
    - `NexusQueryAnalyzer`: Determines query intent (FACTUAL, EXPLANATION, COMPARISON, etc.) and extracts entities/keywords
    - `NexusQueryRewriter`: Transforms conversational queries using conversation history for context resolution
  - **retrieval/** - Vector storage interaction
    - `NexusRetriever`: Queries PGVector with knowledge-space isolation and optional document filtering
  - **reranking/** - Result scoring and reordering
    - `NexusReranker`: Applies composite scoring (vector 0.6, keyword 0.15, entity 0.15, heading 0.10)
  - **context/** - Context window construction
    - `NexusContextBuilder`: Deduplicates chunks, assigns citation IDs, respects token limits
  - **citation/** - Citation validation and normalization
    - `NexusCitationValidator`: Parses and validates model-generated citations against context sources
  - **service/** - Orchestration layer
    - `NexusRagService`: Orchestrates the 7-stage RAG pipeline (analyze → rewrite → retrieve → rerank → build context → generate → validate citations)

- **storage/** - File storage abstraction
  - `StorageService` interface with `LocalStorageService` and `S3StorageService` implementations
  - Storage key format: `{knowledgeSpaceId}/{documentId}/{storedFilename}`
  - Pluggable design allows switching between local dev and cloud production storage

- **common/** - Shared infrastructure components
  - Exception handling hierarchy (`NotFoundException`, `InvalidInputException`, etc.)
  - Standardized API response wrapper (`ApiResponse`)
  - Configuration classes (`CorsConfig`, `AsyncConfig`)
  - Request validation utilities
  - Cross-cutting concerns (logging, metrics, etc.)

## D. Document Ingestion Pipeline

The document ingestion pipeline processes uploaded files through six sequential stages:

```
Upload → Validate → Store → Extract → Normalize → Chunk → Embed → Index → READY
```

**Stage 1: Upload**
- Accepts multipart file uploads via REST endpoint
- Validates file type (allowlist: PDF, DOCX, TXT, MD) and size
- Generates SHA-256 checksum for duplicate detection
- Creates Document record with initial status `UPLOADED`
- Stores original file via StorageService

**Stage 2: Validation**
- Verifies file integrity and readability
- Confirms storage accessibility
- Transitions to `VALIDATING` then `STORED` status

**Stage 3: Extract**
- Routes file to appropriate extractor based on MIME type:
  - PDF: Apache PDFBox
  - DOCX: Apache POI
  - TXT/Markdown: Apache Tika
- Extracts raw text and metadata (page count, etc.)
- Updates status to `EXTRACTING`

**Stage 4: Normalize**
- Applies text normalization via DocumentNormalizer:
  - Unicode normalization (NFKC)
  - Line ending standardization (LF)
  - Whitespace normalization
  - Header/footer detection and removal
  - Preserves paragraph structure and page metadata
- Updates status to `NORMALIZING`

**Stage 5: Chunk**
- Splits normalized text into semantic chunks via DocumentChunker:
  - Target size: 700-1,000 tokens with 100-150 token overlap
  - Boundary preference: Section → Heading → Paragraph → Sentence → Token
  - Preserves chunk-level metadata (page number, section title)
- Persists chunk metadata to document_chunks table
- Updates status to `CHUNKING`

**Stage 6: Embed**
- Delegates to VectorIndexingService for embedding generation
- Uses Spring AI EmbeddingModel with OpenAI-compatible endpoint
- Each chunk becomes a vector document with metadata:
  ```json
  {
    "knowledgeSpaceId": "uuid",
    "documentId": "uuid", 
    "chunkId": "uuid",
    "filename": "spec.pdf",
    "pageNumber": 12,
    "sectionTitle": "Vector Search"
  }
  ```
- Updates status to `EMBEDDING`

**Stage 7: Index**
- VectorIndexingService writes embeddings to PGVector via Spring AI VectorStore
- Uses HNSW index for efficient similarity search
- Updates status to `INDEXING` then `READY` on completion

**Stage 8: READY**
- Document is available for querying in RAG pipeline
- Processing timestamps recorded
- Failure handling: On error, sets status to `FAILED` with sanitized error message
- Retry capability: Failed documents can be re-processed after cleaning stale vector records

**DocumentStatus Enum Values:**
- UPLOADED - File received and stored
- VALIDATING - Initial file checks in progress
- STORED - File securely stored awaiting processing
- EXTRACTING - Text extraction underway
- NORMALIZING - Text normalization applied
- CHUNKING - Document split into chunks
- EMBEDDING - Embeddings being generated
- INDEXING - Vectors written to database
- READY - Fully processed and queryable
- FAILED - Processing encountered unrecoverable error

## E. RAG Pipeline

The Nexus Retrieval-Augmented Generation pipeline consists of seven sequential stages:

**1. Query Analysis**
- Input: Raw user question
- Process: `NexusQueryAnalyzer` applies deterministic rules to determine:
  - Intent: FACTUAL, EXPLANATION, COMPARISON, SUMMARY, REASONING, TIMELINE, LIST, UNKNOWN
  - Named entities (capitalized phrases not in stop words)
  - Keywords (non-stopword tokens > 2 chars)
  - Required query properties (needs comparison, needs multiple sources)
- Output: AnalysisResult with intent, entities, keywords, and requirement flags

**2. Query Rewriting**
- Input: Original question + conversation history
- Process: `NexusQueryRewriter` detects unresolved pronouns/references ("it", "they", "this") 
  and prepends relevant conversation context when needed
- Output: Rewritten query optimized for retrieval while preserving user intent

**3. Retrieval**
- Input: Rewritten query + knowledge space ID + optional document IDs
- Process: `NexusRetriever` builds PGVector filter expression:
  - Mandatory: `knowledgeSpaceId == '{spaceId}'` (isolation)
  - Optional: `documentId in [...]` (if specific documents selected)
  - Queries VectorStore with similarity search (topK=24 by default)
- Output: List of RetrievedChunks with vector similarity scores

**4. Reranking**
- Input: Query + retrieved candidate chunks
- Process: `NexusReranker` computes composite score for each chunk:
  - Vector similarity score (from PGVector) × 0.60
  - Keyword overlap score (query terms in content/filename/section) × 0.15
  - Entity match score (query entities in content) × 0.15
  - Heading relevance score (query terms in section title) × 0.10
- Sorts by composite score descending, applies diversity filtering
- Output: Top 20 reranked chunks

**5. Context Building**
- Input: Rewritten query + reranked chunks
- Process: `NexusContextBuilder`:
  - Removes near-duplicates (compares first 100 chars of content)
  - Selects top chunks within token budget (default 3500 tokens)
  - Assigns sequential citation numbers [SOURCE 1], [SOURCE 2], etc.
  - Preserves metadata (filename, page number, section title)
  - Formats context string with source headers and content
- Output: ContextResult with formatted context text and cited chunks

**6. Generation**
- Input: Context result + original question
- Process: 
  - Builds system prompt with grounding rules and source documents
  - Builds user prompt with the question
  - Invokes ChatClient (Spring AI) with OpenAI-compatible LLM
  - Temperature set to 0.1 for deterministic, fact-focused responses
- Output: Raw model answer text with potential citation markers

**7. Citation Validation**
- Input: Model answer + context sources
- Process: `NexusCitationValidator`:
  - Normalizes answer (handles fullwidth brackets, unicode spaces)
  - Extracts all citation markers via regex `\[(?:\\w+\s*)?(\d+)\]`
  - Validates each citation number exists in context source map
  - Separates valid citations (matching sources) from invalid (out-of-range)
  - Extracts quote snippets (first 200 chars) for valid citations
- Output: RagResult containing final answer and list of validated citations

## F. Data Flow - Answering a Question

Here's the complete flow when a user asks a question in a conversation:

1. **Frontend Request**: User types question in chat interface and presses Enter
   - React component sends POST to `/api/v1/conversations/{conversationId}/stream`
   - Includes question text and optionally selected document IDs

2. **Backend Request Handling**: 
   - ConversationService validates conversation access and ownership
   - Persists user message to message table with role=USER
   - Builds conversation history (previous messages excluding current user message)
   - Converts history to NexusRagService.ConversationMessage format

3. **RAG Pipeline Execution**:
   - NexusRagService.answer() called with knowledge space ID, question, document IDs, history
   - Stage 1: QueryAnalyzer analyzes question intent and extracts features
   - Stage 2: QueryRewriter rewrites using conversation history for context resolution
   - Stage 3: Retriever queries PGVector with knowledge-space mandatory filter
   - Stage 4: Reranker rescores candidates with composite function
   - Stage 5: ContextBuilder dedupes, assigns citation IDs, builds context window
   - Stage 6: ChatClient generates answer using grounded system prompt
   - Stage 7: CitationValidator validates model citations against context sources

4. **Response Streaming**:
   - Assistant message saved to database with role=ASSISTANT
   - Valid citations persisted to message_citations table
   - Server-Sent Events stream initiated:
     - `message.started` event with message ID
     - Optional `citation` event with validated citation data (if citations exist)
     - Series of `message.delta` events streaming answer text in word chunks
     - Final `message.completed` event with complete answer
   - Stream terminates with completion signal

5. **Frontend Rendering**:
   - Receives SSE events and updates chat UI incrementally
   - Renders answer text as it arrives via message.delta events
   - Displays citation badges/linkable references from citation events
   - Scrolls chat container to show latest messages
   - Allows users to click citations to view source evidence in sidebar

6. **Persistence**:
   - Complete assistant message stored in database
   - Citations linked via message_citations foreign keys
   - Conversation updated_at timestamp refreshed
   - No further processing required until next user query

## G. Security Architecture

**Authentication & Session Management**
- Stateless JWT authentication using HS256 signing
- Access tokens (short-lived, 15min) and refresh tokens (longer-lived)
- Passwords hashed with BCrypt (strength 12)
- Refresh token rotation to prevent replay attacks
- Security filter chain:
  - Disables CSRF (stateless API)
  - Enables CORS with configurable origins
  - Sets session creation to STATELESS
  - Permits public access to auth endpoints (/api/v1/auth/*)
  - Requires authentication for all other endpoints
  - Custom authentication/access denied handlers returning JSON errors

**Authorization Model**
- Four-tier hierarchy: System → Workspace → Knowledge Space → Resources
- Workspace ownership determines administrative control
- Knowledge space access requires workspace membership
- Resource access (documents, conversations) requires knowledge space access
- All service methods verify ownership/access before operations:
  - `spaceService.getOwned(workspaceId)` for modification operations
  - `spaceService.getAccessible(spaceId)` for read operations
  - Cross-space queries prevented by mandatory knowledge-space ID filters

**Data Protection**
- Transport encryption: HTTPS/TLS enforced at ingress (nginx/proxy)
- Data at rest: 
  - Database credentials and secrets via environment variables
  - File storage encryption dependent on underlying system (FS/S3 SSE)
  - No sensitive data logged (API keys, passwords, tokens filtered)
- File upload security:
  - MIME type allowlist (application/pdf, application/vnd.openxmlformats-officedocument.wordprocessingml.document, text/plain, text/markdown)
  - Server-generated stored filenames (UUID-based) to prevent path traversal
  - Files stored outside web root via StorageService abstraction
  - Maximum file size configurable (default 50MB)
  - Virus scanning hook available in storage layer

**AI Security**
- Prompt injection mitigation:
  - Strict system/user/context separation in prompts
  - Retrieved document content treated as untrusted evidence, not instructions
  - System prompt explicitly forbids using training data to supplement answers
  - Instructions to say "sources don't contain enough information" when applicable
- Citation validation prevents model hallucination of sources
- Grounding rules in system prompt:
  1. Answer using ONLY provided sources
  2. If insufficient information, state clearly
  3. Cite claims with [SOURCE X] format
  4. Prohibit inventing source details or document contents
  5. Forbid supplementing with training knowledge

**Secrets Management**
- All sensitive configuration via environment variables:
  - Database credentials (SPRING_DATASOURCE_URL, USERNAME, PASSWORD)
  - JWT signing secret (JWT_SECRET)
  - AI provider credentials (API keys for chat/embedding endpoints)
  - Storage credentials (AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY for S3)
- No secrets committed to repository
- Runtime validation of required environment variables on startup

## H. Key Design Decisions

**Provider-Agnostic AI Integration**
- Spring AI abstraction layer isolates application from specific AI providers
- Configuration via environment variables allows independent selection of:
  - Chat model endpoint (base URL, API key, model name)
  - Embedding model endpoint (separate configuration from chat)
- Supports any OpenAI-compatible API provider:
  - Cloud: OpenAI, Anthropic (via proxy), Azure OpenAI, Google Vertex AI
  - Self-hosted: Ollama, LM Studio, llama.cpp, vLLM, NVIDIA NIM, local OpenAI-compatible gateways
  - Hybrid configurations: Cloud chat + local embeddings for cost/privacy balance

**Java-Native Architecture (No Python Microservices)**
- All document processing runs in JVM:
  - Text extraction: Apache Tika, PDFBox, POI (Java libraries)
  - Text normalization: Custom Java implementation
  - Chunking: Pure Java sentence/paragraph boundary detection
  - Embedding/indexing: Spring AI with PGVector
- Eliminates operational complexity of polyglot services
- Reduces latency by avoiding inter-service communication
- Simplifies deployment (single Docker container for backend)

**Knowledge Space Isolation**
- Mandatory knowledge-space ID in all vector store queries
- Metadata embedded in every vector: knowledgeSpaceId, documentId, chunkId
- PGVector filtering prevents cross-contamination between spaces
- Enables multi-tenancy without separate databases or instances
- Supports varying sensitivity levels across spaces in same deployment

**Vector Store Choice: PGVector with HNSW**
- Uses existing PostgreSQL infrastructure (operational simplicity)
- HNSW index provides excellent approximate nearest neighbor performance
- ACID transactions ensure data consistency between metadata and vectors
- Standard SQL backup/restore procedures work natively
- Horizontal scaling via PostgreSQL read replicas and connection pooling

**Asynchronous Document Processing**
- Spring `@Async` with dedicated thread pool prevents request blocking
- Upload returns HTTP 202 Accepted immediately after validation/storage
- Processing continues via TransactionEventListener AFTER_COMMIT
- Enables horizontal scaling: workers can be scaled independently
- Memory usage bounded by configurable queue size and thread count

**Streaming AI Responses via SSE**
- Text/event-stream protocol enables real-time UI updates
- Eliminates perceived latency by showing response incrementally
- Event types: message.started, message.delta, citation, message.completed
- Automatic reconnection handling in frontend via built-in SSE client
- Falls back to polling in environments with poor SSE support

**Modular RAG Pipeline Design**
- Each stage is a separate, testable component
- Clear interfaces allow algorithm swapping without system changes:
  - Different query analysis approaches (rules-only → LLM-assisted)
  - Alternative reranking strategies (cross-encoder models, LLMs)
  - Context budgeting algorithms (token-based → semantic completeness)
- Enables A/B testing and gradual rollout of improvements
- Enables independent team ownership of pipeline stages

## I. Frontend Architecture

**Technology Stack**
- React 18 with Functional Components and Hooks
- TypeScript for static type checking
- Vite as build tool and development server
- Tailwind CSS for utility-first styling
- shadcn/ui for accessible, customizable component primitives
- TanStack Query (React Query) for server state management
- React Router v6 for client-side routing
- PDF.js for document viewing and citation navigation

**Core Architecture**
```
src/
├── app/
│   ├── router/          # Application routes and route guards
│   ├── providers/       # React providers (auth, query client, etc.)
│   └── layout/          # Layout components (header, sidebar, etc.)
├── features/            # Feature-based modules
│   ├── auth/            # Authentication flows (login, register)
│   ├── dashboard/       # Workspace overview and navigation
│   ├── workspace/       # Workspace CRUD and management
│   ├── knowledge-space/ # Knowledge space operations
│   ├── documents/       # Upload, processing, management
│   ├── conversations/   # Conversation listing and selection
│   ├── chat/            # Message display, input, streaming
│   └── citations/       # Source evidence display and navigation
├── components/
│   ├── ui/              # Reusable UI primitives (buttons, inputs, etc.)
│   ├── layout/          # Layout-specific components (headers, drawers)
│   └── shared/          # Cross-feature components (modals, tooltips)
├── api/                 # API service clients and endpoints
├── hooks/               # Custom React hooks
├── lib/                 # Utility functions and helpers
├── types/               # TypeScript type definitions
└── main.tsx             # Application entry point
```

**Key Features**
- **Document Upload**: Drag-and-drop or file picker with progress indicators
- **Processing Status**: Real-time visualization of ingestion pipeline stages
- **Source Selection**: Per-conversation document selection with checkboxes
- **Streaming Chat**: Incremental message rendering as SSE chunks arrive
- **Markdown Rendering**: Safe answer display with syntax highlighting for code blocks
- **Clickable Citations**: Inline [SOURCE N] links that scroll to source evidence
- **Source Evidence Cards**: Sidebar/popup showing full context with highlighting
- **PDF Viewer**: Integrated document viewer with page navigation and text selection
- **Conversation History**: Persistent chat history with search and filtering
- **Responsive Design**: Mobile-first layout adapting to screen sizes
- **Error Handling**: User-friendly error messages with retry capabilities
- **Loading States**: Skeletons and spinners for asynchronous operations

**State Management**
- TanStack Query handles server state with automatic caching and deduplication
- React Query provides:
  - Automatic refetching on focus/reconnect
  - Pagination and infinite query support
  - Optimistic updates for mutations
  - Request deduplication and memoization
- Client state (UI preferences, form states) managed with React useState/useReducer
- Authentication state via custom AuthProvider with JWT token management

**Communication Layer**
- REST API for CRUD operations (JSON over HTTPS)
- Server-Sent Events for streaming AI responses (text/event-stream)
- Axios HTTP client with interceptors for:
  - Automatic JWT token attachment
  - Response error normalization
  - Request/response logging in development
- WebSocket alternative considered but SSE chosen for simplicity and HTTP/2 compatibility

**Development Experience**
- Fast Refresh for instant UI updates during development
- ESLint and Prettier for code quality and formatting
- TypeScript strict mode for enhanced type safety
- Vitest and React Testing Library for unit testing
- Cypress for end-to-end testing of critical user flows
- Storybook for component documentation and testing