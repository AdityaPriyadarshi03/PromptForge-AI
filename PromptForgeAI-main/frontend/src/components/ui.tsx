import { ReactNode } from 'react';

export function Card({ title, subtitle, actions, children, className = '' }: {
  title?: string; subtitle?: string; actions?: ReactNode; children: ReactNode; className?: string;
}) {
  return (
    <div className={`card p-5 ${className}`}>
      {(title || actions) && (
        <div className="flex items-start justify-between mb-4">
          <div>
            {title && <h3 className="text-sm font-semibold text-slate-100">{title}</h3>}
            {subtitle && <p className="text-xs text-slate-500 mt-0.5">{subtitle}</p>}
          </div>
          {actions}
        </div>
      )}
      {children}
    </div>
  );
}

export function StatCard({ label, value, sub, icon }: {
  label: string; value: string | number; sub?: string; icon?: ReactNode;
}) {
  return (
    <div className="card p-5">
      <div className="flex items-start justify-between">
        <div>
          <div className="text-xs text-slate-500 uppercase tracking-wider">{label}</div>
          <div className="text-2xl font-bold text-slate-100 mt-1.5">{value}</div>
          {sub && <div className="text-xs text-slate-500 mt-1">{sub}</div>}
        </div>
        {icon && <div className="text-accent-blue opacity-80">{icon}</div>}
      </div>
    </div>
  );
}

export function EmptyState({ title, hint, action }: { title: string; hint?: string; action?: ReactNode }) {
  return (
    <div className="flex flex-col items-center justify-center py-12 text-center">
      <div className="w-12 h-12 rounded-xl bg-navy-800 flex items-center justify-center mb-3">
        <span className="text-2xl">◇</span>
      </div>
      <div className="text-sm font-medium text-slate-300">{title}</div>
      {hint && <div className="text-xs text-slate-500 mt-1 max-w-sm">{hint}</div>}
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function StatusBadge({ status }: { status: string }) {
  const map: Record<string, string> = {
    SUCCESS: 'bg-emerald-500/15 text-emerald-400 border-emerald-500/30',
    COMPLETED: 'bg-emerald-500/15 text-emerald-400 border-emerald-500/30',
    READY: 'bg-emerald-500/15 text-emerald-400 border-emerald-500/30',
    FAILED: 'bg-red-500/15 text-red-400 border-red-500/30',
    BLOCKED: 'bg-red-500/15 text-red-400 border-red-500/30',
    RUNNING: 'bg-blue-500/15 text-blue-400 border-blue-500/30',
    PENDING: 'bg-amber-500/15 text-amber-400 border-amber-500/30',
    WAITING_APPROVAL: 'bg-amber-500/15 text-amber-400 border-amber-500/30',
    DRAFT: 'bg-slate-500/15 text-slate-400 border-slate-500/30',
    WARN: 'bg-amber-500/15 text-amber-400 border-amber-500/30',
    ALLOW: 'bg-emerald-500/15 text-emerald-400 border-emerald-500/30',
    BLOCK: 'bg-red-500/15 text-red-400 border-red-500/30',
    PROCESSING: 'bg-blue-500/15 text-blue-400 border-blue-500/30',
    UPLOADED: 'bg-slate-500/15 text-slate-400 border-slate-500/30',
  };
  return <span className={`badge border ${map[status] || 'bg-slate-500/15 text-slate-400 border-slate-500/30'}`}>{status}</span>;
}

export function Loading({ label = 'Loading…' }: { label?: string }) {
  return (
    <div className="flex items-center justify-center py-12 text-slate-500 text-sm">
      <div className="w-5 h-5 border-2 border-accent-blue border-t-transparent rounded-full animate-spin mr-3" />
      {label}
    </div>
  );
}

export function ErrorBox({ message }: { message: string }) {
  return (
    <div className="bg-red-950/40 border border-red-800/50 text-red-300 text-sm rounded-lg px-4 py-3">
      {message}
    </div>
  );
}
