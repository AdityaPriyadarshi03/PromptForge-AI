# 🚀 PromptForge AI – Enterprise LLMOps & Evaluation Platform

PromptForge AI is a full-stack LLMOps platform designed to help developers and organizations build, test, evaluate, optimize, and monitor Generative AI applications.

It provides a centralized workspace for managing prompt versions, comparing multiple language models, evaluating AI-generated responses, testing RAG pipelines, orchestrating specialized AI agents, enforcing security guardrails, and monitoring AI usage and costs.

The platform focuses on making LLM-powered applications more reliable, measurable, secure, and production-ready.

## ✨ Key Features

### 1. Prompt Studio
- Create, edit, and manage AI prompts.
- Automatic prompt versioning and version restoration.
- Dynamic variable rendering using `{{variables}}`.
- Prompt preview, validation, and execution.
- Execution history and prompt management.

### 2. Model Playground
- Interactive AI chat interface.
- Compare responses from multiple LLM models (up to 4).
- Configure temperature, maximum tokens, and JSON response mode.
- Track response latency, token consumption, and estimated costs.
- Save comparisons as experiments.

### 3. Evaluation Engine
- Create evaluation datasets and test cases.
- Import test cases through JSON.
- Run automated batch evaluations.
- Evaluate relevance, faithfulness, completeness, hallucination risk, and JSON validity.
- Optional LLM-as-a-Judge evaluation.
- Per-case scores and explanations.

### 4. RAG Lab
- Upload PDF and TXT documents.
- Automatic document text extraction and chunking.
- Generate embeddings using OpenAI embedding models.
- Store and retrieve vectors using PostgreSQL and pgvector.
- Similarity-based document retrieval.
- Context-grounded question answering with citations.

### 5. AI Agent System

Includes five specialized AI agents:

- **Prompt Optimization Agent** – Improves prompt quality.
- **Evaluation Agent** – Analyzes AI response quality.
- **RAG Analysis Agent** – Examines RAG pipeline performance.
- **Security Review Agent** – Identifies potential AI security risks.
- **Report Generation Agent** – Generates structured evaluation reports.

Features include structured outputs, execution traces, timeouts, and human-approval checkpoints for sensitive actions.

### 6. Security & Guardrails
- Prompt injection detection.
- PII and secret detection.
- Input size and output validation.
- Deterministic security checks.
- Guardrail audit logs.
- JWT-based authentication and BCrypt password hashing.
- Role-based access control and per-user data isolation.

### 7. Observability & Monitoring
- Track API requests and token consumption.
- Monitor estimated AI usage costs.
- Model-wise and source-wise usage breakdowns.
- Daily usage charts and evaluation score trends.
- Error monitoring and agent execution status.
- Guardrail and usage audit logs.

### 8. Experiment Management
- Create and execute AI experiments.
- Compare different prompt versions and models.
- Store experiment configurations.
- View side-by-side evaluation results.
- Export experiment results in JSON format.

---

## 🛠️ Technology Stack

| Category | Technologies |
|---|---|
| Frontend | React 19, TypeScript, Vite 7 |
| Styling | Tailwind CSS v4 |
| Backend | Java 21, Spring Boot 3.5 |
| AI Integration | OpenAI API, Custom OpenAI Client |
| Database | PostgreSQL |
| Vector Database | pgvector |
| Caching | Redis |
| Authentication | Spring Security, JWT, BCrypt |
| ORM | Spring Data JPA, Hibernate |
| Database Migrations | Flyway |
| API Documentation | Swagger / OpenAPI |
| Build Tools | Maven, npm |
| Containerization | Docker, Docker Compose |
| Testing | JUnit, Spring Boot Test, MockWebServer |

---

## 🏗️ System Architecture

```text
                 FRONTEND
          React 19 + TypeScript
                    |
                    | REST API (JWT)
                    |
                 BACKEND
           Spring Boot + Java 21
                    |
       +------------+------------+
       |            |            |
   Prompt        AI Engine    Security
  Management    & Evaluation  & Guardrails
       |            |            |
       +------------+------------+
                    |
          AI AGENT ORCHESTRATOR
                    |
       +------------+------------+
       |            |            |
   Prompt       RAG Analysis   Security
 Optimizer        Agent        Review
       |
  Evaluation & Report Agents
                    |
       +------------+------------+
       |            |            |
  PostgreSQL      Redis       OpenAI API
  + pgvector                 Chat & Embeddings
```

---

## 📂 Project Structure

```text
PromptForgeAI/
│
├── backend/
│   ├── src/main/java/com/promptforge/
│   │   ├── agent/
│   │   ├── ai/
│   │   ├── config/
│   │   ├── controller/
│   │   ├── dto/
│   │   ├── entity/
│   │   ├── evaluation/
│   │   ├── exception/
│   │   ├── guardrail/
│   │   ├── observability/
│   │   ├── prompt/
│   │   ├── rag/
│   │   ├── repository/
│   │   ├── security/
│   │   └── service/
│   ├── Dockerfile
│   └── pom.xml
│
├── frontend/
│   ├── src/
│   │   ├── components/
│   │   ├── context/
│   │   ├── pages/
│   │   └── services/
│   ├── Dockerfile
│   └── package.json
│
├── docs/
│   └── API.md
│
├── docker-compose.yml
├── .env.example
├── .gitignore
└── README.md
```

---

## ⚙️ Getting Started

### Prerequisites

- Java 21
- Maven 3.9+
- Node.js and npm
- Docker Desktop (recommended)
- OpenAI API Key

### Option 1: Run Using Docker Compose

**1. Clone the repository**

```bash
git clone https://github.com/AdityaPriyadarshi03/PromptForgeAI.git
cd PromptForgeAI
```

**2. Configure environment variables**

```bash
cp .env.example .env
```

Open the `.env` file and configure:

```env
OPENAI_API_KEY=your_openai_api_key
JWT_SECRET=your_long_random_secret_key
ADMIN_EMAIL=admin@promptforge.ai
ADMIN_PASSWORD=your_secure_password
```

**3. Start the application**

```bash
docker compose up --build
```

**4. Access the application**

- **Frontend:** http://localhost:5173
- **Backend API:** http://localhost:8080
- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **OpenAPI Documentation:** http://localhost:8080/v3/api-docs

### Option 2: Run Locally Without Docker

**1. Start the backend**

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

Backend runs at:

```text
http://localhost:8080
```

**2. Start the frontend**

Open another terminal:

```bash
cd frontend
npm install
npm run dev
```

Frontend runs at:

```text
http://localhost:5173
```

The H2 development profile provides an embedded database and an in-memory vector search fallback for local development.

---

## 🔐 Environment Configuration

| Variable | Description |
|---|---|
| OPENAI_API_KEY | OpenAI API authentication key |
| OPENAI_DEFAULT_MODEL | Default LLM model |
| JWT_SECRET | JWT signing secret |
| JWT_EXPIRATION_HOURS | JWT expiration duration |
| ADMIN_EMAIL | Initial administrator email |
| ADMIN_PASSWORD | Initial administrator password |
| DB_URL | PostgreSQL connection URL |
| DB_USERNAME | Database username |
| DB_PASSWORD | Database password |
| SPRING_REDIS_HOST | Redis server hostname |
| CORS_ORIGINS | Allowed frontend origins |

**Security Note:** Never commit your `.env` file, API keys, passwords, or production secrets to GitHub.

---

## 🧪 Testing & Verification

The project includes automated backend tests covering:

- Prompt rendering and variable handling.
- AI evaluation metrics.
- Security guardrails.
- OpenAI client integration using MockWebServer.
- Document chunking and vector storage.
- JWT authentication and authorization.
- REST API endpoint testing.

**Backend tests:**

```bash
cd backend
mvn clean test
```

**Frontend production build:**

```bash
cd frontend
npm install
npm run build
```

Development verification recorded 45 passing backend tests and a successful frontend production build.

---

## 📖 API Documentation

API documentation is available through Swagger UI after starting the backend.

- Swagger UI: http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

Detailed API endpoint documentation is available in `docs/API.md`.

---

## 🚀 Future Enhancements

- Integration with additional LLM providers.
- Advanced custom evaluation metrics.
- Real-time AI monitoring and alerting.
- Enterprise team collaboration.
- Role-based workspace management.
- Advanced analytics and reporting.

---

## 👨‍💻 Project Information

**Project Name:** PromptForge AI  
**Category:** Artificial Intelligence / Generative AI / LLMOps  
**Architecture:** Full-Stack Application  
**Development Status:** Implemented and locally verified

---

### Building More Reliable AI Applications.

*PromptForge AI — Develop, Evaluate, Optimize & Monitor LLM Applications in One Platform.*

---

**GitHub Repository:** https://github.com/AdityaPriyadarshi03/PromptForgeAI
