Nexus: provider-agnostic AI knowledge workspace

![Java](https://img.shields.io/badge/java-21-blue)
![Spring Boot](https://img.shields.io/badge/spring_boot-3.4.5-brightgreen)
![React](https://img.shields.io/badge/react-18.2.0-blue)
![TypeScript](https://img.shields.io/badge/typescript-5.9.3-blue)
![PostgreSQL](https://img.shields.io/badge/postgresql-16-blue)
![PGVector](https://img.shields.io/badge/pgvector-included-blue)

## What is Nexus?

Nexus is an open-source AI-powered knowledge workspace that transforms collections of documents into searchable, conversational knowledge bases. Users can create isolated knowledge spaces, upload various document formats, and ask natural-language questions that are answered with citations from the source materials.

The system processes uploaded files by extracting text, normalizing content, splitting into chunks, generating vector embeddings, and storing them in a vector database. When a user poses a question, Nexus retrieves relevant document sections and uses an OpenAI-compatible language model to generate a response grounded in the retrieved evidence, complete with inline citations.

Nexus is built with a Java-native stack using Spring Boot and Spring AI for the backend, and React with TypeScript for the frontend. It supports any OpenAI-compatible AI provider (such as Ollama, LM Studio, or vLLM) and uses PostgreSQL with the PGVector extension for efficient similarity search.

## Quick Start

### Prerequisites
- Docker Engine
- Docker Compose

### Installation
1. Clone the repository:
   ```
   git clone <repository-url>
   cd nexus
   ```
2. Copy the example environment file and optionally edit it to configure your AI provider:
   ```
   cp .env.example .env
   ```
   (Edit `.env` to set `AI_CHAT_BASE_URL`, `AI_CHAT_API_KEY`, `AI_CHAT_MODEL`, `AI_EMBEDDING_BASE_URL`, `AI_EMBEDDING_API_KEY`, and `AI_EMBEDDING_MODEL` if desired.)
3. Start the services:
   ```
   docker compose up -d
   ```
4. Open your browser and navigate to `http://localhost:5173`
5. Register a new user account
6. Create a workspace and then a knowledge space within that workspace
7. Upload documents to your knowledge space (supported formats: PDF, DOCX, TXT, Markdown)
8. Start a conversation in your knowledge space, select the documents to include, and ask questions
9. View the AI-generated answers with citations linking back to the source documents

## Documentation

- [Getting Started Guide](docs/tutorial/GETTING_STARTED.md)
- [Deployment Guide](docs/how-to/DEPLOYMENT.md)
- [API Reference](docs/api/API.md)
- [Architecture Overview](docs/architecture/ARCHITECTURE.md)
- [Architectural Decisions](docs/decisions/)

## Project Structure

```
nexus/
├── backend/                 # Spring Boot backend
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/nexus/
│   │   │   └── resources/
│   │   └── test/
│   ├── pom.xml
│   └── Dockerfile
├── frontend/                # React frontend
│   ├── src/
│   ├── public/
│   ├── package.json
│   └── Dockerfile
├── docs/                    # Documentation
│   ├── api/
│   ├── architecture/
│   ├── decisions/
│   ├── evaluation/
│   └── tutorial/
├── storage/                 # Storage directory for uploaded files
├── compose.yaml             # Docker Compose configuration
├── .env.example             # Example environment variables
├── LICENSE                  # MIT license
└── README.md
```

## Tech Stack

| Category       | Technology                  | Purpose                                      |
|----------------|-----------------------------|----------------------------------------------|
| Frontend       | React 18.2.0                | User interface                               |
|                | TypeScript 5.9.3            | Type-safe frontend development               |
|                | Vite                        | Build tooling                                |
|                | Tailwind CSS                | Styling                                      |
|                | shadcn/ui                   | UI components                                |
| Backend        | Java 21                     | Primary language                             |
|                | Spring Boot 3.4.5           | Backend framework                            |
|                | Spring AI 1.0.0             | AI and RAG integration                       |
|                | Spring Security             | Authentication and authorization             |
|                | Spring Data JPA             | Relational persistence                       |
|                | Spring WebFlux              | Streaming and reactive AI interactions       |
| AI             | OpenAI-compatible API       | Chat and embedding model integration         |
| Data Storage   | PostgreSQL 16               | Application database                         |
|                | PGVector                    | Vector similarity search                     |
|                | Local filesystem            | Development file storage                     |
|                | S3-compatible storage       | Production object storage (optional)         |
| Document Proc. | Apache Tika                 | General document extraction                  |
|                | Apache PDFBox               | PDF-specific processing                      |
|                | Apache POI                  | DOCX/PPTX processing                         |
| Infrastructure | Docker                      | Containerization                             |
|                | Docker Compose              | Orchestration                                |

## Architecture

Nexus follows a clean, modular architecture separating concerns into distinct backend modules (auth, workspace, knowledge space, document, conversation, and AI) and a feature-based frontend structure. The AI core implements a Retrieval-Augmented Generation (RAG) pipeline that includes query analysis, rewriting, retrieval, reranking, context building, answer generation, and citation validation.

All document processing and AI orchestration occurs within the Spring Boot application without external microservices. The React frontend communicates with the backend via REST APIs and Server-Sent Events (SSE) for streaming chat responses.

For a detailed architectural overview, see the [Architecture Documentation](docs/architecture/ARCHITECTURE.md).

## License

Nexus is licensed under the MIT License. See the [LICENSE](LICENSE) file for details.

## Contributing

Contributions are welcome! Please read our contributing guidelines (to be added) before submitting pull requests. In general, we follow the "fork and pull" model where contributors fork the repository, make changes in a feature branch, and open a pull request for review.

Please ensure your code adheres to the existing style and includes appropriate tests for new features.