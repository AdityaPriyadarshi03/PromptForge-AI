import { useEffect, useState } from 'react';
import { api, ChatResponse, ModelCatalog, PlaygroundHistory, Paginated } from '../api/client';
import { Card, EmptyState, ErrorBox, Loading, StatusBadge } from '../components/ui';
import { Columns2, Play, Save, Send, Zap } from 'lucide-react';

export default function Playground() {
  const [catalog, setCatalog] = useState<ModelCatalog | null>(null);
  const [models, setModels] = useState<string[]>([]);
  const [compare, setCompare] = useState(false);
  const [systemPrompt, setSystemPrompt] = useState('You are a helpful assistant.');
  const [userPrompt, setUserPrompt] = useState('');
  const [temperature, setTemperature] = useState('0.7');
  const [maxTokens, setMaxTokens] = useState('');
  const [jsonMode, setJsonMode] = useState(false);
  const [variables, setVariables] = useState('{}');
  const [results, setResults] = useState<ChatResponse[]>([]);
  const [history, setHistory] = useState<PlaygroundHistory[]>([]);
  const [showHistory, setShowHistory] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [expName, setExpName] = useState('');

  useEffect(() => {
    api.get<ModelCatalog>('/models').then(c => {
      setCatalog(c);
      setModels([c.defaultModel || c.models[0]?.modelName || '']);
    }).catch(e => setError(e.message));
    api.get<Paginated<PlaygroundHistory>>('/playground/history?page=0&size=20')
      .then(r => setHistory(r.content)).catch(() => {});
  }, []);

  function toggleModel(m: string) {
    setModels(prev => prev.includes(m) ? prev.filter(x => x !== m) : [...prev, m].slice(0, 4));
  }

  function parseVariables(): Record<string, string> | undefined {
    try {
      const v = JSON.parse(variables || '{}');
      return typeof v === 'object' && v !== null ? v : undefined;
    } catch { return undefined; }
  }

  async function run() {
    if (!userPrompt.trim() || models.length === 0) return;
    setBusy(true); setError(''); setResults([]);
    try {
      const vars = parseVariables();
      if (compare || models.length > 1) {
        const res = await api.post<{ results: ChatResponse[] }>('/playground/compare', {
          models, systemPrompt, userPrompt,
          temperature: parseFloat(temperature),
          maxTokens: maxTokens ? parseInt(maxTokens) : null,
          variables: vars,
        });
        setResults(res.results);
      } else {
        const res = await api.post<ChatResponse>('/playground/chat', {
          model: models[0], systemPrompt, userPrompt,
          temperature: parseFloat(temperature),
          maxTokens: maxTokens ? parseInt(maxTokens) : null,
          jsonMode,
          variables: vars,
        });
        setResults([res]);
      }
      api.get<Paginated<PlaygroundHistory>>('/playground/history?page=0&size=20')
        .then(r => setHistory(r.content)).catch(() => {});
    } catch (e) { setError(e instanceof Error ? e.message : 'Request failed'); }
    finally { setBusy(false); }
  }

  async function saveAsExperiment() {
    if (!expName.trim() || results.length === 0) return;
    try {
      await api.post('/playground/save-experiment', {
        name: expName,
        description: 'Saved from Model Playground',
        requestJson: JSON.stringify({ models, systemPrompt, userPrompt, temperature, maxTokens }),
        responseJson: JSON.stringify(results),
      });
      setExpName('');
    } catch (e) { setError(e instanceof Error ? e.message : 'Failed to save'); }
  }

  const selectedModel = catalog?.models.find(m => m.modelName === models[0]);

  return (
    <div className="space-y-5">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-bold text-slate-100">Model Playground</h1>
          <p className="text-sm text-slate-500">Chat with LLMs, compare models side-by-side, measure latency & cost</p>
        </div>
        <button className="btn-secondary" onClick={() => setShowHistory(!showHistory)}>
          {showHistory ? 'Hide History' : 'History'}
        </button>
      </div>

      {catalog && !catalog.openAiConfigured && (
        <div className="bg-amber-950/40 border border-amber-800/50 text-amber-300 text-sm rounded-lg px-4 py-3">
          OPENAI_API_KEY is not configured on the server. Set it in your environment to run live completions.
        </div>
      )}
      {error && <ErrorBox message={error} />}

      {showHistory && (
        <Card title="Execution History">
          {history.length === 0 ? <EmptyState title="No history" hint="Completed playground runs appear here." /> : (
            <div className="space-y-2 max-h-80 overflow-y-auto">
              {history.map(h => (
                <div key={h.id} className="p-3 rounded-lg bg-navy-850 border border-navy-700">
                  <div className="flex justify-between text-xs text-slate-500">
                    <span>{h.model} · {h.latencyMs}ms · {h.promptTokens}+{h.completionTokens} tok · ${h.costUsd?.toFixed(5)}</span>
                    <StatusBadge status={h.status} />
                  </div>
                  <div className="text-sm text-slate-300 mt-1 line-clamp-2">{h.output}</div>
                </div>
              ))}
            </div>
          )}
        </Card>
      )}

      <div className="grid grid-cols-1 xl:grid-cols-[1fr_380px] gap-5">
        <Card title="Prompt" subtitle="System + user message with dynamic variables">
          <div className="space-y-4">
            <div>
              <label className="label">System Prompt</label>
              <textarea className="input font-mono text-xs" rows={3} value={systemPrompt} onChange={e => setSystemPrompt(e.target.value)} />
            </div>
            <div>
              <label className="label">User Prompt (supports {'{{var}}'} — provide JSON below)</label>
              <textarea className="input font-mono text-xs" rows={6} value={userPrompt} onChange={e => setUserPrompt(e.target.value)}
                placeholder="Type your prompt… use {{name}} style variables" />
            </div>
            <div>
              <label className="label">Variables (JSON object)</label>
              <input className="input font-mono text-xs" value={variables} onChange={e => setVariables(e.target.value)} placeholder='{"name": "Alice"}' />
            </div>
          </div>
        </Card>

        <div className="space-y-5">
          <Card title="Model Configuration">
            <div className="space-y-3">
              <div>
                <label className="label">Models {compare || models.length > 1 ? `(up to 4)` : ''}</label>
                <div className="space-y-1.5 max-h-44 overflow-y-auto">
                  {catalog?.models.map(m => (
                    <label key={m.modelName}
                      className={`flex items-center gap-2 p-2 rounded-lg cursor-pointer text-sm transition-colors ${models.includes(m.modelName) ? 'bg-accent-blue/15 border border-accent-blue/40' : 'bg-navy-850 border border-navy-700 hover:bg-navy-800'}`}>
                      <input type="checkbox" className="accent-accent-blue" checked={models.includes(m.modelName)}
                        onChange={() => toggleModel(m.modelName)} />
                      <span className="flex-1 text-slate-200">{m.displayName}</span>
                      <span className="text-[10px] text-slate-500">${m.inputCostPer1m}/1M in</span>
                    </label>
                  ))}
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="label">Temperature</label>
                  <input className="input" type="number" step="0.1" min="0" max="2" value={temperature} onChange={e => setTemperature(e.target.value)} />
                </div>
                <div>
                  <label className="label">Max Tokens</label>
                  <input className="input" type="number" value={maxTokens} onChange={e => setMaxTokens(e.target.value)} placeholder="auto" />
                </div>
              </div>
              <label className="flex items-center gap-2 text-sm text-slate-400 cursor-pointer">
                <input type="checkbox" className="accent-accent-blue" checked={jsonMode}
                  onChange={e => setJsonMode(e.target.checked)} disabled={!selectedModel?.supportsJson} />
                JSON mode {selectedModel && !selectedModel.supportsJson && '(unsupported by model)'}
              </label>
              <button className="btn-primary w-full" onClick={run} disabled={busy || !userPrompt.trim() || models.length === 0}>
                {busy ? <><div className="w-4 h-4 border-2 border-white border-t-transparent rounded-full animate-spin" /> Running…</> : <><Send size={15} /> Run{models.length > 1 ? ` (${models.length} models)` : ''}</>}
              </button>
            </div>
          </Card>

          {results.length > 0 && (
            <Card title="Save Experiment" subtitle="Persist this run for later comparison">
              <div className="flex gap-2">
                <input className="input" placeholder="Experiment name" value={expName} onChange={e => setExpName(e.target.value)} />
                <button className="btn-secondary shrink-0" onClick={saveAsExperiment} disabled={!expName.trim()}>
                  <Save size={15} />
                </button>
              </div>
            </Card>
          )}
        </div>
      </div>

      {/* Results */}
      {results.length > 0 && (
        <div className={results.length > 1 ? 'grid grid-cols-1 lg:grid-cols-2 gap-5' : ''}>
          {results.map((r, i) => (
            <Card key={i}
              title={r.model}
              subtitle={`${r.latencyMs ?? '—'}ms · ${r.promptTokens ?? 0} prompt + ${r.completionTokens ?? 0} completion tokens · $${(r.costUsd ?? 0).toFixed(5)}`}>
              {r.guardrail && (
                <div className={`mb-3 text-xs rounded-lg px-3 py-2 border ${r.guardrail.decision === 'BLOCK' ? 'bg-red-950/40 border-red-800 text-red-300' : 'bg-amber-950/40 border-amber-800 text-amber-300'}`}>
                  Guardrail: {r.guardrail.decision} — {r.guardrail.findings.map(f => f.check).join(', ')}
                </div>
              )}
              <div className="text-sm text-slate-300 whitespace-pre-wrap font-mono text-[13px] bg-navy-950 rounded-lg p-4 max-h-[420px] overflow-y-auto">
                {r.content || '(no content)'}
              </div>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}
