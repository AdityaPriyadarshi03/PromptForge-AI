import { useCallback, useEffect, useState } from 'react';
import { api, Charts, GuardrailEvent, Overview, Paginated, UsageRecord } from '../api/client';
import { Card, EmptyState, ErrorBox, Loading, StatusBadge } from '../components/ui';
import {
  Bar, BarChart, CartesianGrid, Legend, Line, LineChart, ResponsiveContainer,
  Tooltip, XAxis, YAxis,
} from 'recharts';
import { Activity } from 'lucide-react';

export default function Observability() {
  const [overview, setOverview] = useState<Overview | null>(null);
  const [charts, setCharts] = useState<Charts | null>(null);
  const [usage, setUsage] = useState<UsageRecord[]>([]);
  const [guardrails, setGuardrails] = useState<GuardrailEvent[]>([]);
  const [tab, setTab] = useState<'usage' | 'guardrails'>('usage');
  const [days, setDays] = useState(30);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [o, c, u, g] = await Promise.all([
        api.get<Overview>(`/observability/overview?days=${days}`),
        api.get<Charts>(`/observability/charts?days=${days}`),
        api.get<Paginated<UsageRecord>>('/observability/usage?page=0&size=50'),
        api.get<Paginated<GuardrailEvent>>('/observability/guardrails?page=0&size=50'),
      ]);
      setOverview(o); setCharts(c); setUsage(u.content); setGuardrails(g.content);
    } catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
    finally { setLoading(false); }
  }, [days]);

  useEffect(() => { load(); }, [load]);

  if (error) return <ErrorBox message={error} />;
  if (!overview || !charts) return <Loading label="Loading telemetry…" />;

  const requestsData = charts.series.requests || [];
  const costData = charts.series.cost || [];

  return (
    <div className="space-y-5">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-bold text-slate-100">Observability</h1>
          <p className="text-sm text-slate-500">LLM request telemetry, token usage, cost & error tracking</p>
        </div>
        <select className="input !w-36" value={days} onChange={e => setDays(parseInt(e.target.value))}>
          {[7, 14, 30, 90].map(d => <option key={d} value={d}>Last {d} days</option>)}
        </select>
      </div>

      <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
        <div className="card p-4"><div className="text-xs text-slate-500 uppercase">Requests</div><div className="text-2xl font-bold">{overview.totalRequests}</div></div>
        <div className="card p-4"><div className="text-xs text-slate-500 uppercase">Success Rate</div><div className="text-2xl font-bold text-emerald-400">{overview.totalRequests ? ((overview.successRequests / overview.totalRequests) * 100).toFixed(1) : 0}%</div></div>
        <div className="card p-4"><div className="text-xs text-slate-500 uppercase">Tokens</div><div className="text-2xl font-bold">{overview.totalTokens.toLocaleString()}</div></div>
        <div className="card p-4"><div className="text-xs text-slate-500 uppercase">Cost</div><div className="text-2xl font-bold">${overview.totalCostUsd.toFixed(4)}</div></div>
      </div>

      <div className="grid grid-cols-1 xl:grid-cols-2 gap-5">
        <Card title="Daily Requests" subtitle="LLM calls per day">
          {requestsData.length === 0 ? <EmptyState title="No data" /> : (
            <ResponsiveContainer width="100%" height={220}>
              <LineChart data={requestsData}>
                <CartesianGrid stroke="#1a2540" strokeDasharray="3 3" />
                <XAxis dataKey="bucket" tick={{ fill: '#64748b', fontSize: 11 }} />
                <YAxis tick={{ fill: '#64748b', fontSize: 11 }} />
                <Tooltip contentStyle={{ background: '#0e1628', border: '1px solid #243352', borderRadius: 8, fontSize: 12 }} />
                <Line type="monotone" dataKey="value" stroke="#3b82f6" strokeWidth={2} dot={false} name="Requests" />
              </LineChart>
            </ResponsiveContainer>
          )}
        </Card>
        <Card title="Daily Cost (USD)" subtitle="Estimated spend per day">
          {costData.length === 0 ? <EmptyState title="No data" /> : (
            <ResponsiveContainer width="100%" height={220}>
              <BarChart data={costData}>
                <CartesianGrid stroke="#1a2540" strokeDasharray="3 3" />
                <XAxis dataKey="bucket" tick={{ fill: '#64748b', fontSize: 11 }} />
                <YAxis tick={{ fill: '#64748b', fontSize: 11 }} />
                <Tooltip contentStyle={{ background: '#0e1628', border: '1px solid #243352', borderRadius: 8, fontSize: 12 }} />
                <Bar dataKey="value" fill="#8b5cf6" radius={[4, 4, 0, 0]} name="Cost ($)" />
              </BarChart>
            </ResponsiveContainer>
          )}
        </Card>
      </div>

      <Card title="Usage by Source" subtitle="Where LLM calls originate">
        {overview.sourceUsage.length === 0 ? <EmptyState title="No data" /> : (
          <div className="grid grid-cols-2 md:grid-cols-5 gap-3">
            {overview.sourceUsage.map(s => (
              <div key={s.source} className="bg-navy-850 rounded-lg p-3 text-center">
                <div className="text-lg font-bold text-slate-100">{s.requests}</div>
                <div className="text-xs text-slate-500">{s.source}</div>
              </div>
            ))}
          </div>
        )}
      </Card>

      <Card title="Model Usage Distribution">
        {overview.modelUsage.length === 0 ? <EmptyState title="No data" /> : (
          <div className="space-y-2">
            {overview.modelUsage.map(m => {
              const max = Math.max(...overview.modelUsage.map(x => x.requests));
              return (
                <div key={m.model} className="flex items-center gap-3">
                  <span className="w-32 text-xs text-slate-400 truncate">{m.model}</span>
                  <div className="flex-1 h-5 bg-navy-850 rounded overflow-hidden">
                    <div className="h-full bg-gradient-to-r from-accent-blue to-accent-violet rounded"
                      style={{ width: `${(m.requests / max) * 100}%` }} />
                  </div>
                  <span className="w-20 text-right text-xs text-slate-500">{m.requests} · ${m.costUsd.toFixed(4)}</span>
                </div>
              );
            })}
          </div>
        )}
      </Card>

      <Card title="Request Log & Guardrail Events" actions={
        <div className="flex gap-1">
          {(['usage', 'guardrails'] as const).map(t => (
            <button key={t} onClick={() => setTab(t)}
              className={`px-3 py-1.5 rounded-lg text-xs ${tab === t ? 'bg-accent-blue/20 text-accent-blue' : 'text-slate-500 hover:text-slate-300'}`}>
              {t === 'usage' ? 'Usage Records' : 'Guardrail Events'}
            </button>
          ))}
        </div>
      }>
        {tab === 'usage' ? (
          usage.length === 0 ? <EmptyState title="No usage records" hint="Records appear after LLM calls." /> : (
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead><tr className="text-left text-xs text-slate-500 border-b border-navy-700">
                  <th className="py-2 pr-4">Time</th><th className="py-2 pr-4">Source</th><th className="py-2 pr-4">Model</th>
                  <th className="py-2 pr-4">Tokens</th><th className="py-2 pr-4">Cost</th><th className="py-2 pr-4">Latency</th><th className="py-2">Status</th>
                </tr></thead>
                <tbody>
                  {usage.map(u => (
                    <tr key={u.id} className="border-b border-navy-800">
                      <td className="py-2 pr-4 text-slate-500 text-xs">{new Date(u.createdAt).toLocaleString()}</td>
                      <td className="py-2 pr-4 text-slate-300">{u.source}</td>
                      <td className="py-2 pr-4 text-slate-400 text-xs">{u.model || '—'}</td>
                      <td className="py-2 pr-4 text-slate-400">{u.totalTokens ?? '—'}</td>
                      <td className="py-2 pr-4 text-slate-400">{u.costUsd != null ? `$${u.costUsd.toFixed(5)}` : '—'}</td>
                      <td className="py-2 pr-4 text-slate-400">{u.latencyMs != null ? `${u.latencyMs}ms` : '—'}</td>
                      <td className="py-2"><StatusBadge status={u.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        ) : (
          guardrails.length === 0 ? <EmptyState title="No guardrail events" /> : (
            <div className="space-y-1.5 max-h-96 overflow-y-auto">
              {guardrails.map(g => (
                <div key={g.id} className="flex items-center gap-3 p-2.5 rounded-lg bg-navy-850 text-sm">
                  <StatusBadge status={g.decision} />
                  <span className="text-slate-300 flex-1 truncate">{g.checkType} · {g.source}</span>
                  <StatusBadge status={g.severity} />
                  <span className="text-xs text-slate-600">{new Date(g.createdAt).toLocaleTimeString()}</span>
                </div>
              ))}
            </div>
          )
        )}
      </Card>
    </div>
  );
}
