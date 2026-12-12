import { useEffect, useState } from 'react';
import {
  Activity, Bot, CheckCircle2, Clock, Coins, Database, FlaskConical,
  TerminalSquare, XCircle, Zap,
} from 'lucide-react';
import {
  Area, AreaChart, Bar, BarChart, CartesianGrid, Cell, Pie, PieChart,
  ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts';
import { api, Charts, Experiment } from '../api/client';
import type { Overview } from '../api/client';
import { Card, EmptyState, ErrorBox, Loading, StatCard, StatusBadge } from '../components/ui';
import { Link } from 'react-router-dom';

const COLORS = ['#3b82f6', '#8b5cf6', '#22d3ee', '#34d399', '#f59e0b', '#f472b6'];

export default function Overview() {
  const [overview, setOverview] = useState<Overview | null>(null);
  const [charts, setCharts] = useState<Charts | null>(null);
  const [experiments, setExperiments] = useState<Experiment[]>([]);
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([
      api.get<Overview>('/observability/overview?days=30'),
      api.get<Charts>('/observability/charts?days=30'),
      api.get<Experiment[]>('/experiments'),
    ]).then(([o, c, e]) => { setOverview(o); setCharts(c); setExperiments(e); })
      .catch(err => setError(err.message));
  }, []);

  if (error) return <ErrorBox message={error} />;
  if (!overview) return <Loading label="Loading dashboard…" />;

  const requests = charts?.series?.requests || [];
  const hasData = overview.totalRequests > 0;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-bold text-slate-100">Overview</h1>
        <p className="text-sm text-slate-500">Platform telemetry · last 30 days</p>
      </div>

      {!hasData && (
        <Card>
          <EmptyState
            title="No LLM activity yet"
            hint="Run your first prompt in the Model Playground or Prompt Studio to start collecting telemetry, cost and evaluation metrics."
            action={<Link to="/playground" className="btn-primary">Open Playground</Link>}
          />
        </Card>
      )}

      <div className="grid grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-4">
        <StatCard label="Total Requests" value={overview.totalRequests.toLocaleString()}
          sub={`${overview.successRequests} ok · ${overview.failedRequests} failed`}
          icon={<Activity size={20} />} />
        <StatCard label="Avg Latency" value={`${Math.round(overview.avgLatencyMs)}ms`}
          icon={<Clock size={20} />} />
        <StatCard label="Tokens Used" value={overview.totalTokens.toLocaleString()}
          icon={<Zap size={20} />} />
        <StatCard label="Est. Cost" value={`$${overview.totalCostUsd.toFixed(4)}`}
          icon={<Coins size={20} />} />
        <StatCard label="Models Active"
          value={new Set(overview.modelUsage.map(m => m.model)).size}
          icon={<FlaskConical size={20} />} />
        <StatCard label="Agent Runs"
          value={overview.agentStatus.reduce((s, a) => s + a.count, 0)}
          icon={<Bot size={20} />} />
      </div>

      <div className="grid grid-cols-1 xl:grid-cols-3 gap-6">
        <Card title="Requests & Tokens" className="xl:col-span-2" subtitle="Daily LLM usage">
          {requests.length === 0 ? (
            <EmptyState title="No usage data" hint="Data appears after your first API call." />
          ) : (
            <ResponsiveContainer width="100%" height={240}>
              <AreaChart data={requests}>
                <defs>
                  <linearGradient id="g1" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stopColor="#3b82f6" stopOpacity={0.4} />
                    <stop offset="100%" stopColor="#3b82f6" stopOpacity={0} />
                  </linearGradient>
                </defs>
                <CartesianGrid stroke="#1a2540" strokeDasharray="3 3" />
                <XAxis dataKey="bucket" tick={{ fill: '#64748b', fontSize: 11 }} />
                <YAxis tick={{ fill: '#64748b', fontSize: 11 }} />
                <Tooltip contentStyle={{ background: '#0e1628', border: '1px solid #243352', borderRadius: 8, fontSize: 12 }} />
                <Area type="monotone" dataKey="value" stroke="#3b82f6" fill="url(#g1)" name="Requests" />
              </AreaChart>
            </ResponsiveContainer>
          )}
        </Card>

        <Card title="Model Usage" subtitle="By request count">
          {overview.modelUsage.length === 0 ? (
            <EmptyState title="No model usage" />
          ) : (
            <ResponsiveContainer width="100%" height={240}>
              <PieChart>
                <Pie data={overview.modelUsage} dataKey="requests" nameKey="model" innerRadius={50} outerRadius={85} paddingAngle={3}>
                  {overview.modelUsage.map((_, i) => <Cell key={i} fill={COLORS[i % COLORS.length]} />)}
                </Pie>
                <Tooltip contentStyle={{ background: '#0e1628', border: '1px solid #243352', borderRadius: 8, fontSize: 12 }} />
              </PieChart>
            </ResponsiveContainer>
          )}
          <div className="space-y-1.5 mt-2">
            {overview.modelUsage.slice(0, 5).map((m, i) => (
              <div key={m.model} className="flex items-center justify-between text-xs">
                <span className="flex items-center gap-2 text-slate-400">
                  <span className="w-2.5 h-2.5 rounded-sm" style={{ background: COLORS[i % COLORS.length] }} />
                  {m.model}
                </span>
                <span className="text-slate-500">{m.requests} · ${m.costUsd.toFixed(4)}</span>
              </div>
            ))}
          </div>
        </Card>
      </div>

      <div className="grid grid-cols-1 xl:grid-cols-2 gap-6">
        <Card title="Recent Experiments" subtitle="Latest experiment runs">
          {experiments.length === 0 ? (
            <EmptyState title="No experiments" hint="Create comparisons in the Experiments module."
              action={<Link to="/experiments" className="btn-secondary">New Experiment</Link>} />
          ) : (
            <div className="space-y-2">
              {experiments.slice(0, 6).map(e => (
                <Link key={e.id} to="/experiments" className="flex items-center justify-between p-3 rounded-lg bg-navy-850 hover:bg-navy-800 transition-colors">
                  <div>
                    <div className="text-sm text-slate-200">{e.name}</div>
                    <div className="text-xs text-slate-500">{e.type} · {new Date(e.createdAt).toLocaleDateString()}</div>
                  </div>
                  <StatusBadge status={e.status} />
                </Link>
              ))}
            </div>
          )}
        </Card>

        <Card title="Recent Errors" subtitle="Failed LLM requests">
          {overview.recentErrors.length === 0 ? (
            <EmptyState title="No recent errors" hint="Failed requests will appear here." />
          ) : (
            <div className="space-y-2">
              {overview.recentErrors.map((e, i) => (
                <div key={i} className="flex items-center gap-3 p-3 rounded-lg bg-navy-850">
                  <XCircle size={16} className="text-red-400 shrink-0" />
                  <div className="flex-1 min-w-0">
                    <div className="text-sm text-slate-300">{e.source} · {e.model || 'unknown'}</div>
                    <div className="text-xs text-slate-500">{new Date(e.createdAt).toLocaleString()}</div>
                  </div>
                  <StatusBadge status={e.status} />
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
