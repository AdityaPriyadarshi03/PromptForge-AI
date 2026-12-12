import { useAuth } from '../auth/AuthContext';
import { api, ModelInfo } from '../api/client';
import { Card } from '../components/ui';
import { useEffect, useState } from 'react';
import { KeyRound, Server, User } from 'lucide-react';

export default function Settings() {
  const { user } = useAuth();
  const [models, setModels] = useState<ModelInfo[]>([]);
  const [msg, setMsg] = useState('');

  useEffect(() => {
    api.get<{ models: ModelInfo[] }>('/models').then(r => setModels(r.models)).catch(() => {});
  }, []);

  return (
    <div className="space-y-5 max-w-3xl">
      <div>
        <h1 className="text-xl font-bold text-slate-100">Settings</h1>
        <p className="text-sm text-slate-500">Account, model catalog & platform configuration</p>
      </div>
      {msg && <div className="bg-emerald-950/40 border border-emerald-800/50 text-emerald-300 text-sm rounded-lg px-4 py-2.5">{msg}</div>}

      <Card title="Account" subtitle="Your profile and role">
        <div className="flex items-center gap-4">
          <div className="w-14 h-14 rounded-full bg-gradient-to-br from-accent-blue to-accent-violet flex items-center justify-center text-xl font-bold text-white">
            {user?.displayName?.[0]?.toUpperCase()}
          </div>
          <div>
            <div className="text-lg font-semibold text-slate-100">{user?.displayName}</div>
            <div className="text-sm text-slate-500">{user?.email}</div>
            <div className="text-xs text-accent-violet mt-1 uppercase tracking-wider">{user?.role}</div>
          </div>
        </div>
      </Card>

      <Card title="API Configuration" subtitle="Server-side secrets — never exposed to the browser">
        <div className="space-y-3 text-sm">
          <div className="flex items-center gap-3 p-3 rounded-lg bg-navy-850 border border-navy-700">
            <KeyRound size={16} className="text-accent-cyan" />
            <div className="flex-1">
              <div className="text-slate-200">OpenAI API Key</div>
              <div className="text-xs text-slate-500">Set via <code className="text-accent-cyan">OPENAI_API_KEY</code> environment variable on the backend</div>
            </div>
            <span className="badge border border-emerald-500/30 bg-emerald-500/15 text-emerald-400">env-only</span>
          </div>
          <div className="flex items-center gap-3 p-3 rounded-lg bg-navy-850 border border-navy-700">
            <Server size={16} className="text-accent-cyan" />
            <div className="flex-1">
              <div className="text-slate-200">Default Model</div>
              <div className="text-xs text-slate-500">Configured via <code className="text-accent-cyan">OPENAI_DEFAULT_MODEL</code> (default: gpt-5.4-mini)</div>
            </div>
          </div>
          <div className="flex items-center gap-3 p-3 rounded-lg bg-navy-850 border border-navy-700">
            <User size={16} className="text-accent-cyan" />
            <div className="flex-1">
              <div className="text-slate-200">Data Isolation</div>
              <div className="text-xs text-slate-500">All prompts, datasets, documents & experiments are scoped to your account</div>
            </div>
          </div>
        </div>
      </Card>

      <Card title="Model Catalog" subtitle="Supported models with pricing (USD per 1M tokens)">
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="text-left text-xs text-slate-500 border-b border-navy-700">
                <th className="py-2 pr-4">Model</th><th className="py-2 pr-4">Input $/1M</th>
                <th className="py-2 pr-4">Output $/1M</th><th className="py-2 pr-4">Max Out</th>
                <th className="py-2 pr-4">JSON</th><th className="py-2">Status</th>
              </tr>
            </thead>
            <tbody>
              {models.map(m => (
                <tr key={m.id} className="border-b border-navy-800">
                  <td className="py-2 pr-4 text-slate-200">{m.displayName}<span className="text-slate-600 text-xs ml-2">{m.modelName}</span></td>
                  <td className="py-2 pr-4 text-slate-400">{m.inputCostPer1m?.toFixed(2) ?? '—'}</td>
                  <td className="py-2 pr-4 text-slate-400">{m.outputCostPer1m?.toFixed(2) ?? '—'}</td>
                  <td className="py-2 pr-4 text-slate-400">{m.maxOutputTokens?.toLocaleString() ?? '—'}</td>
                  <td className="py-2 pr-4">{m.supportsJson ? '✓' : '—'}</td>
                  <td className="py-2"><span className={`badge border ${m.enabled ? 'bg-emerald-500/15 text-emerald-400 border-emerald-500/30' : 'bg-slate-500/15 text-slate-400 border-slate-500/30'}`}>{m.enabled ? 'enabled' : 'disabled'}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className="text-xs text-slate-600 mt-3">Pricing is seeded from OpenAI list prices — verify current rates before production billing use.</p>
      </Card>

      <Card title="API Documentation">
        <p className="text-sm text-slate-400 mb-3">Interactive OpenAPI docs are served by the backend.</p>
        <a href="/swagger-ui/index.html" target="_blank" rel="noreferrer" className="btn-secondary">Open Swagger UI</a>
      </Card>
    </div>
  );
}
