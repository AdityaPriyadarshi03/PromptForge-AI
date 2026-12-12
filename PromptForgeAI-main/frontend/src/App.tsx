import { ReactElement } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './auth/AuthContext';
import Layout from './components/Layout';
import Login from './pages/Login';
import Overview from './pages/Overview';
import PromptStudio from './pages/PromptStudio';
import Playground from './pages/Playground';
import Evaluations from './pages/Evaluations';
import Datasets from './pages/Datasets';
import RagLab from './pages/RagLab';
import Agents from './pages/Agents';
import Guardrails from './pages/Guardrails';
import Observability from './pages/Observability';
import Experiments from './pages/Experiments';
import Settings from './pages/Settings';
import { Loading } from './components/ui';

function Protected({ children }: { children: ReactElement }) {
  const { user, loading } = useAuth();
  if (loading) return <div className="h-screen flex items-center justify-center"><Loading label="Authenticating…" /></div>;
  if (!user) return <Navigate to="/login" replace />;
  return children;
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route element={<Protected><Layout /></Protected>}>
            <Route path="/" element={<Overview />} />
            <Route path="/prompts" element={<PromptStudio />} />
            <Route path="/playground" element={<Playground />} />
            <Route path="/evaluations" element={<Evaluations />} />
            <Route path="/datasets" element={<Datasets />} />
            <Route path="/rag" element={<RagLab />} />
            <Route path="/agents" element={<Agents />} />
            <Route path="/guardrails" element={<Guardrails />} />
            <Route path="/observability" element={<Observability />} />
            <Route path="/experiments" element={<Experiments />} />
            <Route path="/settings" element={<Settings />} />
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
