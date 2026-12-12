# PromptForge AI — REST API Reference

Base URL: `/api` · Auth: `Authorization: Bearer <jwt>` (except `/auth/*`)
Errors: `{ "status": 4xx, "code": "...", "message": "...", "timestamp": "..." }`
Pagination: `?page=0&size=20` → `{ content: [...], page, size, totalElements, totalPages }`

## Auth

| Method | Path | Body | Description |
|---|---|---|---|
| POST | `/auth/register` | `{email, password, displayName}` | Create account → `{token, tokenType, user}` |
| POST | `/auth/login` | `{email, password}` | Login → `{token, tokenType, user}` |
| GET | `/auth/me` | — | Current user profile |

## Models

| Method | Path | Description |
|---|---|---|
| GET | `/models` | Enabled model catalog + default model + `openAiConfigured` flag |
| GET | `/models/all` (admin) | All models incl. disabled |
| PATCH | `/models/{id}` (admin) | `{enabled}` toggle |

## Prompts (Prompt Studio)

| Method | Path | Description |
|---|---|---|
| GET | `/prompts?page&size&q&category&tag` | Paginated, searchable prompt list |
| POST | `/prompts` | `{name, description?, category?, tags?}` → Prompt |
| GET | `/prompts/{id}` | Prompt detail |
| PUT | `/prompts/{id}` | Update metadata |
| DELETE | `/prompts/{id}` | Delete prompt + versions |
| GET | `/prompts/{id}/versions` | All versions (newest first) |
| POST | `/prompts/{id}/versions` | `{systemPrompt?, userPrompt, variables[], model?, temperature?, maxTokens?, notes?}` → new version |
| POST | `/prompts/{id}/versions/{versionNo}/restore` | Restore old version as new latest |
| POST | `/prompts/preview` | `{systemPrompt?, userPrompt, variables{}}` → rendered text + `missingVariables[]` |
| POST | `/prompts/execute` | `{promptId?, versionId?, systemPrompt?, userPrompt?, model?, temperature?, maxTokens?, variables{}}` → Execution (guardrailed) |
| GET | `/prompts/{id}/executions?page&size` | Execution history |

## Playground

| Method | Path | Description |
|---|---|---|
| POST | `/playground/chat` | `{model, systemPrompt?, userPrompt, temperature?, maxTokens?, jsonMode?, variables{}}` → `{content, latencyMs, promptTokens, completionTokens, costUsd, executionId, guardrail?}` |
| POST | `/playground/compare` | `{models[≤4], systemPrompt?, userPrompt, ...}` → `{results[]}` |
| GET | `/playground/history?page&size` | Past playground calls |
| POST | `/playground/save-experiment` | `{name, description?, requestJson, responseJson}` → Experiment |

## Evaluation

| Method | Path | Description |
|---|---|---|
| GET/POST | `/datasets` | List / create `{name, description?}` |
| GET/DELETE | `/datasets/{id}` | Detail / delete |
| GET/POST | `/datasets/{id}/cases` | List / add `{input, expectedOutput?, context?, metadata?}` |
| POST | `/datasets/{id}/cases/bulk` | `[{input, expected_output?, context?, metadata?}]` |
| DELETE | `/datasets/{id}/cases/{caseId}` | Remove case |
| POST | `/evaluations/run` | `{datasetId, model, promptId?, systemPrompt?, userPrompt?, metrics[], useJudge?}` → EvalRun (async batch) |
| GET | `/evaluations/runs` | Run list |
| GET | `/evaluations/runs/{id}` | Run detail: `summaryScores`, `scores[]`, `caseResults[]` |

Heuristic metrics: `answer_relevance`, `faithfulness`, `context_relevance`, `completeness`, `hallucination_risk`, `json_validity`, `latency_ms`, `total_tokens`. Judge adds `judge_*` metrics with explanations. Scores are **heuristic estimates**, not validated ground truth.

## RAG Lab

| Method | Path | Description |
|---|---|---|
| GET | `/rag/documents?page&size` | Document list |
| POST | `/rag/documents` | `multipart/form-data` `file` (.pdf/.txt/.md ≤10MB) → Document |
| DELETE | `/rag/documents/{id}` | Delete document + chunks |
| GET | `/rag/documents/{id}/chunks` | Chunk list |
| POST | `/rag/query` | `{question, topK?}` → `{answer, context[{filename, chunkIndex, content, similarity}], citations[], latencyMs, status}` |

## AI Agents

| Method | Path | Description |
|---|---|---|
| GET | `/agents` | Agent catalog (type, name, requiresApproval) |
| POST | `/agents/run` | `{agentType, task, input{}, approve?}` → AgentExecution |
| GET | `/agents/executions?page&size` | Execution history |
| POST | `/agents/executions/{id}/approve` | Approve a `WAITING_APPROVAL` execution |

Agent types: `PROMPT_OPTIMIZER`, `EVALUATION`, `RAG_ANALYSIS`, `SECURITY_REVIEW` (approval-gated), `REPORT_GENERATOR`.

## Observability

| Method | Path | Description |
|---|---|---|
| GET | `/observability/overview?days` | Totals: requests, tokens, cost, latency, model/source usage, score trends, recent errors, agent status |
| GET | `/observability/charts?days` | Daily time series: requests, tokens, cost |
| GET | `/observability/usage?page&size` | Paginated usage records (user-scoped) |
| GET | `/observability/guardrails?page&size` | Paginated guardrail audit events |

## Experiments

| Method | Path | Description |
|---|---|---|
| GET/POST | `/experiments` | List / create `{name, description?, type: MODEL_COMPARE\|PROMPT_COMPARE\|EVAL_RUN, config{}}` |
| GET/DELETE | `/experiments/{id}` | Detail (incl. results) / delete |
| POST | `/experiments/{id}/run` | `{input, variants[{label, model?, promptVersionId?, systemPrompt?, userPrompt?}]}` → results |

## Guardrails

Enforced automatically on prompt execution, playground chat and agent runs:

- **Input**: prompt-injection patterns, PII (SSN/card-like), secrets (API keys, tokens), empty/oversized input
- **Output**: size limits, JSON sanity for structured outputs
- **Decisions**: `ALLOW` / `WARN` / `BLOCK` — every check logged to `guardrail_events`
