# PromptForge AI

**Enterprise LLMOps, Prompt Engineering & AI Evaluation Platform**

A production-oriented full-stack platform for building, testing, evaluating, optimizing and monitoring Generative AI applications — prompt versioning, multi-model playground, automated evaluation, RAG, multi-agent orchestration, guardrails and observability.

![stack](https://img.shields.io/badge/Java%2021-Spring%20Boot%203.5-blue) ![react](https://img.shields.io/badge/React%2019-TypeScript%20·%20Vite%20·%20Tailwind-61dafb) ![db](https://img.shields.io/badge/PostgreSQL%20·%20pgvector%20·%20Redis-336791)

---

## Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        React 19 + Vite + TS                      │
│   Overview · Prompt Studio · Playground · Evaluations · Datasets │
│   RAG Lab · AI Agents · Guardrails · Observability · Experiments │
└──────────────────────────────┬──────────────────────────────────┘
                               │ REST /api (JWT Bearer)
┌──────────────────────────────▼──────────────────────────────────┐
│                     Spring Boot 3.5 (Java 21)                    │
│  Security(JWT,BCrypt,rate-limit) · Validation · Global errors    │
│                                                                  │
│  ┌──────────┐ ┌───────────┐ ┌────────────┐ ┌──────────────────┐ │
│  │ Prompts  │ │ Playground│ │ Evaluation │ │ RAG (chunk→embed │ │
│  │ versioned│ │ multi-    │ │ heuristic  │ │  →pgvector→cite) │ │
│  │ {{vars}} │ │ model cmp │ │ + LLM judge│ │                  │ │
│  └──────────┘ └───────────┘ └────────────┘ └──────────────────┘ │
│  ┌──────────┐ ┌───────────┐ ┌────────────┐ ┌──────────────────┐ │
│  │ Agents   │ │ Guardrails│ │ Observab.  │ │ Experiments      │ │
│  │ 5 specialists, traces,   │ │ usage/cost │ │ A/B comparisons  │ │
│  │ approval gates           │ │ trends     │ │                  │ │
│  └──────────┘ └───────────┘ └────────────┘ └──────────────────┘ │
│                                                                  │
│              OpenAiClient (timeouts, retries, JSON mode)         │
└───────┬──────────────────┬────────────────────┬─────────────────┘
        │                  │                    │
   PostgreSQL           Redis              OpenAI API
   + pgvector        (cache/limits)      chat · embeddings
   (Flyway V1–V3)
```

## Modules

| Module | What it does |
|---|---|
| **Prompt Studio** | CRUD, auto-versioning, `{{variable}}` rendering & validation, preview, guarded execution, restore, tags/categories, execution history |
| **Model Playground** | Live chat, multi-model comparison (≤4), temperature/max-tokens/JSON mode, latency + token + cost telemetry, history, save-as-experiment |
| **Evaluation Engine** | Datasets & test cases (manual + JSON bulk import), batch runs, heuristic metrics (relevance, faithfulness, completeness, hallucination risk, JSON validity, latency, tokens) + optional LLM-as-judge, per-case explanations |
| **RAG Lab** | PDF (PDFBox) & TXT upload, chunking with overlap, `text-embedding-3-small` embeddings, pgvector cosine search (in-memory fallback on H2), top-K retrieval, citations, grounded QA |
| **AI Agents** | 5 specialized agents (Prompt Optimizer, Evaluation, RAG Analysis, Security Review, Report Generator) with structured outputs, execution traces, timeouts, and human-approval checkpoint for sensitive actions |
| **Guardrails** | Deterministic prompt-injection, PII/secret, size & output checks — enforced in code, never LLM-only. Full audit event log |
| **Observability** | Request/token/cost aggregation, model & source breakdowns, daily charts, score trends, error feed, agent status, paginated usage & guardrail logs |
| **Experiments** | Create/run comparisons across prompt versions & models, store configs, side-by-side results, JSON export |

## Quick Start

### Option A — Docker Compose (recommended)

```bash
# 1. Configure secrets
cp .env.example .env
# edit .env: OPENAI_API_KEY, JWT_SECRET

# 2. Start everything
docker compose up --build

# 3. Open the app
open http://localhost:5173
# API docs: http://localhost:8080/swagger-ui/index.html
```

Default login (seeded): `admin@promptforge.ai` / value of `ADMIN_PASSWORD` (default `ChangeMe!2026` — change it).

### Option B — Local dev (no Docker)

**1. Configure your OpenAI key** — create `.env` in the **repo root** (or `backend/.env`):

```bash
cp .env.example .env
# edit .env and set:
OPENAI_API_KEY=sk-your-real-key-here
```

The backend auto-loads `.env` at startup (real environment variables take precedence). The key is never sent to the React app — only the backend reads it.

**2. Start the backend** (embedded H2, no external services needed):

```bash
cd backend
# Maven 3.9+ required (a local copy is in tools/apache-maven-3.9.9 on this machine)
mvn spring-boot:run -Dspring-boot.run.profiles=h2
# API: http://localhost:8080 · Swagger: http://localhost:8080/swagger-ui/index.html
# H2 console: http://localhost:8080/h2-console
```

Default login: `admin@promptforge.ai` / `ChangeMe!2026` (change via `ADMIN_PASSWORD`).

**3. Start the frontend** (in a second terminal):

```bash
cd frontend
npm install
npm run dev   # http://localhost:5173 — proxies /api → :8080
```

**4. Test Prompt Studio Execute:** sign in → **Prompt Studio** → create a prompt → save a version → **Execute**. You should get a real model response with latency, token counts and estimated cost recorded in **Observability**.

> On the `h2` profile, Flyway is disabled and RAG falls back to in-memory cosine similarity. For full pgvector + Flyway + Redis behavior use Docker Compose or a local Postgres with `-Dspring.profiles.active=postgres` (default).

## Configuration

All secrets come from environment variables — **never** committed or exposed to the React app.

| Variable | Purpose | Default |
|---|---|---|
| `OPENAI_API_KEY` | OpenAI API key | *(required for LLM calls)* |
| `OPENAI_DEFAULT_MODEL` | Default chat model | `gpt-5.4-mini` |
| `OPENAI_BASE_URL` | API base URL override | `https://api.openai.com` |
| `OPENAI_TIMEOUT_SECONDS` | Per-request timeout | `60` |
| `JWT_SECRET` | JWT signing secret (≥32 chars) | dev default — **change in prod** |
| `JWT_EXPIRATION_HOURS` | Token lifetime | `24` |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | Seeded admin | `admin@promptforge.ai` / `ChangeMe!2026` |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | Postgres | compose defaults |
| `SPRING_REDIS_HOST` | Redis host | `localhost` |
| `CORS_ORIGINS` | Allowed origins | `http://localhost:5173` |
| `APP_RATE_LIMIT_REQUESTS_PER_MINUTE` | API rate limit | `120` |
| `APP_UPLOAD_MAX_SIZE_MB` | Upload cap | `10` |

## Testing

```bash
cd backend
mvn clean test        # 45 tests — all passing
```

Coverage includes: prompt rendering/variables, heuristic metrics, guardrails, OpenAI client (MockWebServer), chunking, vector store, JWT auth & authorization, and REST endpoint tests (H2 + mocked OpenAI).

```bash
cd frontend
npm run build         # tsc + vite production build
```

## API Documentation

- **Swagger UI**: `http://localhost:8080/swagger-ui/index.html` (springdoc-openapi)
- **OpenAPI JSON**: `http://localhost:8080/v3/api-docs`
- Endpoint summary: [`docs/API.md`](docs/API.md)

## Project Layout

```
PromptForgeAI/
├── backend/                  # Spring Boot 3.5, Java 21, Maven
│   └── src/main/java/com/promptforge/
│       ├── config/           # properties, CORS, seeder
│       ├── controller/       # REST endpoints (thin)
│       ├── service/          # business logic
│       ├── repository/       # Spring Data JPA
│       ├── entity/           # JPA entities (18 tables)
│       ├── dto/              # request/response records
│       ├── ai/               # OpenAiClient (chat, JSON mode, embeddings)
│       ├── prompt/           # PromptRenderer ({{var}} engine)
│       ├── evaluation/       # HeuristicMetrics, LlmJudge
│       ├── rag/              # chunker, extractor, VectorStore, RagService
│       ├── agent/            # 5 agents + orchestrator
│       ├── guardrail/        # deterministic checks + audit
│       ├── observability/    # UsageService (cost/token accounting)
│       ├── security/         # JWT, filters, rate limiting
│       └── exception/        # global error handling
├── frontend/                 # React 19 + TypeScript + Vite + Tailwind v4
│   └── src/pages/            # 12 functional pages
├── docker-compose.yml        # postgres+pgvector, redis, backend, frontend
└── docs/API.md
```

## Security notes

- JWT auth (BCrypt passwords), per-user data isolation on every query
- Secrets only via env vars; React never sees API keys
- Bean Validation on all DTOs, upload type/size checks, per-user rate limiting
- LLM timeouts + bounded retries (429/5xx), sanitized error responses
- Guardrails enforce injection/PII/size rules deterministically; Security Review agent requires human approval
- Uploaded documents treated as untrusted input; chunk content is quoted data, not instructions

## Demo script

1. Sign in → **Overview** shows empty-state onboarding.
2. **Prompt Studio** → create prompt, save v1 with `{{name}}`, preview, execute (needs `OPENAI_API_KEY`).
3. **Model Playground** → pick 2 models, compare latency/cost side-by-side, save as experiment.
4. **Datasets** → create dataset, add cases (or import JSON).
5. **Evaluations** → run batch eval, inspect per-case scores & explanations.
6. **RAG Lab** → upload a PDF/TXT, ask questions, inspect citations.
7. **AI Agents** → run Security Review (approval-gated) and Report Generator.
8. **Guardrails / Observability / Experiments** → audit logs, charts, comparisons.
