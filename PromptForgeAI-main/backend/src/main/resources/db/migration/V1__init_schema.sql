CREATE TABLE users (
    id              UUID PRIMARY KEY,
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    display_name    VARCHAR(255) NOT NULL,
    role            VARCHAR(20)  NOT NULL,
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at      TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE prompts (
    id            UUID PRIMARY KEY,
    owner_id      UUID         NOT NULL REFERENCES users(id),
    name          VARCHAR(255) NOT NULL,
    description   TEXT,
    category      VARCHAR(100),
    tags          VARCHAR(1000),
    created_at    TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at    TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_prompts_owner ON prompts(owner_id);
CREATE INDEX idx_prompts_category ON prompts(category);

CREATE TABLE prompt_versions (
    id             UUID PRIMARY KEY,
    prompt_id      UUID         NOT NULL REFERENCES prompts(id) ON DELETE CASCADE,
    version_no     INTEGER      NOT NULL,
    system_prompt  TEXT,
    user_prompt    TEXT         NOT NULL,
    variables      TEXT,
    model          VARCHAR(100),
    temperature    DOUBLE PRECISION,
    max_tokens     INTEGER,
    notes          TEXT,
    created_by     UUID         REFERENCES users(id),
    created_at     TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT uq_prompt_version UNIQUE (prompt_id, version_no)
);
CREATE INDEX idx_prompt_versions_prompt ON prompt_versions(prompt_id);

CREATE TABLE models (
    id                  UUID PRIMARY KEY,
    provider            VARCHAR(50)  NOT NULL DEFAULT 'openai',
    model_name          VARCHAR(100) NOT NULL UNIQUE,
    display_name        VARCHAR(150) NOT NULL,
    input_cost_per_1m   DOUBLE PRECISION,
    output_cost_per_1m  DOUBLE PRECISION,
    max_output_tokens   INTEGER,
    supports_json       BOOLEAN NOT NULL DEFAULT FALSE,
    enabled             BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE prompt_executions (
    id                UUID PRIMARY KEY,
    prompt_id         UUID REFERENCES prompts(id) ON DELETE SET NULL,
    version_id        UUID REFERENCES prompt_versions(id) ON DELETE SET NULL,
    user_id           UUID         NOT NULL REFERENCES users(id),
    model             VARCHAR(100) NOT NULL,
    variables         TEXT,
    output            TEXT,
    latency_ms        BIGINT,
    prompt_tokens     INTEGER,
    completion_tokens INTEGER,
    status            VARCHAR(20) NOT NULL,
    error             TEXT,
    created_at        TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX idx_prompt_exec_user ON prompt_executions(user_id);
CREATE INDEX idx_prompt_exec_created ON prompt_executions(created_at);

CREATE TABLE experiments (
    id          UUID PRIMARY KEY,
    owner_id    UUID         NOT NULL REFERENCES users(id),
    name        VARCHAR(255) NOT NULL,
    description TEXT,
    type        VARCHAR(50)  NOT NULL,
    status      VARCHAR(30)  NOT NULL DEFAULT 'DRAFT',
    config      TEXT,
    created_at  TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_experiments_owner ON experiments(owner_id);

CREATE TABLE experiment_results (
    id               UUID PRIMARY KEY,
    experiment_id    UUID         NOT NULL REFERENCES experiments(id) ON DELETE CASCADE,
    label            VARCHAR(255),
    model            VARCHAR(100),
    prompt_version_id UUID REFERENCES prompt_versions(id) ON DELETE SET NULL,
    output           TEXT,
    metrics          TEXT,
    latency_ms       BIGINT,
    prompt_tokens    INTEGER,
    completion_tokens INTEGER,
    cost_usd         DOUBLE PRECISION,
    created_at       TIMESTAMP NOT NULL DEFAULT now()
);
CREATE INDEX idx_exp_results_exp ON experiment_results(experiment_id);

CREATE TABLE evaluation_datasets (
    id          UUID PRIMARY KEY,
    owner_id    UUID         NOT NULL REFERENCES users(id),
    name        VARCHAR(255) NOT NULL,
    description TEXT,
    created_at  TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE evaluation_cases (
    id             UUID PRIMARY KEY,
    dataset_id     UUID         NOT NULL REFERENCES evaluation_datasets(id) ON DELETE CASCADE,
    input          TEXT         NOT NULL,
    expected_output TEXT,
    context        TEXT,
    metadata       TEXT,
    created_at     TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_eval_cases_dataset ON evaluation_cases(dataset_id);

CREATE TABLE evaluation_runs (
    id             UUID PRIMARY KEY,
    dataset_id     UUID         REFERENCES evaluation_datasets(id) ON DELETE SET NULL,
    experiment_id  UUID         REFERENCES experiments(id) ON DELETE SET NULL,
    owner_id       UUID         NOT NULL REFERENCES users(id),
    model          VARCHAR(100) NOT NULL,
    prompt_id      UUID REFERENCES prompts(id) ON DELETE SET NULL,
    status         VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    config         TEXT,
    summary        TEXT,
    started_at     TIMESTAMP,
    finished_at    TIMESTAMP,
    created_at     TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_eval_runs_owner ON evaluation_runs(owner_id);

CREATE TABLE evaluation_scores (
    id               UUID PRIMARY KEY,
    run_id           UUID         NOT NULL REFERENCES evaluation_runs(id) ON DELETE CASCADE,
    case_id          UUID         REFERENCES evaluation_cases(id) ON DELETE SET NULL,
    metric           VARCHAR(100) NOT NULL,
    score            DOUBLE PRECISION,
    explanation      TEXT,
    is_ground_truth  BOOLEAN NOT NULL DEFAULT FALSE,
    created_at       TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_eval_scores_run ON evaluation_scores(run_id);
CREATE INDEX idx_eval_scores_metric ON evaluation_scores(metric);

CREATE TABLE documents (
    id           UUID PRIMARY KEY,
    owner_id     UUID         NOT NULL REFERENCES users(id),
    filename     VARCHAR(500) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes   BIGINT       NOT NULL,
    status       VARCHAR(30)  NOT NULL DEFAULT 'UPLOADED',
    error        TEXT,
    created_at   TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_documents_owner ON documents(owner_id);

CREATE TABLE document_chunks (
    id             UUID PRIMARY KEY,
    document_id    UUID         NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    chunk_index    INTEGER      NOT NULL,
    content        TEXT         NOT NULL,
    token_count    INTEGER,
    embedding_json TEXT,
    created_at     TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT uq_doc_chunk UNIQUE (document_id, chunk_index)
);
CREATE INDEX idx_doc_chunks_doc ON document_chunks(document_id);

CREATE TABLE agent_executions (
    id                UUID PRIMARY KEY,
    owner_id          UUID         NOT NULL REFERENCES users(id),
    agent_type        VARCHAR(100) NOT NULL,
    task              TEXT         NOT NULL,
    status            VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    input             TEXT,
    output            TEXT,
    trace             TEXT,
    error             TEXT,
    duration_ms       BIGINT,
    requires_approval BOOLEAN      NOT NULL DEFAULT FALSE,
    approved          BOOLEAN,
    created_at        TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at        TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_agent_exec_owner ON agent_executions(owner_id);
CREATE INDEX idx_agent_exec_status ON agent_executions(status);

CREATE TABLE guardrail_events (
    id          UUID PRIMARY KEY,
    user_id     UUID REFERENCES users(id) ON DELETE SET NULL,
    source      VARCHAR(50)  NOT NULL,
    check_type  VARCHAR(100) NOT NULL,
    severity    VARCHAR(20)  NOT NULL,
    decision    VARCHAR(20)  NOT NULL,
    details     TEXT,
    created_at  TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_guardrail_created ON guardrail_events(created_at);

CREATE TABLE usage_records (
    id                UUID PRIMARY KEY,
    user_id           UUID REFERENCES users(id) ON DELETE SET NULL,
    source            VARCHAR(50) NOT NULL,
    model             VARCHAR(100),
    prompt_tokens     INTEGER,
    completion_tokens INTEGER,
    total_tokens      INTEGER,
    cost_usd          DOUBLE PRECISION,
    latency_ms        BIGINT,
    status            VARCHAR(20) NOT NULL,
    created_at        TIMESTAMP    NOT NULL DEFAULT now()
);
CREATE INDEX idx_usage_user ON usage_records(user_id);
CREATE INDEX idx_usage_created ON usage_records(created_at);
CREATE INDEX idx_usage_model ON usage_records(model);
