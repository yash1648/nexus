# Deployment Guide

## Prerequisites

- Docker and Docker Compose (v2+)
- Git
- An OpenAI-compatible AI provider (Ollama, OpenAI, vLLM, LM Studio, etc.)

## Quick Start

1. Clone the repository:

   ```bash
   git clone <repo-url> nexus
   cd nexus
   ```

2. Copy the environment template:

   ```bash
   cp .env.example .env
   ```

3. Configure your AI provider in `.env`. At minimum, set the AI endpoints:

   ```env
   AI_CHAT_BASE_URL=http://host.docker.internal:11434
   AI_CHAT_API_KEY=ollama
   AI_CHAT_MODEL=gemma3:4b

   AI_EMBEDDING_BASE_URL=http://host.docker.internal:11434
   AI_EMBEDDING_API_KEY=ollama
   AI_EMBEDDING_MODEL=nomic-embed-text

   NEXUS_JWT_SECRET=<your-32-char-secret>
   ```

4. Start all services:

   ```bash
   docker compose up -d
   ```

5. Access the application at http://localhost:5173

6. Register a user account and create your first knowledge space.

## AI Provider Configuration

Nexus uses **two independent AI providers**: one for chat/generation and one for embeddings. They can be the same service or different ones.

### Chat Provider

| Variable | Description |
|---|---|
| `AI_CHAT_BASE_URL` | Base URL of the OpenAI-compatible chat API |
| `AI_CHAT_API_KEY` | API key (use `ollama` for local providers) |
| `AI_CHAT_MODEL` | Model name (e.g., `gpt-4o-mini`, `gemma3:4b`) |

### Embedding Provider

| Variable | Description |
|---|---|
| `AI_EMBEDDING_BASE_URL` | Base URL of the OpenAI-compatible embedding API |
| `AI_EMBEDDING_API_KEY` | API key (use `ollama` for local providers) |
| `AI_EMBEDDING_MODEL` | Model name (e.g., `text-embedding-3-small`, `nomic-embed-text`) |

### Example Configurations

**Local (Ollama only):**

```env
AI_CHAT_BASE_URL=http://localhost:11434
AI_CHAT_API_KEY=ollama
AI_CHAT_MODEL=gemma3:4b

AI_EMBEDDING_BASE_URL=http://localhost:11434
AI_EMBEDDING_API_KEY=ollama
AI_EMBEDDING_MODEL=nomic-embed-text
```

**Cloud (OpenAI):**

```env
AI_CHAT_BASE_URL=https://api.openai.com
AI_CHAT_API_KEY=sk-...
AI_CHAT_MODEL=gpt-4o-mini

AI_EMBEDDING_BASE_URL=https://api.openai.com
AI_EMBEDDING_API_KEY=sk-...
AI_EMBEDDING_MODEL=text-embedding-3-small
```

**Mixed (Ollama embeddings + OpenAI chat):**

```env
AI_CHAT_BASE_URL=https://api.openai.com
AI_CHAT_API_KEY=sk-...
AI_CHAT_MODEL=gpt-4o-mini

AI_EMBEDDING_BASE_URL=http://localhost:11434
AI_EMBEDDING_API_KEY=ollama
AI_EMBEDDING_MODEL=nomic-embed-text
```

## Environment Variables Reference

| Variable | Default | Description |
|---|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/nexus` | PostgreSQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | `nexus` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | `change-me` | Database password |
| `AI_CHAT_BASE_URL` | `http://localhost:9999` | Chat API base URL |
| `AI_CHAT_API_KEY` | `skip` | Chat API key |
| `AI_CHAT_MODEL` | `gpt-4o-mini` | Chat model name |
| `AI_EMBEDDING_BASE_URL` | `http://localhost:9998` | Embedding API base URL |
| `AI_EMBEDDING_API_KEY` | `skip` | Embedding API key |
| `AI_EMBEDDING_MODEL` | `text-embedding-3-small` | Embedding model name |
| `AI_EMBEDDING_DIMENSIONS` | `768` | Embedding vector dimensions |
| `NEXUS_JWT_SECRET` | `change-me-in-production-to-a-32-char-secret` | JWT signing secret (min 32 chars) |
| `NEXUS_JWT_ACCESS_TTL_MINUTES` | `15` | Access token lifetime |
| `NEXUS_JWT_REFRESH_TTL_DAYS` | `30` | Refresh token lifetime |
| `NEXUS_CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:3000` | CORS allowed origins |
| `NEXUS_STORAGE_TYPE` | `local` | Storage type: `local` or `s3` |
| `NEXUS_STORAGE_LOCAL_DIR` | `./storage` | Local file storage path |
| `NEXUS_STORAGE_S3_ENDPOINT` | - | S3 endpoint URL |
| `NEXUS_STORAGE_S3_REGION` | `us-east-1` | S3 region |
| `NEXUS_STORAGE_S3_BUCKET` | `nexus-documents` | S3 bucket name |
| `NEXUS_STORAGE_S3_ACCESS_KEY` | - | S3 access key |
| `NEXUS_STORAGE_S3_SECRET_KEY` | - | S3 secret key |
| `NEXUS_UPLOAD_MAX_FILE_SIZE` | `50MB` | Maximum single file upload size |
| `NEXUS_UPLOAD_MAX_REQUEST_SIZE` | `200MB` | Maximum multipart request size |
| `BACKEND_PORT` | `8080` | Backend server port |
| `FRONTEND_PORT` | `5173` | Frontend server port |
| `POSTGRES_PORT` | `5432` | PostgreSQL host port |

## Development Without Docker

You can run Nexus locally without Docker for the application services (PostgreSQL is still needed).

1. Start PostgreSQL:

   ```bash
   docker compose up postgres -d
   ```

2. Start the backend (dev profile disables Flyway and uses `ddl-auto: create-drop`):

   ```bash
   cd backend
   mvn spring-boot:run -Dspring-boot.run.profiles=dev
   ```

3. In another terminal, start the frontend:

   ```bash
   cd frontend
   npm install
   npm run dev
   ```

4. Access the frontend at http://localhost:5173.

The dev profile uses:
- `ddl-auto: create-drop` - JPA generates schema from entities
- Flyway disabled
- Local AI endpoints at `http://localhost:9999` (chat) and `http://localhost:9998` (embeddings)
