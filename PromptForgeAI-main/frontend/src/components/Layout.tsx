import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard, TerminalSquare, FlaskConical, ClipboardCheck, Database,
  BookOpen, Bot, ShieldCheck, Activity, Beaker, Settings, Hammer, LogOut,
} from 'lucide-react';
import { useAuth } from '../auth/AuthContext';

const NAV = [
  { to: '/', icon: LayoutDashboard, label: 'Overview', end: true },
  { to: '/prompts', icon: TerminalSquare, label: 'Prompt Studio' },
  { to: '/playground', icon: FlaskConical, label: 'Model Playground' },
  { to: '/evaluations', icon: ClipboardCheck, label: 'Evaluations' },
  { to: '/datasets', icon: Database, label: 'Datasets' },
  { to: '/rag', icon: BookOpen, label: 'RAG Lab' },
  { to: '/agents', icon: Bot, label: 'AI Agents' },
  { to: '/guardrails', icon: ShieldCheck, label: 'Guardrails' },
  { to: '/observability', icon: Activity, label: 'Observability' },
  { to: '/experiments', icon: Beaker, label: 'Experiments' },
  { to: '/settings', icon: Settings, label: 'Settings' },
];

const navClass = ({ isActive }: { isActive: boolean }) =>
  `flex items-center gap-3 px-3 py-2 rounded-lg text-sm transition-colors ${
    isActive
      ? 'bg-gradient-to-r from-accent-blue/20 to-accent-violet/10 text-accent-blue border border-accent-blue/30'
      : 'text-slate-400 hover:text-slate-200 hover:bg-navy-800'
  }`;

export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  return (
    <div className="flex h-screen overflow-hidden">
      {/* Sidebar */}
      <aside className="w-60 shrink-0 bg-navy-900 border-r border-navy-700 flex flex-col">
        <div className="flex items-center gap-2.5 px-5 h-16 border-b border-navy-700">
          <div className="w-8 h-8 rounded-lg bg-gradient-to-br from-accent-blue to-accent-violet flex items-center justify-center">
            <Hammer className="w-4.5 h-4.5 text-white" size={18} />
          </div>
          <div>
            <div className="font-semibold text-slate-100 leading-tight">PromptForge</div>
            <div className="text-[10px] text-slate-500 uppercase tracking-widest">AI · LLMOps</div>
          </div>
        </div>
        <nav className="flex-1 overflow-y-auto py-3 px-3 space-y-0.5">
          {NAV.map(({ to, icon: Icon, label, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              className={navClass}
            >
              <Icon size={17} />
              {label}
            </NavLink>
          ))}
        </nav>
        <div className="p-3 border-t border-navy-700">
          <div className="flex items-center gap-2.5 px-2 py-1.5">
            <div className="w-8 h-8 rounded-full bg-navy-600 flex items-center justify-center text-xs font-semibold text-slate-300">
              {user?.displayName?.[0]?.toUpperCase() || 'U'}
            </div>
            <div className="flex-1 min-w-0">
              <div className="text-sm text-slate-200 truncate">{user?.displayName}</div>
              <div className="text-[11px] text-slate-500 truncate">{user?.email}</div>
            </div>
            <button onClick={logout} className="text-slate-500 hover:text-red-400 transition-colors" title="Sign out">
              <LogOut size={16} />
            </button>
          </div>
        </div>
      </aside>

      {/* Main */}
      <main className="flex-1 overflow-y-auto">
        <div className="max-w-[1400px] mx-auto p-6 animate-fade-in">
          <Outlet />
        </div>
      </main>
    </div>
  );
}
