import { FormEvent, useCallback, useEffect, useState } from 'react';
import { api, Dataset, EvalCase, Paginated } from '../api/client';
import { Card, EmptyState, ErrorBox, Loading } from '../components/ui';
import { Database, Plus, Trash2, Upload } from 'lucide-react';

export default function Datasets() {
  const [datasets, setDatasets] = useState<Dataset[]>([]);
  const [selected, setSelected] = useState<Dataset | null>(null);
  const [cases, setCases] = useState<EvalCase[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [newName, setNewName] = useState('');
  const [newDesc, setNewDesc] = useState('');
  const [caseInput, setCaseInput] = useState('');
  const [caseExpected, setCaseExpected] = useState('');
  const [caseContext, setCaseContext] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try { setDatasets(await api.get<Dataset[]>('/datasets')); }
    catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  async function selectDataset(d: Dataset) {
    setSelected(d);
    try { setCases(await api.get<EvalCase[]>(`/datasets/${d.id}/cases`)); }
    catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
  }

  async function createDataset(e: FormEvent) {
    e.preventDefault();
    setBusy(true); setError('');
    try {
      const d = await api.post<Dataset>('/datasets', { name: newName, description: newDesc });
      setNewName(''); setNewDesc('');
      await load();
      await selectDataset(d);
    } catch (err) { setError(err instanceof Error ? err.message : 'Failed'); }
    finally { setBusy(false); }
  }

  async function deleteDataset(d: Dataset) {
    if (!confirm(`Delete dataset "${d.name}" and all its cases?`)) return;
    try {
      await api.delete(`/datasets/${d.id}`);
      if (selected?.id === d.id) { setSelected(null); setCases([]); }
      await load();
    } catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
  }

  async function addCase(e: FormEvent) {
    e.preventDefault();
    if (!selected || !caseInput.trim()) return;
    setBusy(true); setError('');
    try {
      await api.post(`/datasets/${selected.id}/cases`, {
        input: caseInput, expectedOutput: caseExpected || null, context: caseContext || null,
      });
      setCaseInput(''); setCaseExpected(''); setCaseContext('');
      await selectDataset(selected);
      await load();
    } catch (err) { setError(err instanceof Error ? e instanceof Error ? err.message : 'Failed' : 'Failed'); }
    finally { setBusy(false); }
  }

  async function deleteCase(c: EvalCase) {
    if (!selected) return;
    await api.delete(`/datasets/${selected.id}/cases/${c.id}`);
    await selectDataset(selected);
    await load();
  }

  async function importJson(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file || !selected) return;
    try {
      const text = await file.text();
      const parsed = JSON.parse(text);
      const arr = Array.isArray(parsed) ? parsed : parsed.cases;
      if (!Array.isArray(arr)) throw new Error('JSON must be an array of cases or {"cases": [...]}');
      await api.post(`/datasets/${selected.id}/cases/bulk`, arr.map((c: Record<string, unknown>) => ({
        input: c.input, expectedOutput: c.expected_output ?? c.expectedOutput,
        context: c.context, metadata: c.metadata,
      })));
      await selectDataset(selected);
      await load();
    } catch (err) { setError(err instanceof Error ? err.message : 'Import failed'); }
    e.target.value = '';
  }

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-xl font-bold text-slate-100">Evaluation Datasets</h1>
        <p className="text-sm text-slate-500">Manage test cases used by the Evaluation Engine</p>
      </div>
      {error && <ErrorBox message={error} />}

      <div className="grid grid-cols-1 lg:grid-cols-[320px_1fr] gap-5">
        <div className="space-y-5">
          <Card title="Datasets">
            <form onSubmit={createDataset} className="space-y-2 mb-4">
              <input className="input" placeholder="Dataset name" value={newName} onChange={e => setNewName(e.target.value)} required />
              <input className="input" placeholder="Description (optional)" value={newDesc} onChange={e => setNewDesc(e.target.value)} />
              <button className="btn-primary w-full" disabled={busy}><Plus size={15} /> Create Dataset</button>
            </form>
            {loading ? <Loading /> : datasets.length === 0 ? (
              <EmptyState title="No datasets" hint="Create a dataset to hold evaluation test cases." />
            ) : (
              <div className="space-y-1.5">
                {datasets.map(d => (
                  <div key={d.id}
                    className={`flex items-center justify-between p-3 rounded-lg cursor-pointer transition-colors ${selected?.id === d.id ? 'bg-accent-blue/15 border border-accent-blue/40' : 'bg-navy-850 hover:bg-navy-800 border border-transparent'}`}
                    onClick={() => selectDataset(d)}>
                    <div className="min-w-0">
                      <div className="text-sm text-slate-200 truncate flex items-center gap-2">
                        <Database size={13} className="text-accent-violet shrink-0" />{d.name}
                      </div>
                      <div className="text-xs text-slate-500 mt-0.5">{d.caseCount} cases</div>
                    </div>
                    <button className="btn-ghost !p-1.5 text-red-400" onClick={e => { e.stopPropagation(); deleteDataset(d); }}>
                      <Trash2 size={14} />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </Card>
        </div>

        <Card title={selected ? `Cases — ${selected.name}` : 'Select a dataset'}
          actions={selected && (
            <label className="btn-secondary cursor-pointer !py-1.5 !px-3 text-xs">
              <Upload size={13} /> Import JSON
              <input type="file" accept=".json" className="hidden" onChange={importJson} />
            </label>
          )}>
          {!selected ? (
            <EmptyState title="No dataset selected" hint="Choose or create a dataset on the left." />
          ) : (
            <div className="space-y-4">
              <form onSubmit={addCase} className="grid grid-cols-1 md:grid-cols-3 gap-3">
                <textarea className="input text-xs" rows={2} placeholder="Input (question/prompt) *" value={caseInput} onChange={e => setCaseInput(e.target.value)} required />
                <textarea className="input text-xs" rows={2} placeholder="Expected output (optional)" value={caseExpected} onChange={e => setCaseExpected(e.target.value)} />
                <div className="flex gap-2">
                  <textarea className="input text-xs flex-1" rows={2} placeholder="Context (optional)" value={caseContext} onChange={e => setCaseContext(e.target.value)} />
                  <button className="btn-primary self-end" disabled={busy}><Plus size={15} /></button>
                </div>
              </form>
              {cases.length === 0 ? (
                <EmptyState title="No cases yet" hint={'Add cases manually or import a JSON file: [{"input": "…", "expected_output": "…", "context": "…"}]'} />
              ) : (
                <div className="space-y-2 max-h-[55vh] overflow-y-auto">
                  {cases.map(c => (
                    <div key={c.id} className="p-3 rounded-lg bg-navy-850 border border-navy-700">
                      <div className="flex justify-between items-start gap-3">
                        <div className="flex-1 min-w-0">
                          <div className="text-sm text-slate-200">{c.input.slice(0, 140)}{c.input.length > 140 ? '…' : ''}</div>
                          {c.expectedOutput && <div className="text-xs text-slate-500 mt-1">Expected: {c.expectedOutput.slice(0, 100)}…</div>}
                          {c.context && <div className="text-xs text-slate-600 mt-0.5">Context: {c.context.slice(0, 80)}…</div>}
                        </div>
                        <button className="btn-ghost !p-1.5 text-red-400 shrink-0" onClick={() => deleteCase(c)}><Trash2 size={14} /></button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
