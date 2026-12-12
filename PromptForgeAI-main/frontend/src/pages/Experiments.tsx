import { FormEvent, useCallback, useEffect, useState } from 'react';
import { api, Experiment, Paginated, PromptVersion } from '../api/client';
import { Card, EmptyState, ErrorBox, Loading, StatusBadge } from '../components/ui';
import { Beaker, Play, Plus, Trash2 } from 'lucide-react';

interface Variant {
  label: string; model: string; promptVersionId: string;
  systemPrompt: string; userPrompt: string;
}

export default function Experiments() {
  const [experiments, setExperiments] = useState<Experiment[]>([]);
  const [selected, setSelected] = useState<Experiment | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  // create form
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [type, setType] = useState('MODEL_COMPARE');
  const [showCreate, setShowCreate] = useState(false);

  // run form
  const [runInput, setRunInput] = useState('');
  const [variants, setVariants] = useState<Variant[]>([
    { label: 'Variant A', model: '', promptVersionId: '', systemPrompt: '', userPrompt: '' },
    { label: 'Variant B', model: '', promptVersionId: '', systemPrompt: '', userPrompt: '' },
  ]);
  const [allVersions, setAllVersions] = useState<{ id: string; label: string }[]>([]);

  const load = useCallback(async () => {
    setLoading(true);
    try { setExperiments(await api.get<Experiment[]>('/experiments')); }
    catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  async function selectExperiment(e: Experiment) {
    try { setSelected(await api.get<Experiment>(`/experiments/${e.id}`)); }
    catch (err) { setError(err instanceof Error ? err.message : 'Failed'); }
  }

  async function createExperiment(e: FormEvent) {
    e.preventDefault();
    setBusy(true); setError('');
    try {
      const exp = await api.post<Experiment>('/experiments', { name, description, type, config: {} });
      setName(''); setDescription(''); setShowCreate(false);
      await load();
      await selectExperiment(exp);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed'); }
    finally { setBusy(false); }
  }

  async function deleteExperiment(e: Experiment) {
    if (!confirm(`Delete experiment "${e.name}"?`)) return;
    await api.delete(`/experiments/${e.id}`);
    if (selected?.id === e.id) setSelected(null);
    await load();
  }

  async function loadVersionsForSelect() {
    // gather versions across user's prompts for the dropdown
    const prompts = await api.get<Paginated<{ id: string; name: string }>>('/prompts?page=0&size=50');
    const list: { id: string; label: string }[] = [];
    for (const p of prompts.content) {
      const vs = await api.get<PromptVersion[]>(`/prompts/${p.id}/versions`);
      vs.forEach(v => list.push({ id: v.id, label: `${p.name} v${v.versionNo}` }));
    }
    setAllVersions(list);
  }

  function updateVariant(i: number, patch: Partial<Variant>) {
    setVariants(prev => prev.map((v, idx) => idx === i ? { ...v, ...patch } : v));
  }

  async function runExperiment() {
    if (!selected) return;
    setBusy(true); setError('');
    try {
      await api.post(`/experiments/${selected.id}/run`, {
        input: runInput,
        variants: variants.map(v => ({
          label: v.label,
          model: v.model || null,
          promptVersionId: v.promptVersionId || null,
          systemPrompt: v.systemPrompt || null,
          userPrompt: v.userPrompt || null,
        })),
      });
      await selectExperiment(selected);
      await load();
    } catch (e) { setError(e instanceof Error ? e.message : 'Run failed'); }
    finally { setBusy(false); }
  }

  return (
    <div className="space-y-5">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-bold text-slate-100">Experiments</h1>
          <p className="text-sm text-slate-500">Compare prompt versions & models, reproduce & export results</p>
        </div>
        <button className="btn-primary" onClick={() => { setShowCreate(!showCreate); loadVersionsForSelect(); }}>
          <Plus size={15} /> New Experiment
        </button>
      </div>
      {error && <ErrorBox message={error} />}

      {showCreate && (
        <Card title="Create Experiment">
          <form onSubmit={createExperiment} className="grid grid-cols-1 md:grid-cols-4 gap-3">
            <input className="input" placeholder="Name *" value={name} onChange={e => setName(e.target.value)} required />
            <input className="input" placeholder="Description" value={description} onChange={e => setDescription(e.target.value)} />
            <select className="input" value={type} onChange={e => setType(e.target.value)}>
              <option value="MODEL_COMPARE">Model Comparison</option>
              <option value="PROMPT_COMPARE">Prompt Comparison</option>
              <option value="EVAL_RUN">Evaluation Run</option>
            </select>
            <button className="btn-primary" disabled={busy}>Create</button>
          </form>
        </Card>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-[340px_1fr] gap-5">
        <Card title="Experiments">
          {loading ? <Loading /> : experiments.length === 0 ? (
            <EmptyState title="No experiments" hint="Create an experiment to compare models or prompt versions." />
          ) : (
            <div className="space-y-1.5 max-h-[65vh] overflow-y-auto">
              {experiments.map(e => (
                <div key={e.id}
                  className={`flex items-center justify-between p-3 rounded-lg cursor-pointer transition-colors ${selected?.id === e.id ? 'bg-accent-blue/15 border border-accent-blue/40' : 'bg-navy-850 hover:bg-navy-800 border border-transparent'}`}
                  onClick={() => selectExperiment(e)}>
                  <div className="min-w-0">
                    <div className="text-sm text-slate-200 flex items-center gap-2">
                      <Beaker size={13} className="text-accent-violet shrink-0" />{e.name}
                    </div>
                    <div className="text-xs text-slate-500 mt-0.5">{e.type} · {e.results.length} results</div>
                  </div>
                  <div className="flex items-center gap-1">
                    <StatusBadge status={e.status} />
                    <button className="btn-ghost !p-1 text-red-400" onClick={ev => { ev.stopPropagation(); deleteExperiment(e); }}>
                      <Trash2 size={13} />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </Card>

        <div className="space-y-5">
          {!selected ? (
            <Card><EmptyState title="Select an experiment" hint="Pick an experiment to configure and run comparisons." /></Card>
          ) : (
            <>
              <Card title={`Run — ${selected.name}`} subtitle={`${selected.type} · ${selected.status}`}>
                <div className="space-y-4">
                  <div>
                    <label className="label">Input text (shared across variants)</label>
                    <textarea className="input text-xs" rows={3} value={runInput} onChange={e => setRunInput(e.target.value)}
                      placeholder="The prompt input all variants will receive…" />
                  </div>
                  {variants.map((v, i) => (
                    <div key={i} className="p-4 rounded-lg bg-navy-850 border border-navy-700 space-y-2">
                      <div className="flex items-center justify-between">
                        <span className="text-xs font-medium text-slate-400">Variant {String.fromCharCode(65 + i)}</span>
                        {variants.length > 1 && (
                          <button className="btn-ghost !p-1 text-red-400" onClick={() => setVariants(prev => prev.filter((_, idx) => idx !== i))}>
                            <Trash2 size={13} />
                          </button>
                        )}
                      </div>
                      <div className="grid grid-cols-2 gap-2">
                        <input className="input text-xs" placeholder="Label" value={v.label} onChange={e => updateVariant(i, { label: e.target.value })} />
                        <input className="input text-xs" placeholder="Model (e.g. gpt-5.4-mini)" value={v.model} onChange={e => updateVariant(i, { model: e.target.value })} />
                      </div>
                      <select className="input text-xs" value={v.promptVersionId} onChange={e => updateVariant(i, { promptVersionId: e.target.value })}>
                        <option value="">Inline prompts below (or pick a saved version)</option>
                        {allVersions.map(av => <option key={av.id} value={av.id}>{av.label}</option>)}
                      </select>
                      <input className="input text-xs font-mono" placeholder="System prompt (optional)" value={v.systemPrompt} onChange={e => updateVariant(i, { systemPrompt: e.target.value })} />
                      <textarea className="input text-xs font-mono" rows={2} placeholder="User prompt — use {{input}} for shared input" value={v.userPrompt} onChange={e => updateVariant(i, { userPrompt: e.target.value })} />
                    </div>
                  ))}
                  {variants.length < 6 && (
                    <button className="btn-secondary" onClick={() => setVariants(prev => [...prev, { label: `Variant ${String.fromCharCode(65 + prev.length)}`, model: '', promptVersionId: '', systemPrompt: '', userPrompt: '' }])}>
                      <Plus size={14} /> Add Variant
                    </button>
                  )}
                  <button className="btn-primary" onClick={runExperiment} disabled={busy || variants.length === 0}>
                    <Play size={15} /> {busy ? 'Running…' : 'Run Experiment'}
                  </button>
                </div>
              </Card>

              {selected.results.length > 0 && (
                <Card title="Results" subtitle="Side-by-side outputs with latency, tokens & cost">
                  <div className={selected.results.length > 1 ? 'grid grid-cols-1 lg:grid-cols-2 gap-4' : ''}>
                    {selected.results.map(r => (
                      <div key={r.id} className="p-4 rounded-lg bg-navy-850 border border-navy-700">
                        <div className="flex justify-between items-center mb-2">
                          <span className="text-sm font-medium text-slate-200">{r.label || r.model}</span>
                          <span className="text-xs text-slate-500">{r.model}</span>
                        </div>
                        <div className="text-xs text-slate-500 mb-2">
                          {r.latencyMs}ms · {r.promptTokens}+{r.completionTokens} tok · ${r.costUsd?.toFixed(5)}
                        </div>
                        <pre className="text-xs text-slate-300 whitespace-pre-wrap font-mono bg-navy-950 rounded p-3 max-h-64 overflow-auto">
                          {r.output}
                        </pre>
                      </div>
                    ))}
                  </div>
                  <div className="mt-4">
                    <button className="btn-secondary" onClick={() => {
                      const blob = new Blob([JSON.stringify(selected.results, null, 2)], { type: 'application/json' });
                      const a = document.createElement('a');
                      a.href = URL.createObjectURL(blob);
                      a.download = `${selected.name}-results.json`;
                      a.click();
                    }}>Export Results (JSON)</button>
                  </div>
                </Card>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
