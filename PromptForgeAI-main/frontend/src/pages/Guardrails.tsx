import { useCallback, useEffect, useState } from 'react';
import { api, GuardrailEvent, Paginated } from '../api/client';
import { Card, EmptyState, ErrorBox, Loading, StatusBadge } from '../components/ui';
import { ShieldCheck } from 'lucide-react';

export default function Guardrails() {
  const [events, setEvents] = useState<GuardrailEvent[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [filter, setFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = useCallback(async (p: number) => {
    setLoading(true);
    try {
      const res = await api.get<Paginated<GuardrailEvent>>(`/observability/guardrails?page=${p}&size=25`);
      setEvents(res.content);
      setTotalPages(res.totalPages);
      setPage(p);
    } catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(0); }, [load]);

  const filtered = filter ? events.filter(e =>
    e.checkType.toLowerCase().includes(filter.toLowerCase()) ||
    e.source.toLowerCase().includes(filter.toLowerCase()) ||
    (e.details || '').toLowerCase().includes(filter.toLowerCase())) : events;

  const stats = {
    total: events.length,
    blocked: events.filter(e => e.decision === 'BLOCK').length,
    warned: events.filter(e => e.decision === 'WARN').length,
    critical: events.filter(e => e.severity === 'CRITICAL' || e.severity === 'HIGH').length,
  };

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-xl font-bold text-slate-100">AI Guardrails</h1>
        <p className="text-sm text-slate-500">Deterministic security checks, audit events & enforcement log</p>
      </div>
      {error && <ErrorBox message={error} />}

      <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
        {[
          ['Events (page)', stats.total],
          ['Blocked', stats.blocked],
          ['Warnings', stats.warned],
          ['High/Critical', stats.critical],
        ].map(([label, value]) => (
          <div key={label as string} className="card p-4">
            <div className="text-xs text-slate-500 uppercase tracking-wider">{label}</div>
            <div className="text-2xl font-bold text-slate-100 mt-1">{value}</div>
          </div>
        ))}
      </div>

      <Card title="Protection Rules" subtitle="Enforced deterministically before/after every LLM call">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-sm">
          {[
            ['Prompt Injection', 'Pattern detection: instruction overrides, jailbreaks, DAN mode, delimiter smuggling'],
            ['PII & Secrets', 'SSN, credit-card-like numbers, API keys/tokens/passwords in input & output'],
            ['Input Limits', 'Empty input and oversized payloads (>200K chars) are blocked'],
            ['Output Validation', 'Size limits and JSON-schema sanity checks on structured outputs'],
            ['Rate Limiting', 'Per-user fixed-window limiter (configurable requests/minute)'],
            ['Audit Trail', 'Every finding persisted with severity, decision and timestamp'],
          ].map(([t, d]) => (
            <div key={t} className="flex gap-3 p-3 rounded-lg bg-navy-850 border border-navy-700">
              <ShieldCheck size={16} className="text-accent-cyan shrink-0 mt-0.5" />
              <div>
                <div className="text-slate-200 font-medium">{t}</div>
                <div className="text-xs text-slate-500 mt-0.5">{d}</div>
              </div>
            </div>
          ))}
        </div>
      </Card>

      <Card title="Guardrail Event Log" actions={
        <input className="input !w-56 !py-1.5 text-xs" placeholder="Filter events…" value={filter} onChange={e => setFilter(e.target.value)} />
      }>
        {loading ? <Loading /> : filtered.length === 0 ? (
          <EmptyState title="No guardrail events" hint="Events appear when prompts are checked — including clean ALLOW audits." />
        ) : (
          <div className="space-y-1.5">
            {filtered.map(e => (
              <div key={e.id} className="flex items-center gap-3 p-3 rounded-lg bg-navy-850 border border-navy-700">
                <StatusBadge status={e.decision} />
                <div className="flex-1 min-w-0">
                  <div className="text-sm text-slate-200">{e.checkType} <span className="text-slate-500">· {e.source}</span></div>
                  <div className="text-xs text-slate-500 truncate">{e.details}</div>
                </div>
                <div className="text-right shrink-0">
                  <StatusBadge status={e.severity} />
                  <div className="text-[10px] text-slate-600 mt-1">{new Date(e.createdAt).toLocaleString()}</div>
                </div>
              </div>
            ))}
          </div>
        )}
        {totalPages > 1 && (
          <div className="flex justify-center gap-2 mt-4">
            <button className="btn-secondary !py-1.5" disabled={page === 0} onClick={() => load(page - 1)}>Prev</button>
            <span className="text-xs text-slate-500 self-center">Page {page + 1} / {totalPages}</span>
            <button className="btn-secondary !py-1.5" disabled={page >= totalPages - 1} onClick={() => load(page + 1)}>Next</button>
          </div>
        )}
      </Card>
    </div>
  );
}
