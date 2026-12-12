import { FormEvent, useCallback, useEffect, useState } from 'react';
import {
  api, Execution, Paginated, PreviewResponse, Prompt, PromptVersion,
} from '../api/client';
import { Card, EmptyState, ErrorBox, Loading, StatusBadge } from '../components/ui';
import { GitBranch, Play, Plus, Save, Trash2, Eye, History, RotateCcw } from 'lucide-react';

export default function PromptStudio() {
  const [prompts, setPrompts] = useState<Prompt[]>([]);
  const [selected, setSelected] = useState<Prompt | null>(null);
  const [versions, setVersions] = useState<PromptVersion[]>([]);
  const [executions, setExecutions] = useState<Execution[]>([]);
  const [tab, setTab] = useState<'edit' | 'versions' | 'history'>('edit');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  // editor state
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState('');
  const [tags, setTags] = useState('');
  const [systemPrompt, setSystemPrompt] = useState('');
  const [userPrompt, setUserPrompt] = useState('');
  const [variables, setVariables] = useState('');
  const [model, setModel] = useState('');
  const [temperature, setTemperature] = useState('0.7');
  const [maxTokens, setMaxTokens] = useState('');
  const [notes, setNotes] = useState('');
  const [varValues, setVarValues] = useState<Record<string, string>>({});
  const [preview, setPreview] = useState<PreviewResponse | null>(null);
  const [execution, setExecution] = useState<Execution | null>(null);
  const [busy, setBusy] = useState(false);

  const loadPrompts = useCallback(async () => {
    setLoading(true);
    try {
      const res = await api.get<Paginated<Prompt>>('/prompts?page=0&size=50');
      setPrompts(res.content);
    } catch (e) { setError(e instanceof Error ? e.message : 'Failed to load'); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { loadPrompts(); }, [loadPrompts]);

  async function selectPrompt(p: Prompt) {
    setSelected(p);
    setName(p.name); setDescription(p.description || ''); setCategory(p.category || ''); setTags(p.tags || '');
    setSystemPrompt(''); setUserPrompt(''); setVariables(''); setModel(''); setTemperature('0.7'); setMaxTokens(''); setNotes('');
    setVarValues({}); setPreview(null); setExecution(null); setTab('edit');
    try {
      const vs = await api.get<PromptVersion[]>(`/prompts/${p.id}/versions`);
      setVersions(vs);
      const latest = vs[0];
      if (latest) {
        setSystemPrompt(latest.systemPrompt || '');
        setUserPrompt(latest.userPrompt);
        setVariables((latest.variables || []).join(', '));
        setModel(latest.model || '');
        setTemperature(String(latest.temperature ?? 0.7));
        setMaxTokens(latest.maxTokens ? String(latest.maxTokens) : '');
      }
      const ex = await api.get<Paginated<Execution>>(`/prompts/${p.id}/executions?page=0&size=20`);
      setExecutions(ex.content);
    } catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
  }

  async function createPrompt(e: FormEvent) {
    e.preventDefault();
    setBusy(true); setError('');
    try {
      const p = await api.post<Prompt>('/prompts', { name, description, category, tags });
      await loadPrompts();
      await selectPrompt({ ...p });
      setNotice('Prompt created — add a version to start executing.');
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed'); }
    finally { setBusy(false); }
  }

  async function saveVersion() {
    if (!selected) return;
    setBusy(true); setError(''); setNotice('');
    try {
      const variableList = variables.split(',').map(v => v.trim()).filter(Boolean);
      await api.post<PromptVersion>(`/prompts/${selected.id}/versions`, {
        systemPrompt: systemPrompt || null, userPrompt,
        variables: variableList,
        model: model || null,
        temperature: temperature ? parseFloat(temperature) : null,
        maxTokens: maxTokens ? parseInt(maxTokens) : null,
        notes: notes || null,
      });
      const vs = await api.get<PromptVersion[]>(`/prompts/${selected.id}/versions`);
      setVersions(vs);
      setNotice(`Version saved (v${vs[0]?.versionNo}).`);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed'); }
    finally { setBusy(false); }
  }

  async function restoreVersion(v: PromptVersion) {
    if (!selected) return;
    try {
      await api.post(`/prompts/${selected.id}/versions/${v.versionNo}/restore`);
      const p = await api.get<Prompt>(`/prompts/${selected.id}`);
      await selectPrompt(p);
      setNotice(`Restored v${v.versionNo} as new latest version.`);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed'); }
  }

  async function doPreview() {
    setBusy(true); setError('');
    try {
      const res = await api.post<PreviewResponse>('/prompts/preview', {
        systemPrompt, userPrompt, variables: varValues,
      });
      setPreview(res);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed'); }
    finally { setBusy(false); }
  }

  async function doExecute() {
    if (!selected || !userPrompt.trim()) return;
    setBusy(true); setError(''); setExecution(null);
    try {
      const latest = versions[0];
      const res = await api.post<Execution>('/prompts/execute', {
        promptId: selected.id,
        versionId: latest?.id,
        variables: varValues,
      });
      setExecution(res);
      const ex = await api.get<Paginated<Execution>>(`/prompts/${selected.id}/executions?page=0&size=20`);
      setExecutions(ex.content);
      if (res.status === 'BLOCKED') setError('Execution blocked by guardrails: ' + res.error);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed'); }
    finally { setBusy(false); }
  }

  const templateVars = Array.from(new Set(
    [...(systemPrompt.matchAll(/\{\{\s*([a-zA-Z_][a-zA-Z0-9_]*)\s*\}\}/g))].map(m => m[1])
      .concat([...(userPrompt.matchAll(/\{\{\s*([a-zA-Z_][a-zA-Z0-9_]*)\s*\}\}/g))].map(m => m[1]))
  ));

  return (
    <div className="space-y-5">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-bold text-slate-100">Prompt Studio</h1>
          <p className="text-sm text-slate-500">Versioned prompt engineering with variables, preview & execution</p>
        </div>
      </div>
      {error && <ErrorBox message={error} />}
      {notice && <div className="bg-emerald-950/40 border border-emerald-800/50 text-emerald-300 text-sm rounded-lg px-4 py-2.5">{notice}</div>}

      <div className="grid grid-cols-1 lg:grid-cols-[280px_1fr] gap-5">
        {/* Prompt list */}
        <Card className="h-fit">
          <div className="flex items-center justify-between mb-3">
            <h3 className="text-sm font-semibold">My Prompts</h3>
            <button className="btn-ghost !p-1.5" onClick={() => { setSelected(null); setName(''); setUserPrompt(''); setSystemPrompt(''); }} title="New prompt">
              <Plus size={16} />
            </button>
          </div>
          {loading ? <Loading /> : prompts.length === 0 ? (
            <EmptyState title="No prompts yet" hint="Create your first prompt template." />
          ) : (
            <div className="space-y-1.5 max-h-[60vh] overflow-y-auto">
              {prompts.map(p => (
                <button key={p.id} onClick={() => selectPrompt(p)}
                  className={`w-full text-left p-3 rounded-lg transition-colors ${selected?.id === p.id ? 'bg-accent-blue/15 border border-accent-blue/40' : 'bg-navy-850 hover:bg-navy-800 border border-transparent'}`}>
                  <div className="text-sm text-slate-200 font-medium truncate">{p.name}</div>
                  <div className="text-xs text-slate-500 mt-0.5">{p.versionCount} version{p.versionCount === 1 ? '' : 's'}{p.category ? ` · ${p.category}` : ''}</div>
                </button>
              ))}
            </div>
          )}
        </Card>

        {/* Editor */}
        <div className="space-y-5">
          {!selected ? (
            <Card>
              <form onSubmit={createPrompt} className="space-y-4 max-w-lg">
                <h3 className="text-sm font-semibold">Create Prompt</h3>
                <div>
                  <label className="label">Name</label>
                  <input className="input" value={name} onChange={e => setName(e.target.value)} required placeholder="e.g. Support Ticket Summarizer" />
                </div>
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="label">Category</label>
                    <input className="input" value={category} onChange={e => setCategory(e.target.value)} placeholder="support, code…" />
                  </div>
                  <div>
                    <label className="label">Tags (comma separated)</label>
                    <input className="input" value={tags} onChange={e => setTags(e.target.value)} placeholder="prod, v1" />
                  </div>
                </div>
                <div>
                  <label className="label">Description</label>
                  <input className="input" value={description} onChange={e => setDescription(e.target.value)} />
                </div>
                <button className="btn-primary" disabled={busy}><Plus size={15} /> Create Prompt</button>
              </form>
            </Card>
          ) : (
            <>
              <Card>
                <div className="flex gap-1 mb-4 border-b border-navy-700">
                  {([['edit', 'Editor'], ['versions', `Versions (${versions.length})`], ['history', `History (${executions.length})`]] as const).map(([k, l]) => (
                    <button key={k} onClick={() => setTab(k)}
                      className={`px-3 py-2 text-sm border-b-2 -mb-px transition-colors ${tab === k ? 'border-accent-blue text-accent-blue' : 'border-transparent text-slate-500 hover:text-slate-300'}`}>
                      {l}
                    </button>
                  ))}
                </div>

                {tab === 'edit' && (
                  <div className="space-y-4">
                    <div className="grid grid-cols-3 gap-3">
                      <div className="col-span-2">
                        <label className="label">Prompt Name</label>
                        <input className="input" value={name} onChange={e => setName(e.target.value)} />
                      </div>
                      <div>
                        <label className="label">Model</label>
                        <input className="input" value={model} onChange={e => setModel(e.target.value)} placeholder="default" />
                      </div>
                    </div>
                    <div>
                      <label className="label">System Prompt</label>
                      <textarea className="input font-mono text-xs" rows={4} value={systemPrompt}
                        onChange={e => setSystemPrompt(e.target.value)} placeholder="You are a helpful assistant…" />
                    </div>
                    <div>
                      <label className="label">User Prompt (supports {'{{variable}}'})</label>
                      <textarea className="input font-mono text-xs" rows={5} value={userPrompt}
                        onChange={e => setUserPrompt(e.target.value)} placeholder="Summarize {{document}}…" required />
                    </div>
                    <div className="grid grid-cols-3 gap-3">
                      <div>
                        <label className="label">Declared Variables (comma separated)</label>
                        <input className="input" value={variables} onChange={e => setVariables(e.target.value)} placeholder="document, tone" />
                      </div>
                      <div>
                        <label className="label">Temperature</label>
                        <input className="input" type="number" step="0.1" min="0" max="2" value={temperature} onChange={e => setTemperature(e.target.value)} />
                      </div>
                      <div>
                        <label className="label">Max Tokens</label>
                        <input className="input" type="number" value={maxTokens} onChange={e => setMaxTokens(e.target.value)} placeholder="default" />
                      </div>
                    </div>
                    <div>
                      <label className="label">Version Notes</label>
                      <input className="input" value={notes} onChange={e => setNotes(e.target.value)} placeholder="What changed in this version…" />
                    </div>
                    <div className="flex gap-2">
                      <button className="btn-primary" onClick={saveVersion} disabled={busy || !userPrompt.trim()}>
                        <Save size={15} /> Save New Version
                      </button>
                    </div>
                  </div>
                )}

                {tab === 'versions' && (
                  <div className="space-y-2">
                    {versions.length === 0 ? <EmptyState title="No versions" hint="Save your first version from the Editor tab." /> :
                      versions.map(v => (
                        <div key={v.id} className="p-3 rounded-lg bg-navy-850 border border-navy-700">
                          <div className="flex items-center justify-between">
                            <div className="flex items-center gap-2">
                              <GitBranch size={14} className="text-accent-violet" />
                              <span className="text-sm font-medium text-slate-200">v{v.versionNo}</span>
                              {v.model && <span className="text-xs text-slate-500">{v.model}</span>}
                              <span className="text-xs text-slate-600">{new Date(v.createdAt).toLocaleString()}</span>
                            </div>
                            <button className="btn-ghost !py-1 !px-2 text-xs" onClick={() => restoreVersion(v)}>
                              <RotateCcw size={12} /> Restore
                            </button>
                          </div>
                          {v.notes && <div className="text-xs text-slate-500 mt-1">{v.notes}</div>}
                          <div className="text-xs text-slate-500 mt-1 font-mono truncate">{v.userPrompt?.slice(0, 120)}</div>
                        </div>
                      ))}
                  </div>
                )}

                {tab === 'history' && (
                  <div className="space-y-2">
                    {executions.length === 0 ? <EmptyState title="No executions" hint="Run the prompt to see history." /> :
                      executions.map(e => (
                        <div key={e.id} className="p-3 rounded-lg bg-navy-850 border border-navy-700">
                          <div className="flex items-center justify-between">
                            <span className="text-xs text-slate-500">{new Date(e.createdAt).toLocaleString()}</span>
                            <StatusBadge status={e.status} />
                          </div>
                          <div className="text-xs text-slate-400 mt-1">
                            {e.model} · {e.latencyMs ?? '—'}ms · {e.promptTokens ?? 0}+{e.completionTokens ?? 0} tokens
                          </div>
                          {e.output && <div className="text-xs text-slate-500 mt-1 line-clamp-2">{e.output}</div>}
                          {e.error && <div className="text-xs text-red-400 mt-1">{e.error}</div>}
                        </div>
                      ))}
                  </div>
                )}
              </Card>

              {/* Variables + execute */}
              <Card title="Test & Execute" subtitle="Fill variables and run against the latest saved version">
                {templateVars.length > 0 && (
                  <div className="grid grid-cols-2 gap-3 mb-4">
                    {templateVars.map(v => (
                      <div key={v}>
                        <label className="label">{`{{${v}}}`}</label>
                        <input className="input" value={varValues[v] || ''}
                          onChange={e => setVarValues({ ...varValues, [v]: e.target.value })} />
                      </div>
                    ))}
                  </div>
                )}
                <div className="flex gap-2 mb-4">
                  <button className="btn-secondary" onClick={doPreview} disabled={busy}><Eye size={15} /> Preview Render</button>
                  <button className="btn-primary" onClick={doExecute} disabled={busy || !versions.length}>
                    <Play size={15} /> Execute
                  </button>
                </div>
                {preview && (
                  <div className="mb-4 p-3 rounded-lg bg-navy-850 border border-navy-700 text-xs font-mono whitespace-pre-wrap text-slate-400 max-h-48 overflow-y-auto">
                    {preview.renderedUser}
                  </div>
                )}
                {execution && (
                  <div className="p-3 rounded-lg bg-navy-850 border border-navy-700">
                    <div className="flex items-center justify-between mb-2">
                      <span className="text-xs text-slate-500">{execution.model} · {execution.latencyMs}ms · {execution.promptTokens}+{execution.completionTokens} tokens</span>
                      <StatusBadge status={execution.status} />
                    </div>
                    <div className="text-sm text-slate-300 whitespace-pre-wrap">{execution.output || execution.error}</div>
                  </div>
                )}
              </Card>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
