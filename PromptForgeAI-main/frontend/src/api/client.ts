const BASE = '/api';

export class ApiError extends Error {
  status: number;
  code: string;
  fieldErrors?: Record<string, string>;
  constructor(status: number, code: string, message: string, fieldErrors?: Record<string, string>) {
    super(message);
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

function getToken(): string | null {
  return localStorage.getItem('pf_token');
}

export function setToken(token: string | null) {
  if (token) localStorage.setItem('pf_token', token);
  else localStorage.removeItem('pf_token');
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = {
    ...(options.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
    ...(options.headers as Record<string, string> || {}),
  };
  const token = getToken();
  if (token) headers['Authorization'] = `Bearer ${token}`;

  const res = await fetch(`${BASE}${path}`, { ...options, headers });

  if (res.status === 401) {
    setToken(null);
    window.location.href = '/login';
    throw new ApiError(401, 'UNAUTHORIZED', 'Session expired');
  }

  if (!res.ok) {
    let code = 'ERROR', message = res.statusText, fieldErrors;
    try {
      const body = await res.json();
      code = body.code || code;
      message = body.message || message;
      fieldErrors = body.fieldErrors;
    } catch { /* non-JSON error */ }
    throw new ApiError(res.status, code, message, fieldErrors);
  }

  if (res.status === 204) return undefined as T;
  return res.json();
}

export const api = {
  get: <T>(path: string) => request<T>(path),
  post: <T>(path: string, body?: unknown) =>
    request<T>(path, { method: 'POST', body: body instanceof FormData ? body : JSON.stringify(body ?? {}) }),
  put: <T>(path: string, body?: unknown) =>
    request<T>(path, { method: 'PUT', body: JSON.stringify(body ?? {}) }),
  delete: <T>(path: string) => request<T>(path, { method: 'DELETE' }),
};

// ---------- Types ----------
export interface User { id: string; email: string; displayName: string; role: string; createdAt: string }
export interface AuthResponse { token: string; tokenType: string; user: User }

export interface Paginated<T> { content: T[]; page: number; size: number; totalElements: number; totalPages: number }

export interface PromptVersion {
  id: string; promptId: string; versionNo: number; systemPrompt?: string; userPrompt: string;
  variables: string[]; model?: string; temperature?: number; maxTokens?: number;
  notes?: string; createdAt: string;
}
export interface Prompt {
  id: string; name: string; description?: string; category?: string; tags?: string;
  versionCount: number; latestVersion?: PromptVersion; createdAt: string; updatedAt: string;
}
export interface Execution {
  id: string; promptId?: string; versionId?: string; model: string; output?: string;
  latencyMs?: number; promptTokens?: number; completionTokens?: number;
  status: string; error?: string; createdAt: string;
}
export interface PreviewResponse {
  systemPrompt?: string; userPrompt: string; variables: string[];
  renderedSystem?: string; renderedUser: string; missingVariables: string[];
}

export interface ModelInfo {
  id: string; modelName: string; displayName: string; provider: string;
  inputCostPer1m?: number; outputCostPer1m?: number; maxOutputTokens?: number;
  supportsJson: boolean; enabled: boolean;
}
export interface ModelCatalog { models: ModelInfo[]; defaultModel: string; openAiConfigured: boolean }
export interface ChatResponse {
  content?: string; model: string; latencyMs?: number; promptTokens?: number;
  completionTokens?: number; costUsd?: number; executionId?: string;
  guardrail?: { decision: string; findings: { check: string; severity: string; decision: string; details: string }[] };
}
export interface PlaygroundHistory {
  id: string; model: string; output?: string; latencyMs?: number; promptTokens?: number;
  completionTokens?: number; costUsd?: number; status: string; createdAt: string;
}

export interface Dataset { id: string; name: string; description?: string; caseCount: number; createdAt: string }
export interface EvalCase {
  id: string; datasetId: string; input: string; expectedOutput?: string;
  context?: string; metadata?: Record<string, unknown>; createdAt: string;
}
export interface EvalScore { id: string; caseId?: string; metric: string; score: number; explanation?: string; groundTruth: boolean }
export interface EvalRun {
  id: string; datasetId?: string; model: string; status: string;
  summaryScores?: Record<string, number>; caseCount: number;
  startedAt?: string; finishedAt?: string; createdAt: string;
}
export interface EvalRunDetail {
  id: string; model: string; status: string; config?: Record<string, unknown>;
  summaryScores?: Record<string, number>; scores: EvalScore[];
  caseResults: { caseId: string; input?: string; actualOutput?: string; scores?: Record<string, number>; judgeExplanation?: string }[];
  createdAt: string;
}

export interface DocumentInfo {
  id: string; filename: string; contentType: string; sizeBytes: number;
  status: string; error?: string; chunkCount: number; createdAt: string;
}
export interface Chunk { id: string; chunkIndex: number; content: string; tokenCount?: number }
export interface RagQueryResponse {
  answer: string; context: { chunkId: string; documentId: string; filename: string; chunkIndex: number; content: string; similarity: number }[];
  citations: { index: number; documentId: string; filename: string; chunkIndex: number; similarity: number }[];
  latencyMs?: number; status: string;
}

export interface AgentInfo { type: string; name: string; description: string; requiresApproval: boolean }
export interface AgentExecution {
  id: string; agentType: string; task: string; status: string;
  input?: Record<string, unknown>; output?: Record<string, unknown>;
  trace?: Record<string, unknown>[]; error?: string; durationMs?: number;
  requiresApproval: boolean; approved?: boolean; createdAt: string;
}

export interface Experiment {
  id: string; name: string; description?: string; type: string; status: string;
  config?: Record<string, unknown>;
  results: { id: string; label?: string; model?: string; output?: string; latencyMs?: number;
    promptTokens?: number; completionTokens?: number; costUsd?: number;
    metrics?: Record<string, unknown>; createdAt: string }[];
  createdAt: string; updatedAt: string;
}

export interface Overview {
  totalRequests: number; successRequests: number; failedRequests: number;
  avgLatencyMs: number; totalTokens: number; promptTokens: number; completionTokens: number;
  totalCostUsd: number;
  modelUsage: { model: string; requests: number; costUsd: number }[];
  sourceUsage: { source: string; requests: number }[];
  scoreTrends: { date: string; metric: string; avgScore: number }[];
  recentErrors: { source: string; model?: string; status: string; createdAt: string }[];
  agentStatus: { status: string; count: number }[];
}
export interface UsageRecord {
  id: string; source: string; model?: string; promptTokens?: number; completionTokens?: number;
  totalTokens?: number; costUsd?: number; latencyMs?: number; status: string; createdAt: string;
}
export interface GuardrailEvent {
  id: string; source: string; checkType: string; severity: string; decision: string;
  details?: string; createdAt: string;
}
export interface Charts { series: Record<string, { bucket: string; value: number }[]> }
