# Nexus API Reference

## Base URL
`/api/v1` - all endpoints are under this prefix

## Authentication
JWT Bearer token via `Authorization: Bearer <token>` header.  
Endpoints `/auth/register`, `/auth/login`, and `/auth/refresh` are unauthenticated.

## Error Handling
All responses are wrapped in an `ApiResponse` envelope:
```json
{
  "timestamp": "2026-07-12T10:00:00Z",
  "status": 200,
  "message": "ok",
  "data": { ... }
}
```
Standard HTTP status codes used:
- 200: OK
- 201: Created
- 204: No Content
- 400: Bad Request
- 401: Unauthorized
- 403: Forbidden
- 404: Not Found
- 409: Conflict
- 422: Unprocessable Entity
- 500: Internal Server Error

## A. AUTH (`/api/v1/auth`)

### Endpoints

| Method | Endpoint | Description | Request | Response |
|--------|----------|-------------|---------|----------|
| POST | `/auth/register` | Register a new user | `RegisterRequest` | 201 + `TokenResponse` |
| POST | `/auth/login` | Authenticate user | `LoginRequest` | 200 + `TokenResponse` |
| POST | `/auth/refresh` | Refresh access token | `RefreshRequest` | 200 + `TokenResponse` |
| POST | `/auth/logout` | Logout (invalidate refresh token) | optional `RefreshRequest` | 200 |
| GET | `/auth/me` | Get current user profile | None | 200 + `UserResponse` |
| PUT | `/auth/password` | Change password | `ChangePasswordRequest` | 200 |

### Request/Response Schemas

#### RegisterRequest
```json
{
  "username": "string (required, 3-64 chars)",
  "email": "string (required, email, max 255 chars)",
  "password": "string (required, 8-128 chars)"
}
```

#### LoginRequest
```json
{
  "email": "string (required, email, max 255 chars)",
  "password": "string (required)"
}
```

#### RefreshRequest
```json
{
  "refreshToken": "string (required)"
}
```

#### TokenResponse
```json
{
  "accessToken": "string",
  "refreshToken": "string",
  "tokenType": "string",
  "expiresIn": "integer (seconds)"
}
```

#### UserResponse
```json
{
  "id": "UUID",
  "username": "string",
  "email": "string"
}
```

#### ChangePasswordRequest
```json
{
  "currentPassword": "string (required)",
  "newPassword": "string (required, 8-128 chars)"
}
```

### JSON Examples

**Register Request**
```json
{
  "username": "johndoe",
  "email": "john@example.com",
  "password": "securePassword123"
}
```

**Login Request**
```json
{
  "email": "john@example.com",
  "password": "securePassword123"
}
```

**Refresh Request**
```json
{
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

**Token Response**
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "tokenType": "Bearer",
  "expiresIn": 3600
}
```

**User Response**
```json
{
  "id": "123e4567-e89b-12d3-a456-426614174000",
  "username": "johndoe",
  "email": "john@example.com"
}
```

**Change Password Request**
```json
{
  "currentPassword": "oldPassword123",
  "newPassword": "newSecurePassword456"
}
```

## B. WORKSPACES (`/api/v1/workspaces`)

### Endpoints

| Method | Endpoint | Description | Request | Response |
|--------|----------|-------------|---------|----------|
| POST | `/workspaces` | Create a new workspace | `CreateWorkspaceRequest` | 201 + `WorkspaceResponse` |
| GET | `/workspaces` | List user's workspaces | None | 200 + `WorkspaceResponse[]` |
| GET | `/workspaces/{workspaceId}` | Get workspace by ID | None | 200 + `WorkspaceResponse` |
| PATCH | `/workspaces/{workspaceId}` | Update workspace | `UpdateWorkspaceRequest` | 200 + `WorkspaceResponse` |
| DELETE | `/workspaces/{workspaceId}` | Delete workspace | None | 204 |

### Request/Response Schemas

#### CreateWorkspaceRequest
```json
{
  "name": "string (required, max 128 chars)",
  "description": "string (optional, max 2000 chars)"
}
```

#### UpdateWorkspaceRequest
```json
{
  "name": "string (optional, max 128 chars)",
  "description": "string (optional, max 2000 chars)"
}
```

#### WorkspaceResponse
```json
{
  "id": "UUID",
  "ownerId": "UUID",
  "name": "string",
  "description": "string",
  "createdAt": "ISO 8601 timestamp",
  "updatedAt": "ISO 8601 timestamp"
}
```

### JSON Examples

**Create Workspace Request**
```json
{
  "name": "My Workspace",
  "description": "A workspace for my projects"
}
```

**Update Workspace Request**
```json
{
  "name": "Updated Workspace Name",
  "description": "Updated description"
}
```

**Workspace Response**
```json
{
  "id": "123e4567-e89b-12d3-a456-426614174000",
  "ownerId": "123e4567-e89b-12d3-a456-426614174001",
  "name": "My Workspace",
  "description": "A workspace for my projects",
  "createdAt": "2026-07-12T10:00:00Z",
  "updatedAt": "2026-07-12T10:30:00Z"
}
```

## C. KNOWLEDGE SPACES (`/api/v1`)

### Endpoints

| Method | Endpoint | Description | Request | Response |
|--------|----------|-------------|---------|----------|
| POST | `/workspaces/{workspaceId}/spaces` | Create knowledge space in workspace | `CreateKnowledgeSpaceRequest` | 201 + `KnowledgeSpaceResponse` |
| GET | `/workspaces/{workspaceId}/spaces` | List knowledge spaces in workspace | None | 200 + `KnowledgeSpaceResponse[]` |
| GET | `/spaces` | List all knowledge spaces across user's workspaces | None | 200 + `KnowledgeSpaceResponse[]` |
| POST | `/spaces` | Create knowledge space in user's first workspace | `CreateKnowledgeSpaceRequest` | 201 + `KnowledgeSpaceResponse` |
| GET | `/spaces/{spaceId}` | Get knowledge space by ID | None | 200 + `KnowledgeSpaceResponse` |
| PATCH | `/spaces/{spaceId}` | Update knowledge space | `UpdateKnowledgeSpaceRequest` | 200 + `KnowledgeSpaceResponse` |
| DELETE | `/spaces/{spaceId}` | Delete knowledge space | None | 204 |

### Request/Response Schemas

#### CreateKnowledgeSpaceRequest
```json
{
  "name": "string (required, max 128 chars)",
  "description": "string (optional, max 2000 chars)",
  "systemPrompt": "string (optional, max 8000 chars)"
}
```

#### UpdateKnowledgeSpaceRequest
```json
{
  "name": "string (optional, max 128 chars)",
  "description": "string (optional, max 2000 chars)",
  "systemPrompt": "string (optional, max 8000 chars)"
}
```

#### KnowledgeSpaceResponse
```json
{
  "id": "UUID",
  "workspaceId": "UUID",
  "name": "string",
  "description": "string",
  "systemPrompt": "string",
  "documentCount": "integer",
  "createdAt": "ISO 8601 timestamp",
  "updatedAt": "ISO 8601 timestamp"
}
```

### JSON Examples

**Create Knowledge Space Request**
```json
{
  "name": "My Knowledge Base",
  "description": "Collection of technical documents",
  "systemPrompt": "You are a helpful assistant that answers questions based on the provided documents."
}
```

**Update Knowledge Space Request**
```json
{
  "name": "Updated Knowledge Base",
  "description": "Updated description",
  "systemPrompt": "You are an expert assistant..."
}
```

**Knowledge Space Response**
```json
{
  "id": "123e4567-e89b-12d3-a456-426614174000",
  "workspaceId": "123e4567-e89b-12d3-a456-426614174001",
  "name": "My Knowledge Base",
  "description": "Collection of technical documents",
  "systemPrompt": "You are a helpful assistant...",
  "documentCount": 5,
  "createdAt": "2026-07-12T10:00:00Z",
  "updatedAt": "2026-07-12T10:30:00Z"
}
```

## D. DOCUMENTS (`/api/v1`)

### Endpoints

| Method | Endpoint | Description | Request | Response |
|--------|----------|-------------|---------|----------|
| POST | `/spaces/{spaceId}/documents` | Upload document (multipart file) | multipart file | 202 + `DocumentResponse` |
| GET | `/spaces/{spaceId}/documents` | List documents in space | None | 200 + `DocumentResponse[]` |
| GET | `/documents/{documentId}` | Get document by ID | None | 200 + `DocumentResponse` |
| GET | `/documents/{documentId}/status` | Get document processing status | None | 200 + `DocumentStatusResponse` |
| DELETE | `/documents/{documentId}` | Delete document | None | 204 |

### Request/Response Schemas

#### DocumentResponse
```json
{
  "id": "UUID",
  "knowledgeSpaceId": "UUID",
  "originalFilename": "string",
  "mimeType": "string",
  "fileSize": "integer (bytes)",
  "status": "string (enum: UPLOADED, VALIDATING, STORED, EXTRACTING, NORMALIZING, CHUNKING, EMBEDDING, INDEXING, READY, FAILED)",
  "pageCount": "integer (optional)",
  "chunkCount": "integer (optional)",
  "failureReason": "string (optional)",
  "uploadedAt": "ISO 8601 timestamp",
  "processedAt": "ISO 8601 timestamp (optional)"
}
```

#### DocumentStatusResponse
```json
{
  "id": "UUID",
  "status": "string (enum: UPLOADED, VALIDATING, STORED, EXTRACTING, NORMALIZING, CHUNKING, EMBEDDING, INDEXING, READY, FAILED)",
  "failureReason": "string (optional)",
  "pageCount": "integer (optional)",
  "chunkCount": "integer (optional)",
  "processedAt": "ISO 8601 timestamp (optional)"
}
```

### Document Status Values
- `UPLOADED` - File uploaded, waiting for processing
- `VALIDATING` - File being validated
- `STORED` - File stored successfully
- `EXTRACTING` - Text extraction in progress
- `NORMALIZING` - Text normalization in progress
- `CHUNKING` - Text chunking in progress
- `EMBEDDING` - Embedding generation in progress
- `INDEXING` - Vector indexing in progress
- `READY` - Document ready for querying
- `FAILED` - Processing failed

### JSON Examples

**Document Response**
```json
{
  "id": "123e4567-e89b-12d3-a456-426614174000",
  "knowledgeSpaceId": "123e4567-e89b-12d3-a456-426614174001",
  "originalFilename": "document.pdf",
  "mimeType": "application/pdf",
  "fileSize": 1024000,
  "status": "READY",
  "pageCount": 10,
  "chunkCount": 50,
  "failureReason": null,
  "uploadedAt": "2026-07-12T10:00:00Z",
  "processedAt": "2026-07-12T10:05:00Z"
}
```

**Document Status Response**
```json
{
  "id": "123e4567-e89b-12d3-a456-426614174000",
  "status": "READY",
  "failureReason": null,
  "pageCount": 10,
  "chunkCount": 50,
  "processedAt": "2026-07-12T10:05:00Z"
}
```

## E. CONVERSATIONS (`/api/v1`)

### Endpoints

| Method | Endpoint | Description | Request | Response |
|--------|----------|-------------|---------|----------|
| POST | `/spaces/{spaceId}/conversations` | Create conversation | `ConversationRequest` (title) | 201 + `ConversationResponse` |
| GET | `/spaces/{spaceId}/conversations` | List conversations in space | None | 200 + `ConversationResponse[]` |
| GET | `/conversations/{conversationId}` | Get conversation by ID | None | 200 + `ConversationResponse` |
| PATCH | `/conversations/{conversationId}` | Update conversation title | `ConversationRequest` (title) | 200 + `ConversationResponse` |
| DELETE | `/conversations/{conversationId}` | Delete conversation | None | 204 |
| GET | `/conversations/{conversationId}/messages` | Get conversation messages | None | 200 + `MessageResponse[]` (with citations) |
| GET | `/conversations/{conversationId}/documents` | Get selected documents for conversation | None | 200 + `SourceSelectionResponse` (documentIds[]) |
| PUT | `/conversations/{conversationId}/documents` | Select documents for conversation | `SourceSelectionRequest` (documentIds[]) | 200 + `SourceSelectionResponse` |
| GET | `/conversations/{conversationId}/stream?question=&documentIds=` | Stream chat response (SSE) | query params: question, documentIds | SSE stream (text/event-stream) |

### Request/Response Schemas

#### ConversationRequest
```json
{
  "title": "string"
}
```

#### ConversationResponse
```json
{
  "id": "UUID",
  "knowledgeSpaceId": "UUID",
  "title": "string",
  "messageCount": "integer",
  "createdAt": "ISO 8601 timestamp",
  "updatedAt": "ISO 8601 timestamp"
}
```

#### MessageResponse
```json
{
  "id": "UUID",
  "conversationId": "UUID",
  "role": "string (user|assistant)",
  "content": "string",
  "model": "string",
  "createdAt": "ISO 8601 timestamp",
  "citations": "CitationResponse[]"
}
```

#### CitationResponse
```json
{
  "number": "integer",
  "documentId": "UUID",
  "documentName": "string",
  "chunkId": "UUID",
  "pageNumber": "integer (optional)",
  "quote": "string",
  "similarityScore": "number (0.0-1.0)"
}
```

#### SourceSelectionRequest
```json
{
  "documentIds": "UUID[]"
}
```

#### SourceSelectionResponse
```json
{
  "documentIds": "UUID[]"
}
```

### SSE Streaming Protocol
**Endpoint**: `GET /conversations/{conversationId}/stream?question=&documentIds=`

**Content-Type**: `text/event-stream`

**Events**:
- `message.start` - Stream beginning
- `message.delta` - Token chunk (data: partial text)
- `citation` - Citation data (data: {number, documentId, pageNumber, quote})
- `message.completed` - Stream completion (data: {messageId})
- `message.error` - Error occurred (data: {message})

**Example Event Stream**:
```
event: message.start
data: {"conversationId":"123e4567-e89b-12d3-a456-426614174000"}

event: message.delta
data: "Hello"

event: message.delta
data: " there"

event: citation
data: {"number":1,"documentId":"123e4567-e89b-12d3-a456-426614174001","pageNumber":5,"quote":"According to the document..."}

event: message.delta
data: " how can I"

event: message.completed
data: {"messageId":"123e4567-e89b-12d3-a456-426614174002"}
```

### JSON Examples

**Create Conversation Request**
```json
{
  "title": "Discussion about AI"
}
```

**Conversation Response**
```json
{
  "id": "123e4567-e89b-12d3-a456-426614174000",
  "knowledgeSpaceId": "123e4567-e89b-12d3-a456-426614174001",
  "title": "Discussion about AI",
  "messageCount": 5,
  "createdAt": "2026-07-12T10:00:00Z",
  "updatedAt": "2026-07-12T10:30:00Z"
}
```

**Message Response**
```json
{
  "id": "123e4567-e89b-12d3-a456-426614174000",
  "conversationId": "123e4567-e89b-12d3-a456-426614174001",
  "role": "assistant",
  "content": "Based on the documents, AI is...",
  "model": "llama2:7b",
  "createdAt": "2026-07-12T10:30:00Z",
  "citations": [
    {
      "number": 1,
      "documentId": "123e4567-e89b-12d3-a456-426614174002",
      "documentName": "ai-basics.pdf",
      "chunkId": "123e4567-e89b-12d3-a456-426614174003",
      "pageNumber": 3,
      "quote": "Artificial intelligence (AI) is intelligence demonstrated by machines...",
      "similarityScore": 0.95
    }
  ]
}
```

**Source Selection Request**
```json
{
  "documentIds": [
    "123e4567-e89b-12d3-a456-426614174002",
    "123e4567-e89b-12d3-a456-426614174003"
  ]
}
```

**Source Selection Response**
```json
{
  "documentIds": [
    "123e4567-e89b-12d3-a456-426614174002",
    "123e4567-e89b-12d3-a456-426614174003"
  ]
}
```

## F. DASHBOARD (`/api/v1/dashboard`)

### Endpoints

| Method | Endpoint | Description | Request | Response |
|--------|----------|-------------|---------|----------|
| GET | `/dashboard` | Get dashboard statistics | None | 200 + `StatsResponse` |

### Request/Response Schemas

#### StatsResponse
```json
{
  "totalSpaces": "integer",
  "totalDocuments": "integer",
  "totalConversations": "integer",
  "recentDocuments": "DocumentResponse[]",
  "recentConversations": "ConversationResponse[]"
}
```

### JSON Examples

**Dashboard Stats Response**
```json
{
  "totalSpaces": 3,
  "totalDocuments": 15,
  "totalConversations": 7,
  "recentDocuments": [
    {
      "id": "123e4567-e89b-12d3-a456-426614174000",
      "knowledgeSpaceId": "123e4567-e89b-12d3-a456-426614174001",
      "originalFilename": "latest.pdf",
      "mimeType": "application/pdf",
      "fileSize": 2048000,
      "status": "READY",
      "pageCount": 20,
      "chunkCount": 100,
      "failureReason": null,
      "uploadedAt": "2026-07-12T10:00:00Z",
      "processedAt": "2026-07-12T10:05:00Z"
    }
  ],
  "recentConversations": [
    {
      "id": "123e4567-e89b-12d3-a456-426614174004",
      "knowledgeSpaceId": "123e4567-e89b-12d3-a456-426614174001",
      "title": "Recent conversation",
      "messageCount": 3,
      "createdAt": "2026-07-12T10:00:00Z",
      "updatedAt": "2026-07-12T10:15:00Z"
    }
  ]
}
```

## HTTP Status Code Reference

| Code | Description | Usage |
|------|-------------|-------|
| 200 | OK | Successful GET, PUT, PATCH requests |
| 201 | Created | Successful POST requests |
| 204 | No Content | Successful DELETE requests |
| 400 | Bad Request | Invalid request parameters or payload |
| 401 | Unauthorized | Missing or invalid authentication token |
| 403 | Forbidden | Authenticated user lacks permission |
| 404 | Not Found | Resource not found |
| 409 | Conflict | Resource conflict (e.g., duplicate username) |
| 422 | Unprocessable Entity | Validation failed on request fields |
| 500 | Internal Server Error | Unexpected server error |

## Response Format Examples

### Success Response (200/201)
```json
{
  "timestamp": "2026-07-12T10:00:00Z",
  "status": 200,
  "message": "ok",
  "data": {
    // resource data
  }
}
```

### Created Response (201)
```json
{
  "timestamp": "2026-07-12T10:00:00Z",
  "status": 201,
  "message": "created",
  "data": {
    // created resource
  }
}
```

### No Content Response (204)
```json
{
  "timestamp": "2026-07-12T10:00:00Z",
  "status": 204,
  "message": "no content",
  "data": null
}
```

### Error Response (4xx/5xx)
```json
{
  "timestamp": "2026-07-12T10:00:00Z",
  "status": 400,
  "message": "Validation failed",
  "data": null
}
```