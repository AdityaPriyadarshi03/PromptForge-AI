import { useCallback, useEffect, useState } from 'react';
import { api, AgentExecution, AgentInfo, Paginated } from '../api/client';
import { Card, EmptyState, ErrorBox, Loading, StatusBadge } from '../components/ui';
import { Bot, Play, ShieldAlert } from 'lucide-react';

interface AgentFormState {
  question?: string; answer?: string; context?: string; expectedOutput?: string;
  systemPrompt?: string; userPrompt?: string; promptText?: string; goal?: string;
  data?: string; format?: string; criteria?: string;
}

export default function Agents() {
  const [agents, setAgents] = useState<AgentInfo[]>([]);
  const [executions, setExecutions] = useState<AgentExecution[]>([]);
  const [selectedAgent, setSelectedAgent] = useState<AgentInfo | null>(null);
  const [selectedExec, setSelectedExec] = useState<AgentExecution | null>(null);
  const [task, setTask] = useState('');
  const [inputs, setInputs] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [a, e] = await Promise.all([
        api.get<AgentInfo[]>('/agents'),
        api.get<Paginated<AgentExecution>>('/agents/executions?page=0&size=30'),
      ]);
      setAgents(a);
      setExecutions(e.content);
      if (a.length) setSelectedAgent(a[0]);
    } catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  async function runAgent(approve = false) {
    if (!selectedAgent) return;
    setBusy(true); setError('');
    try {
      const input: Record<string, unknown> = {};
      for (const [k, v] of Object.entries(inputs)) {
        if (!v.trim()) continue;
        if (k === 'criteria') {
          try { input[k] = JSON.parse(v); } catch { input[k] = v; }
        } else input[k] = v;
      }
      const exec = await api.post<AgentExecution>('/agents/run', {
        agentType: selectedAgent.type, task, input, approve,
      });
      setSelectedExec(exec);
      const e = await api.get<Paginated<AgentExecution>>('/agents/executions?page=0&size=30');
      setExecutions(e.content);
    } catch (e) { setError(e instanceof Error ? e.message : 'Agent failed'); }
    finally { setBusy(false); }
  }

  async function approveExec(id: string) {
    setBusy(true); setError('');
    try {
      const exec = await api.post<AgentExecution>(`/agents/executions/${id}/approve`);
      setSelectedExec(exec);
      const e = await api.get<Paginated<AgentExecution>>('/agents/executions?page=0&size=30');
      setExecutions(e.content);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed'); }
    finally { setBusy(false); }
  }

  const FIELDS: Record<string, { key: string; label: string; multiline?: boolean }[]> = {
    PROMPT_OPTIMIZER: [
      { key: 'systemPrompt', label: 'System Prompt', multiline: true },
      { key: 'userPrompt', label: 'User Prompt', multiline: true },
      { key: 'goal', label: 'Optimization Goal' },
    ],
    EVALUATION: [
      { key: 'question', label: 'Question' },
      { key: 'answer', label: 'Answer to evaluate', multiline: true },
      { key: 'context', label: 'Context (optional)', multiline: true },
      { key: 'expectedOutput', label: 'Expected Output (optional)', multiline: true },
      { key: 'criteria', label: 'Criteria JSON (optional)', multiline: true },
    ],
    RAG_ANALYSIS: [
      { key: 'question', label: 'Question' },
      { key: 'context', label: 'Retrieved Context', multiline: true },
    ],
    SECURITY_REVIEW: [
      { key: 'systemPrompt', label: 'System Prompt', multiline: true },
      { key: 'userPrompt', label: 'User Prompt', multiline: true },
      { key: 'promptText', label: 'Or raw prompt text', multiline: true },
    ],
    REPORT_GENERATOR: [
      { key: 'data', label: 'Data (JSON/text to report on)', multiline: true },
      { key: 'format', label: 'Format (markdown/json)' },
    ],
  };

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-xl font-bold text-slate-100">AI Agents</h1>
        <p className="text-sm text-slate-500">Specialized agents with structured outputs, traces & approval checkpoints</p>
      </div>
      {error && <ErrorBox message={error} />}

      <div className="grid grid-cols-1 lg:grid-cols-[300px_1fr] gap-5">
        <Card title="Agents">
          {loading ? <Loading /> : (
            <div className="space-y-1.5">
              {agents.map(a => (
                <button key={a.type} onClick={() => { setSelectedAgent(a); setInputs({}); setSelectedExec(null); }}
                  className={`w-full text-left p-3 rounded-lg transition-colors ${selectedAgent?.type === a.type ? 'bg-accent-blue/15 border border-accent-blue/40' : 'bg-navy-850 hover:bg-navy-800 border border-transparent'}`}>
                  <div className="flex items-center justify-between">
                    <span className="text-sm text-slate-200 font-medium flex items-center gap-2">
                      <Bot size={14} className="text-accent-violet" />{a.name}
                    </span>
                    {a.requiresApproval && <ShieldAlert size={13} className="text-amber-400" />}
                  </div>
                  <div className="text-xs text-slate-500 mt-1">{a.description}</div>
                </button>
              ))}
            </div>
          )}
        </Card>

        <div className="space-y-5">
          {selectedAgent && (
            <Card title={`Run — ${selectedAgent.name}`}
              subtitle={selectedAgent.requiresApproval ? 'Requires human approval before execution' : 'Executes immediately'}>
              <div className="space-y-3">
                <div>
                  <label className="label">Task description</label>
                  <input className="input" value={task} onChange={e => setTask(e.target.value)}
                    placeholder={selectedAgent.type === 'REPORT_GENERATOR' ? 'Generate a report from the data…' : 'Describe the task…'} />
                </div>
                {(FIELDS[selectedAgent.type] || []).map(f => (
                  <div key={f.key}>
                    <label className="label">{f.label}</label>
                    {f.multiline ? (
                      <textarea className="input font-mono text-xs" rows={3} value={inputs[f.key] || ''}
                        onChange={e => setInputs({ ...inputs, [f.key]: e.target.value })} />
                    ) : (
                      <input className="input" value={inputs[f.key] || ''}
                        onChange={e => setInputs({ ...inputs, [f.key]: e.target.value })} />
                    )}
                  </div>
                ))}
                <button className="btn-primary" onClick={() => runAgent(false)} disabled={busy}>
                  <Play size={15} /> {busy ? 'Running…' : selectedAgent.requiresApproval ? 'Submit for Approval' : 'Run Agent'}
                </button>
              </div>
            </Card>
          )}

          {selectedExec && (
            <Card title={`Execution — ${selectedExec.agentType}`} subtitle={selectedExec.status}>
              {selectedExec.status === 'WAITING_APPROVAL' && (
                <div className="mb-4 p-3 rounded-lg bg-amber-950/40 border border-amber-800/50 text-amber-300 text-sm flex items-center justify-between">
                  <span>This agent requires approval before executing.</span>
                  <button className="btn-primary !py-1.5" onClick={() => approveExec(selectedExec.id)} disabled={busy}>Approve & Run</button>
                </div>
              )}
              {selectedExec.error && <ErrorBox message={selectedExec.error} />}
              {selectedExec.output && (
                <div>
                  <div className="label">Output</div>
                  <pre className="text-xs bg-navy-950 rounded-lg p-4 overflow-auto max-h-80 text-slate-300">
                    {JSON.stringify(selectedExec.output, null, 2)}
                  </pre>
                </div>
              )}
              {selectedExec.trace && selectedExec.trace.length > 0 && (
                <div className="mt-4">
                  <div className="label">Execution Trace</div>
                  <div className="space-y-1">
                    {selectedExec.trace.map((t, i) => (
                      <div key={i} className="flex gap-3 text-xs">
                        <span className="text-accent-violet font-mono w-20 shrink-0">{String(t.step)}</span>
                        <span className="text-slate-400">{String(t.detail)}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </Card>
          )}

          <Card title="Execution History">
            {executions.length === 0 ? <EmptyState title="No agent runs" hint="Run an agent above to see executions here." /> : (
              <div className="space-y-1.5 max-h-[40vh] overflow-y-auto">
                {executions.map(e => (
                  <button key={e.id} onClick={() => setSelectedExec(e)}
                    className={`w-full text-left p-3 rounded-lg transition-colors ${selectedExec?.id === e.id ? 'bg-accent-blue/15 border border-accent-blue/40' : 'bg-navy-850 hover:bg-navy-800 border border-transparent'}`}>
                    <div className="flex items-center justify-between">
                      <span className="text-sm text-slate-200">{e.agentType}</span>
                      <StatusBadge status={e.status} />
                    </div>
                    <div className="text-xs text-slate-500 mt-1 truncate">{e.task} · {e.durationMs ? `${e.durationMs}ms` : ''}</div>
                  </button>
                ))}
              </div>
            )}
          </Card>
        </div>
      </div>
    </div>
  );
}
