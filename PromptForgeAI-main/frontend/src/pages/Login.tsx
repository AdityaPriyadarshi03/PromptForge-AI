import { FormEvent, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Hammer, LogIn, UserPlus } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import { ErrorBox } from '../components/ui';

export default function Login() {
  const { login, register } = useAuth();
  const navigate = useNavigate();
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      if (mode === 'login') await login(email, password);
      else await register(email, password, displayName);
      navigate('/');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Authentication failed');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="min-h-screen flex items-center justify-center bg-navy-950 p-4"
         style={{ backgroundImage: 'radial-gradient(ellipse at 30% 20%, rgba(59,130,246,0.08), transparent 50%), radial-gradient(ellipse at 70% 80%, rgba(139,92,246,0.08), transparent 50%)' }}>
      <div className="w-full max-w-md">
        <div className="text-center mb-8">
          <div className="inline-flex items-center justify-center w-14 h-14 rounded-2xl bg-gradient-to-br from-accent-blue to-accent-violet mb-4 shadow-lg shadow-blue-900/40">
            <Hammer className="text-white" size={26} />
          </div>
          <h1 className="text-2xl font-bold text-slate-100">PromptForge AI</h1>
          <p className="text-sm text-slate-500 mt-1">Enterprise LLMOps & Prompt Engineering Platform</p>
        </div>

        <div className="card p-6">
          <div className="flex gap-2 mb-6">
            <button onClick={() => setMode('login')}
              className={`flex-1 btn ${mode === 'login' ? 'btn-primary' : 'btn-secondary'}`}>
              <LogIn size={15} /> Sign In
            </button>
            <button onClick={() => setMode('register')}
              className={`flex-1 btn ${mode === 'register' ? 'btn-primary' : 'btn-secondary'}`}>
              <UserPlus size={15} /> Register
            </button>
          </div>

          {error && <div className="mb-4"><ErrorBox message={error} /></div>}

          <form onSubmit={submit} className="space-y-4">
            {mode === 'register' && (
              <div>
                <label className="label">Display Name</label>
                <input className="input" value={displayName} onChange={e => setDisplayName(e.target.value)} required />
              </div>
            )}
            <div>
              <label className="label">Email</label>
              <input className="input" type="email" value={email} onChange={e => setEmail(e.target.value)} required />
            </div>
            <div>
              <label className="label">Password</label>
              <input className="input" type="password" value={password} onChange={e => setPassword(e.target.value)}
                     minLength={mode === 'register' ? 8 : 1} required />
            </div>
            <button type="submit" className="btn-primary w-full" disabled={busy}>
              {busy ? 'Please wait…' : mode === 'login' ? 'Sign In' : 'Create Account'}
            </button>
          </form>
        </div>
        <p className="text-center text-xs text-slate-600 mt-6">
          Default admin: admin@promptforge.ai (seeded on first run)
        </p>
      </div>
    </div>
  );
}
