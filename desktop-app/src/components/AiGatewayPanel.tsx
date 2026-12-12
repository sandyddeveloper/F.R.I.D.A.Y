import React, { useEffect, useState } from 'react';
import { Sparkles, KeyRound, Play, Copy, Trash2, Plus, RefreshCw, Check } from 'lucide-react';
import { normalizeBaseUrl } from '../api';
import { SavedHost } from '../types';

interface Props {
  host: SavedHost;
}

interface AiKey {
  id: string;
  name: string;
  key: string;
  key_masked: string;
  is_active: boolean;
  total_requests: number;
  total_tokens: number;
}

interface AiMetrics {
  ollama_online: boolean;
  active_model: string;
  models: string[];
  active_keys: number;
  total_keys: number;
  total_requests: number;
  prompt_tokens: number;
  completion_tokens: number;
  total_tokens: number;
  avg_response_ms: number;
  avg_ttft_ms?: number;
  avg_tok_per_sec: number;
  speed_profile?: string;
  accuracy_pct: number;
  pull_state?: {
    active: boolean;
    model: string;
    status: string;
    percent: number;
    completed_mb: number;
    total_mb: number;
    error: string;
  };
}

interface RuntimeStatus {
  status: string;
  stage: string;
  aiFolder: string;
  ollamaRunning: boolean;
  gatewayRunning: boolean;
}

export const AiGatewayPanel: React.FC<Props> = ({ host }) => {
  const [runtime, setRuntime] = useState<RuntimeStatus | null>(null);
  const [metrics, setMetrics] = useState<AiMetrics | null>(null);
  const [keys, setKeys] = useState<AiKey[]>([]);
  const [newKeyName, setNewKeyName] = useState('');
  const [modelInput, setModelInput] = useState('qwen2.5:1.5b');
  const [copiedId, setCopiedId] = useState('');
  const [benching, setBenching] = useState(false);
  const [pulling, setPulling] = useState('');

  const serverBase = normalizeBaseUrl(host.endpoint);
  const gwBase = (() => {
    try {
      const u = new URL(serverBase);
      return `${u.protocol}//${u.hostname}:8000`;
    } catch {
      return serverBase;
    }
  })();

  const loadAll = async () => {
    try {
      const rRes = await fetch(`${serverBase}/api/ai/runtime`, {
        headers: { 'X-Server-Token': host.token }
      });
      if (rRes.ok) setRuntime(await rRes.json());
    } catch {
      // ignore
    }
    try {
      const [mRes, kRes] = await Promise.all([
        fetch(`${gwBase}/api/metrics`),
        fetch(`${gwBase}/api/keys`)
      ]);
      if (mRes.ok) {
        const m = await mRes.json();
        setMetrics(m);
        if (m.active_model) setModelInput((prev) => prev || m.active_model);
      }
      if (kRes.ok) {
        const k = await kRes.json();
        setKeys(k.keys || []);
      }
    } catch {
      // Gateway may still be bootstrapping
    }
  };

  useEffect(() => {
    loadAll();
    const t = setInterval(loadAll, 3000);
    return () => clearInterval(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [host.id]);

  const startPhoneAi = async () => {
    await fetch(`${serverBase}/api/ai/start`, {
      method: 'POST',
      headers: { 'X-Server-Token': host.token }
    });
    loadAll();
  };

  const createKey = async (e: React.FormEvent) => {
    e.preventDefault();
    const name = newKeyName.trim() || 'App Key';
    await fetch(`${gwBase}/api/keys`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name })
    });
    setNewKeyName('');
    loadAll();
  };

  const toggleKey = async (k: AiKey) => {
    await fetch(`${gwBase}/api/keys/${k.id}`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ is_active: !k.is_active })
    });
    loadAll();
  };

  const deleteKey = async (id: string) => {
    await fetch(`${gwBase}/api/keys/${id}`, { method: 'DELETE' });
    loadAll();
  };

  const pullModel = async (overrideModel?: string) => {
    const target = (overrideModel || modelInput).trim();
    if (!target || pulling) return;
    setModelInput(target);
    setPulling(target);
    try {
      await fetch(`${gwBase}/api/models/pull`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ model: target })
      });
      await loadAll();
    } finally {
      setPulling('');
    }
  };

  const useModel = async (m: string) => {
    setModelInput(m);
    await fetch(`${gwBase}/api/config`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ active_model: m })
    });
    loadAll();
  };

  const setProfile = async (speed_profile: string) => {
    await fetch(`${gwBase}/api/config`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ speed_profile })
    });
    loadAll();
  };

  const runBench = async () => {
    setBenching(true);
    try {
      await fetch(`${gwBase}/api/benchmark/run`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ model: modelInput.trim() })
      });
      await loadAll();
    } finally {
      setBenching(false);
    }
  };

  const copyText = (id: string, val: string) => {
    navigator.clipboard.writeText(val);
    setCopiedId(id);
    setTimeout(() => setCopiedId(''), 1500);
  };

  return (
    <div className="flex-1 overflow-y-auto p-5 space-y-5 bg-[#06070a]">
      {/* Runtime & Base URL Card */}
      <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-5 space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <Sparkles className="w-4 h-4 text-emerald-400" />
            <h2 className="text-xs font-bold uppercase tracking-widest text-zinc-200">
              On-Phone F.I.R.D.A.Y AI Server &amp; Ollama
            </h2>
          </div>
          <div className="flex items-center gap-2">
            <button onClick={loadAll} className="p-1.5 rounded-lg hover:bg-white/5 text-zinc-400">
              <RefreshCw className="w-3.5 h-3.5" />
            </button>
            <button
              onClick={startPhoneAi}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-zinc-950 text-xs font-bold"
            >
              <Play className="w-3.5 h-3.5" /> Start / Setup on Phone
            </button>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <span
            className={`px-2.5 py-1 rounded-full text-[11px] font-bold ${
              metrics?.ollama_online
                ? 'bg-emerald-500/15 text-emerald-400 border border-emerald-500/30'
                : 'bg-red-500/15 text-red-400 border border-red-500/30'
            }`}
          >
            OLLAMA: {metrics?.ollama_online ? 'ONLINE' : 'OFFLINE'}
          </span>
          <span
            className={`px-2.5 py-1 rounded-full text-[11px] font-bold ${
              metrics
                ? 'bg-emerald-500/15 text-emerald-400 border border-emerald-500/30'
                : 'bg-red-500/15 text-red-400 border border-red-500/30'
            }`}
          >
            GATEWAY: {metrics ? 'ONLINE' : 'OFFLINE'}
          </span>
          <span
            className={`px-2.5 py-1 rounded-full text-[11px] font-bold ${
              metrics?.models?.some((m) => m === metrics.active_model || m.startsWith(`${metrics.active_model}:`))
                ? 'bg-cyan-500/15 text-cyan-300 border border-cyan-500/30'
                : 'bg-amber-500/15 text-amber-300 border border-amber-500/30'
            }`}
          >
            ACTIVE: {metrics?.active_model || modelInput} (
            {metrics?.models?.some((m) => m === metrics.active_model || m.startsWith(`${metrics.active_model}:`))
              ? 'INSTALLED'
              : 'NOT PULLED'}
            )
          </span>
        </div>

        <div className="text-xs text-zinc-400 font-mono">
          Status: <span className="text-zinc-100">{runtime?.stage || 'Checking phone runtime...'}</span>
        </div>
        {metrics?.pull_state?.active && (
          <div className="rounded-xl border border-indigo-500/35 bg-indigo-500/10 px-3 py-2 text-xs font-mono text-indigo-200">
            Pulling {metrics.pull_state.model}: {metrics.pull_state.percent}% ({metrics.pull_state.completed_mb} / {metrics.pull_state.total_mb} MB) — {metrics.pull_state.status}
          </div>
        )}
        {metrics?.pull_state?.status === 'error' && metrics.pull_state.error && (
          <div className="rounded-xl border border-red-500/35 bg-red-500/10 px-3 py-2 text-xs font-mono text-red-300">
            Pull error: {metrics.pull_state.error}
          </div>
        )}
        <div className="flex flex-wrap items-center gap-3 text-xs font-mono">
          <span className="px-2.5 py-1 rounded-lg bg-[#06070a] border border-white/10 text-cyan-300">
            OpenAI Base URL: {gwBase}/v1
          </span>
          <button
            onClick={() => copyText('url', `${gwBase}/v1`)}
            className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-white/5 hover:bg-white/10 text-zinc-200"
          >
            {copiedId === 'url' ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3" />}
            Copy Base URL
          </button>
        </div>

        <div className="flex items-center gap-2 pt-1">
          <input
            value={modelInput}
            onChange={(e) => setModelInput(e.target.value)}
            placeholder="qwen2.5:7b or llama3.1:8b"
            className="flex-1 max-w-sm rounded-xl bg-[#06070a] border border-white/10 px-3 py-2 text-xs font-mono text-white outline-none"
          />
          <button
            onClick={() => pullModel()}
            disabled={Boolean(pulling)}
            className="px-3.5 py-2 rounded-xl bg-indigo-500 hover:bg-indigo-400 text-white text-xs font-bold disabled:opacity-50"
          >
            {pulling ? `Pulling ${pulling}...` : 'Pull & Attach Model'}
          </button>
          <button
            onClick={runBench}
            disabled={benching}
            className="px-3.5 py-2 rounded-xl bg-cyan-500/15 hover:bg-cyan-500/25 border border-cyan-500/35 text-cyan-300 text-xs font-bold disabled:opacity-50"
          >
            {benching ? 'Benchmarking...' : 'Run Benchmark'}
          </button>
        </div>

        {/* Speed Profile Selector */}
        <div className="flex flex-wrap items-center gap-2 pt-1">
          <span className="text-[10px] font-bold uppercase tracking-wider text-zinc-500 mr-1">Speed Profile:</span>
          {(['turbo', 'balanced', 'quality'] as const).map((p) => {
            const active = (metrics?.speed_profile || 'balanced') === p;
            return (
              <button
                key={p}
                onClick={() => setProfile(p)}
                className={`px-2.5 py-1 rounded-lg text-[11px] font-bold uppercase border transition ${
                  active
                    ? 'bg-emerald-500/15 border-emerald-500/40 text-emerald-300'
                    : 'bg-[#06070a] border-white/10 text-zinc-400 hover:text-zinc-200'
                }`}
              >
                {p}
              </button>
            );
          })}
        </div>

        {/* Installed Models List / Quick Pull */}
        <div className="pt-2 border-t border-white/8">
          <div className="text-[10px] font-bold uppercase tracking-wider text-zinc-500 mb-2">
            Installed Models on Phone ({metrics?.models?.length || 0})
          </div>
          {metrics?.models && metrics.models.length > 0 ? (
            <div className="flex flex-wrap gap-2">
              {metrics.models.map((m) => (
                <button
                  key={m}
                  onClick={() => useModel(m)}
                  className={`px-3 py-1 rounded-lg text-xs font-mono border transition ${
                    m === metrics.active_model
                      ? 'bg-emerald-500/15 border-emerald-500/40 text-emerald-300 font-bold'
                      : 'bg-[#06070a] border-white/10 text-zinc-300 hover:border-white/25'
                  }`}
                >
                  {m === metrics.active_model ? `● ${m} (ACTIVE)` : `Use ${m}`}
                </button>
              ))}
            </div>
          ) : (
            <div className="flex flex-wrap items-center gap-2 text-xs">
              <span className="text-amber-300">No model installed yet. Quick pull:</span>
              {['qwen2.5:0.5b', 'qwen2.5:1.5b', 'qwen2.5:3b'].map((preset) => (
                <button
                  key={preset}
                  onClick={() => pullModel(preset)}
                  disabled={Boolean(pulling)}
                  className="px-2.5 py-1 rounded-lg bg-white/5 hover:bg-white/10 border border-white/10 font-mono text-indigo-300 disabled:opacity-50"
                >
                  + {preset}
                </button>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Metrics Summary */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3.5">
        <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-4">
          <div className="text-[10px] font-bold uppercase tracking-wider text-zinc-400">Accuracy</div>
          <div className="mt-1.5 text-2xl font-mono font-bold text-emerald-400">
            {metrics ? `${metrics.accuracy_pct}%` : '—'}
          </div>
          <div className="text-[11px] font-mono text-zinc-500">{metrics ? `${metrics.avg_tok_per_sec} tok/s` : 'waiting'}</div>
        </div>
        <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-4">
          <div className="text-[10px] font-bold uppercase tracking-wider text-zinc-400">Avg Response</div>
          <div className="mt-1.5 text-2xl font-mono font-bold text-cyan-400">
            {metrics ? `${Math.round(metrics.avg_response_ms)} ms` : '—'}
          </div>
          <div className="text-[11px] font-mono text-zinc-500">
            {metrics ? `TTFT ${Math.round(metrics.avg_ttft_ms || 0)}ms • ${metrics.total_requests} reqs` : ''}
          </div>
        </div>
        <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-4">
          <div className="text-[10px] font-bold uppercase tracking-wider text-zinc-400">Total Tokens</div>
          <div className="mt-1.5 text-2xl font-mono font-bold text-indigo-400">
            {metrics ? metrics.total_tokens : 0}
          </div>
          <div className="text-[11px] font-mono text-zinc-500">
            {metrics ? `P:${metrics.prompt_tokens} C:${metrics.completion_tokens}` : ''}
          </div>
        </div>
        <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-4">
          <div className="text-[10px] font-bold uppercase tracking-wider text-zinc-400">F.I.R.D.A.Y Keys</div>
          <div className="mt-1.5 text-2xl font-mono font-bold text-white">
            {metrics ? `${metrics.active_keys} / ${metrics.total_keys}` : '0 / 0'}
          </div>
          <div className="text-[11px] font-mono text-zinc-500">Active / Total</div>
        </div>
      </div>

      {/* Keys Vault */}
      <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-5 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <KeyRound className="w-4 h-4 text-emerald-400" />
            <h3 className="text-xs font-bold uppercase tracking-widest text-zinc-300">
              Unlimited F.I.R.D.A.Y- API Keys
            </h3>
          </div>
        </div>

        <form onSubmit={createKey} className="flex gap-2">
          <input
            value={newKeyName}
            onChange={(e) => setNewKeyName(e.target.value)}
            placeholder="Key label (e.g. My GenAI App, Cursor, Bot)"
            className="flex-1 rounded-xl bg-[#06070a] border border-white/10 px-3.5 py-2 text-xs text-white outline-none"
          />
          <button
            type="submit"
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-zinc-950 text-xs font-bold"
          >
            <Plus className="w-3.5 h-3.5" /> Generate Key
          </button>
        </form>

        <div className="space-y-2">
          {keys.map((k) => (
            <div
              key={k.id}
              className="flex flex-wrap items-center justify-between gap-3 p-3 rounded-xl border border-white/8 bg-[#06070a]"
            >
              <div>
                <div className="flex items-center gap-2">
                  <span className="text-xs font-bold text-white">{k.name}</span>
                  <span
                    className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                      k.is_active ? 'bg-emerald-500/15 text-emerald-400' : 'bg-zinc-800 text-zinc-400'
                    }`}
                  >
                    {k.is_active ? 'ACTIVE' : 'PAUSED'}
                  </span>
                </div>
                <div className="text-[11px] font-mono text-indigo-300 mt-0.5">{k.key_masked}</div>
                <div className="text-[11px] font-mono text-zinc-500">
                  {k.total_requests} reqs • {k.total_tokens} tokens
                </div>
              </div>
              <div className="flex items-center gap-1.5">
                <button
                  onClick={() => copyText(k.id, k.key)}
                  className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-white/5 hover:bg-white/10 text-xs text-zinc-200"
                >
                  {copiedId === k.id ? <Check className="w-3 h-3 text-emerald-400" /> : <Copy className="w-3 h-3" />}
                  Copy
                </button>
                <button
                  onClick={() => toggleKey(k)}
                  className="px-2.5 py-1.5 rounded-lg bg-white/5 hover:bg-white/10 text-xs text-zinc-300"
                >
                  {k.is_active ? 'Pause' : 'Activate'}
                </button>
                <button
                  onClick={() => deleteKey(k.id)}
                  className="p-1.5 rounded-lg hover:bg-red-500/15 text-red-400"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
