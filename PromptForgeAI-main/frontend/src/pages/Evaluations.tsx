import { useCallback, useEffect, useState } from 'react';
import { api, Dataset, EvalRun, EvalRunDetail, ModelCatalog, Paginated, Prompt } from '../api/client';
import { Card, EmptyState, ErrorBox, Loading, StatusBadge } from '../components/ui';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { ClipboardCheck, Play } from 'lucide-react';

const ALL_METRICS = ['answer_relevance', 'faithfulness', 'context_relevance', 'completeness',
  'hallucination_risk', 'json_validity'];

export default function Evaluations() {
  const [runs, setRuns] = useState<EvalRun[]>([]);
  const [selected, setSelected] = useState<EvalRunDetail | null>(null);
  const [datasets, setDatasets] = useState<Dataset[]>([]);
  const [catalog, setCatalog] = useState<ModelCatalog | null>(null);
  const [prompts, setPrompts] = useState<Prompt[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  // run form
  const [datasetId, setDatasetId] = useState('');
  const [model, setModel] = useState('');
  const [promptId, setPromptId] = useState('');
  const [metrics, setMetrics] = useState<string[]>(ALL_METRICS);
  const [useJudge, setUseJudge] = useState(false);
  const [systemPrompt, setSystemPrompt] = useState('');
  const [userPrompt, setUserPrompt] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [r, d, c, p] = await Promise.all([
        api.get<EvalRun[]>('/evaluations/runs'),
        api.get<Dataset[]>('/datasets'),
        api.get<ModelCatalog>('/models'),
        api.get<Paginated<Prompt>>('/prompts?page=0&size=50'),
      ]);
      setRuns(r); setDatasets(d); setCatalog(c); setPrompts(p.content);
      if (c.defaultModel) setModel(c.defaultModel);
    } catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  async function selectRun(r: EvalRun) {
    try { setSelected(await api.get<EvalRunDetail>(`/evaluations/runs/${r.id}`)); }
    catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
  }

  async function runEval() {
    if (!datasetId || !model) return;
    setBusy(true); setError('');
    try {
      await api.post('/evaluations/run', {
        datasetId, model, promptId: promptId || null,
        systemPrompt: systemPrompt || null, userPrompt: userPrompt || null,
        metrics, useJudge,
      });
      await load();
    } catch (e) { setError(e instanceof Error ? e.message : 'Evaluation failed'); }
    finally { setBusy(false); }
  }

  function toggleMetric(m: string) {
    setMetrics(prev => prev.includes(m) ? prev.filter(x => x !== m) : [...prev, m]);
  }

  const summaryChart = selected?.summaryScores
    ? Object.entries(selected.summaryScores)
        .filter(([k]) => !['caseCount'].includes(k))
        .map(([metric, avg]) => ({ metric, avg: Math.round(avg * 100) / 100 }))
    : [];

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-xl font-bold text-slate-100">Evaluations</h1>
        <p className="text-sm text-slate-500">Batch evaluation runs with heuristic metrics & LLM-as-judge</p>
      </div>
      {error && <ErrorBox message={error} />}

      <Card title="New Evaluation Run" subtitle="Scores are heuristic estimates — not validated ground truth">
        <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
          <div>
            <label className="label">Dataset</label>
            <select className="input" value={datasetId} onChange={e => setDatasetId(e.target.value)}>
              <option value="">Select…</option>
              {datasets.map(d => <option key={d.id} value={d.id}>{d.name} ({d.caseCount} cases)</option>)}
            </select>
          </div>
          <div>
            <label className="label">Model</label>
            <select className="input" value={model} onChange={e => setModel(e.target.value)}>
              {catalog?.models.map(m => <option key={m.modelName} value={m.modelName}>{m.displayName}</option>)}
            </select>
          </div>
          <div>
            <label className="label">Prompt (optional)</label>
            <select className="input" value={promptId} onChange={e => setPromptId(e.target.value)}>
              <option value="">Use case input directly</option>
              {prompts.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}
            </select>
          </div>
          <div className="flex items-end">
            <button className="btn-primary w-full" onClick={runEval} disabled={busy || !datasetId || !model}>
              <Play size={15} /> {busy ? 'Running…' : 'Run Evaluation'}
            </button>
          </div>
        </div>
        <div className="mt-4">
          <label className="label">Metrics</label>
          <div className="flex flex-wrap gap-2">
            {ALL_METRICS.map(m => (
              <button key={m} onClick={() => toggleMetric(m)}
                className={`px-3 py-1 rounded-full text-xs border transition-colors ${metrics.includes(m) ? 'bg-accent-blue/20 border-accent-blue/50 text-accent-blue' : 'bg-navy-850 border-navy-600 text-slate-500'}`}>
                {m}
              </button>
            ))}
          </div>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 mt-4">
          <div>
            <label className="label">System Prompt override (optional)</label>
            <input className="input text-xs" value={systemPrompt} onChange={e => setSystemPrompt(e.target.value)} placeholder="Leave empty for default" />
          </div>
          <div>
            <label className="label">User Prompt template (optional — use {'{{input}}'})</label>
            <input className="input text-xs" value={userPrompt} onChange={e => setUserPrompt(e.target.value)} placeholder="Answer this: {{input}}" />
          </div>
        </div>
        <label className="flex items-center gap-2 mt-4 text-sm text-slate-400 cursor-pointer">
          <input type="checkbox" className="accent-accent-blue" checked={useJudge} onChange={e => setUseJudge(e.target.checked)} />
          Enable LLM-as-a-judge scoring (adds judge_* metrics)
        </label>
      </Card>

      <div className="grid grid-cols-1 xl:grid-cols-[380px_1fr] gap-5">
        <Card title="Runs" subtitle={`${runs.length} evaluation runs`}>
          {loading ? <Loading /> : runs.length === 0 ? (
            <EmptyState title="No runs yet" hint="Configure a dataset and run your first evaluation above." />
          ) : (
            <div className="space-y-1.5 max-h-[65vh] overflow-y-auto">
              {runs.map(r => (
                <button key={r.id} onClick={() => selectRun(r)}
                  className={`w-full text-left p-3 rounded-lg transition-colors ${selected?.id === r.id ? 'bg-accent-blue/15 border border-accent-blue/40' : 'bg-navy-850 hover:bg-navy-800 border border-transparent'}`}>
                  <div className="flex items-center justify-between">
                    <span className="text-sm text-slate-200 font-medium">{r.model}</span>
                    <StatusBadge status={r.status} />
                  </div>
                  <div className="text-xs text-slate-500 mt-1">
                    {r.caseCount} cases · {new Date(r.createdAt).toLocaleString()}
                  </div>
                </button>
              ))}
            </div>
          )}
        </Card>

        <div className="space-y-5">
          {!selected ? (
            <Card><EmptyState title="Select a run" hint="Choose an evaluation run to inspect scores and per-case results." /></Card>
          ) : (
            <>
              <Card title={`Run — ${selected.model}`} subtitle={selected.status}>
                <div className="grid grid-cols-2 md:grid-cols-4 gap-3 mb-4">
                  {Object.entries(selected.summaryScores || {}).slice(0, 8).map(([k, v]) => (
                    <div key={k} className="bg-navy-850 rounded-lg p-3">
                      <div className="text-[10px] text-slate-500 uppercase">{k}</div>
                      <div className="text-lg font-semibold text-slate-100">{typeof v === 'number' ? v.toFixed(2) : String(v)}</div>
                    </div>
                  ))}
                </div>
                {summaryChart.length > 0 && (
                  <ResponsiveContainer width="100%" height={200}>
                    <BarChart data={summaryChart}>
                      <CartesianGrid stroke="#1a2540" strokeDasharray="3 3" />
                      <XAxis dataKey="metric" tick={{ fill: '#64748b', fontSize: 10 }} interval={0} angle={-25} textAnchor="end" height={50} />
                      <YAxis domain={[0, 1]} tick={{ fill: '#64748b', fontSize: 11 }} />
                      <Tooltip contentStyle={{ background: '#0e1628', border: '1px solid #243352', borderRadius: 8, fontSize: 12 }} />
                      <Bar dataKey="avg" fill="#3b82f6" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                )}
              </Card>

              <Card title="Per-Case Results" subtitle="Scores include explanations; judge_* metrics come from the LLM judge">
                <div className="space-y-2 max-h-[50vh] overflow-y-auto">
                  {selected.caseResults.map((c, i) => (
                    <div key={c.caseId || i} className="p-3 rounded-lg bg-navy-850 border border-navy-700">
                      <div className="text-sm text-slate-300 mb-2">{c.input?.slice(0, 200)}</div>
                      {c.actualOutput && <div className="text-xs text-slate-500 mb-2 line-clamp-2">→ {c.actualOutput}</div>}
                      <div className="flex flex-wrap gap-1.5">
                        {Object.entries(c.scores || {}).map(([m, s]) => (
                          <span key={m} className={`badge border ${s >= 0.7 ? 'bg-emerald-500/15 text-emerald-400 border-emerald-500/30' : s >= 0.4 ? 'bg-amber-500/15 text-amber-400 border-amber-500/30' : 'bg-red-500/15 text-red-400 border-red-500/30'}`}>
                            {m}: {s.toFixed(2)}
                          </span>
                        ))}
                      </div>
                      {c.judgeExplanation && <div className="text-xs text-slate-600 mt-1">Judge: {c.judgeExplanation}</div>}
                    </div>
                  ))}
                </div>
              </Card>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
