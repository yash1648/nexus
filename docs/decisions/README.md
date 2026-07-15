# Architecture Decision Records for Nexus

This directory contains Architecture Decision Records (ADRs) documenting significant architectural decisions made for the Nexus project.

## Decisions

| ID | Title | Status | Date | Summary |
|----|-------|--------|------|---------|
| [ADR-001](./ADR-001-pgvector-vector-database.md) | PostgreSQL + PGVector for Vector Storage | Accepted | 2024-07-15 | Selected PostgreSQL with PGVector extension for vector storage to use existing infrastructure and Spring AI compatibility |
| [ADR-002](./ADR-002-provider-agnostic-ai.md) | Provider-Agnostic AI via OpenAI-Compatible API | Accepted | 2024-07-15 | Decided to support only OpenAI-compatible APIs for maximum provider portability while maintaining flexibility |