import { useCallback, useEffect, useRef, useState } from 'react';
import { api, Chunk, DocumentInfo, Paginated, RagQueryResponse } from '../api/client';
import { Card, EmptyState, ErrorBox, Loading, StatusBadge } from '../components/ui';
import { BookOpen, FileText, Trash2, Upload } from 'lucide-react';

export default function RagLab() {
  const [documents, setDocuments] = useState<DocumentInfo[]>([]);
  const [chunks, setChunks] = useState<Chunk[]>([]);
  const [viewDoc, setViewDoc] = useState<DocumentInfo | null>(null);
  const [question, setQuestion] = useState('');
  const [topK, setTopK] = useState('5');
  const [answer, setAnswer] = useState<RagQueryResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState('');
  const fileRef = useRef<HTMLInputElement>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const res = await api.get<Paginated<DocumentInfo>>('/rag/documents?page=0&size=50');
      setDocuments(res.content);
    } catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
    finally { setLoading(false); }
  }, []);

  useEffect(() => { load(); }, [load]);

  async function upload(file: File) {
    setUploading(true); setError('');
    try {
      const fd = new FormData();
      fd.append('file', file);
      await api.post('/rag/documents', fd);
      await load();
    } catch (e) { setError(e instanceof Error ? e.message : 'Upload failed'); }
    finally { setUploading(false); if (fileRef.current) fileRef.current.value = ''; }
  }

  async function viewChunks(d: DocumentInfo) {
    setViewDoc(d);
    try { setChunks(await api.get<Chunk[]>(`/rag/documents/${d.id}/chunks`)); }
    catch (e) { setError(e instanceof Error ? e.message : 'Failed'); }
  }

  async function deleteDoc(d: DocumentInfo) {
    if (!confirm(`Delete "${d.filename}" and its ${d.chunkCount} chunks?`)) return;
    await api.delete(`/rag/documents/${d.id}`);
    if (viewDoc?.id === d.id) { setViewDoc(null); setChunks([]); }
    await load();
  }

  async function ask() {
    if (!question.trim()) return;
    setBusy(true); setError(''); setAnswer(null);
    try {
      setAnswer(await api.post<RagQueryResponse>('/rag/query', {
        question, topK: parseInt(topK) || 5,
      }));
    } catch (e) { setError(e instanceof Error ? e.message : 'Query failed'); }
    finally { setBusy(false); }
  }

  return (
    <div className="space-y-5">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-bold text-slate-100">RAG Lab</h1>
          <p className="text-sm text-slate-500">Retrieval-Augmented Generation — documents, embeddings & grounded QA</p>
        </div>
        <div>
          <input ref={fileRef} type="file" accept=".pdf,.txt,.md" className="hidden"
            onChange={e => e.target.files?.[0] && upload(e.target.files[0])} />
          <button className="btn-primary" onClick={() => fileRef.current?.click()} disabled={uploading}>
            <Upload size={15} /> {uploading ? 'Processing…' : 'Upload PDF/TXT'}
          </button>
        </div>
      </div>
      {error && <ErrorBox message={error} />}

      <div className="grid grid-cols-1 xl:grid-cols-[380px_1fr] gap-5">
        <Card title="Knowledge Base" subtitle="PDF & TXT documents chunked + embedded">
          {loading ? <Loading /> : documents.length === 0 ? (
            <EmptyState title="No documents" hint="Upload a PDF or TXT file to build your retrieval corpus. Max 10MB." />
          ) : (
            <div className="space-y-1.5 max-h-[60vh] overflow-y-auto">
              {documents.map(d => (
                <div key={d.id}
                  className={`p-3 rounded-lg cursor-pointer transition-colors ${viewDoc?.id === d.id ? 'bg-accent-blue/15 border border-accent-blue/40' : 'bg-navy-850 hover:bg-navy-800 border border-transparent'}`}
                  onClick={() => viewChunks(d)}>
                  <div className="flex items-center justify-between">
                    <span className="text-sm text-slate-200 truncate flex items-center gap-2">
                      <FileText size={14} className="text-accent-cyan shrink-0" />{d.filename}
                    </span>
                    <button className="btn-ghost !p-1 text-red-400" onClick={e => { e.stopPropagation(); deleteDoc(d); }}>
                      <Trash2 size={13} />
                    </button>
                  </div>
                  <div className="flex items-center gap-2 mt-1.5">
                    <StatusBadge status={d.status} />
                    <span className="text-xs text-slate-500">{d.chunkCount} chunks · {(d.sizeBytes / 1024).toFixed(0)}KB</span>
                  </div>
                  {d.error && <div className="text-xs text-red-400 mt-1">{d.error}</div>}
                </div>
              ))}
            </div>
          )}
        </Card>

        <div className="space-y-5">
          <Card title="Ask Your Documents" subtitle="Semantic search (pgvector) + grounded generation with citations">
            <div className="flex gap-3">
              <input className="input flex-1" placeholder="Ask a question about your documents…" value={question}
                onChange={e => setQuestion(e.target.value)} onKeyDown={e => e.key === 'Enter' && ask()} />
              <select className="input !w-24" value={topK} onChange={e => setTopK(e.target.value)}>
                {[3, 5, 8, 10].map(k => <option key={k} value={k}>top-{k}</option>)}
              </select>
              <button className="btn-primary" onClick={ask} disabled={busy || !question.trim()}>
                {busy ? '…' : <BookOpen size={15} />}
              </button>
            </div>

            {answer && (
              <div className="mt-5 space-y-4">
                <div className="p-4 rounded-lg bg-navy-850 border border-navy-700">
                  <div className="text-xs text-slate-500 mb-2">Answer {answer.latencyMs ? `· ${answer.latencyMs}ms` : ''} · status {answer.status}</div>
                  <div className="text-sm text-slate-200 whitespace-pre-wrap">{answer.answer}</div>
                </div>

                {answer.context.length > 0 && (
                  <div>
                    <div className="label">Retrieved Context</div>
                    <div className="space-y-2">
                      {answer.context.map(c => (
                        <div key={c.chunkId} className="p-3 rounded-lg bg-navy-850 border border-navy-700">
                          <div className="flex justify-between text-xs text-slate-500 mb-1">
                            <span>[{c.filename} · chunk {c.chunkIndex}]</span>
                            <span className="text-accent-cyan">similarity {c.similarity.toFixed(3)}</span>
                          </div>
                          <div className="text-xs text-slate-400 line-clamp-3">{c.content}</div>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            )}
          </Card>

          {viewDoc && (
            <Card title={`Chunks — ${viewDoc.filename}`} subtitle={`${chunks.length} chunks`}>
              {chunks.length === 0 ? <Loading /> : (
                <div className="space-y-2 max-h-[40vh] overflow-y-auto">
                  {chunks.map(c => (
                    <div key={c.id} className="p-2.5 rounded-lg bg-navy-850 border border-navy-700">
                      <div className="text-[10px] text-slate-600 mb-1">chunk {c.chunkIndex} · ~{c.tokenCount} tokens</div>
                      <div className="text-xs text-slate-400 line-clamp-3">{c.content}</div>
                    </div>
                  ))}
                </div>
              )}
            </Card>
          )}
        </div>
      </div>
    </div>
  );
}
