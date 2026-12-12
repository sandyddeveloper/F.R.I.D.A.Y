import React, { useState } from 'react';
import { ShieldCheck, Wifi, Globe, X, Loader2, KeyRound } from 'lucide-react';
import { pocketApi } from '../api';
import { SavedHost } from '../types';

interface Props {
  onClose: () => void;
  onPaired: (host: SavedHost) => void;
}

export const PairingModal: React.FC<Props> = ({ onClose, onPaired }) => {
  const [authMode, setAuthMode] = useState<'root' | 'code'>('root');
  const [label, setLabel] = useState('My Phone Server');
  const [endpoint, setEndpoint] = useState('192.168.68.107:8765');
  const [username, setUsername] = useState('root');
  const [password, setPassword] = useState('');
  const [step, setStep] = useState<'connect' | 'code'>('connect');
  const [requestId, setRequestId] = useState('');
  const [code, setCode] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function handleRootLogin(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const desktopName = (await window.pocketNodeDesktop?.getHostname()) || 'Desktop';
      const res = await pocketApi.rootLogin(endpoint, username.trim(), password, desktopName);
      onPaired({
        id: `host_${Date.now()}`,
        label: label.trim() || `${username}@GravityPro`,
        endpoint: endpoint.trim(),
        token: res.token,
        deviceName: res.deviceName,
        lastConnectedAt: Date.now()
      });
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Login failed');
    } finally {
      setBusy(false);
    }
  }

  async function handleRequestCode(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const health = await pocketApi.health(endpoint);
      const desktopName = (await window.pocketNodeDesktop?.getHostname()) || 'Desktop';
      const pair = await pocketApi.requestPair(endpoint, desktopName);
      setRequestId(pair.requestId);
      if (!label.trim() && health.deviceName) setLabel(health.deviceName);
      setStep('code');
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Unable to reach GravityPro server');
    } finally {
      setBusy(false);
    }
  }

  async function handleConfirm(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const res = await pocketApi.confirmPair(endpoint, requestId, code.trim());
      onPaired({
        id: `host_${Date.now()}`,
        label: label.trim() || 'GravityPro Server',
        endpoint: endpoint.trim(),
        token: res.token,
        deviceName: res.deviceName,
        lastConnectedAt: Date.now()
      });
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Invalid pairing code');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4">
      <div className="w-full max-w-md rounded-2xl border border-white/10 bg-[#0d1017] shadow-2xl overflow-hidden">
        <div className="flex items-center justify-between px-5 py-4 border-b border-white/8">
          <div className="flex items-center gap-2.5">
            <ShieldCheck className="w-5 h-5 text-emerald-400" />
            <h2 className="text-sm font-semibold tracking-wide text-zinc-100">
              Connect to Mobile Server
            </h2>
          </div>
          <button onClick={onClose} className="text-zinc-400 hover:text-zinc-200 p-1 rounded-lg hover:bg-white/5">
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Auth Mode Switcher */}
        <div className="px-5 pt-4">
          <div className="grid grid-cols-2 gap-1 p-1 rounded-xl bg-[#06070a] border border-white/8">
            <button
              type="button"
              onClick={() => { setAuthMode('root'); setError(''); }}
              className={`py-1.5 rounded-lg text-xs font-semibold transition ${
                authMode === 'root' ? 'bg-white/10 text-white' : 'text-zinc-500 hover:text-zinc-300'
              }`}
            >
              Root Credentials
            </button>
            <button
              type="button"
              onClick={() => { setAuthMode('code'); setStep('connect'); setError(''); }}
              className={`py-1.5 rounded-lg text-xs font-semibold transition ${
                authMode === 'code' ? 'bg-white/10 text-white' : 'text-zinc-500 hover:text-zinc-300'
              }`}
            >
              6-Digit Code
            </button>
          </div>
        </div>

        {authMode === 'root' ? (
          <form onSubmit={handleRootLogin} className="p-5 space-y-3.5">
            <div>
              <label className="block text-[11px] font-semibold uppercase tracking-wider text-zinc-400 mb-1">
                Host Alias
              </label>
              <input
                value={label}
                onChange={(e) => setLabel(e.target.value)}
                placeholder="My Phone Server"
                className="w-full rounded-xl bg-[#06070a] border border-white/10 px-3.5 py-2 text-sm text-zinc-100 outline-none focus:border-emerald-500/60"
              />
            </div>

            <div>
              <label className="block text-[11px] font-semibold uppercase tracking-wider text-zinc-400 mb-1">
                LAN IP or Remote Relay URL
              </label>
              <input
                value={endpoint}
                onChange={(e) => setEndpoint(e.target.value)}
                placeholder="192.168.68.107:8765 or https://server.yourdomain.com"
                required
                className="w-full rounded-xl bg-[#06070a] border border-white/10 px-3.5 py-2 text-sm font-mono text-zinc-100 outline-none focus:border-emerald-500/60"
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[11px] font-semibold uppercase tracking-wider text-zinc-400 mb-1">
                  Root Username
                </label>
                <input
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  required
                  className="w-full rounded-xl bg-[#06070a] border border-white/10 px-3 py-2 text-sm font-mono text-zinc-100 outline-none focus:border-emerald-500/60"
                />
              </div>
              <div>
                <label className="block text-[11px] font-semibold uppercase tracking-wider text-zinc-400 mb-1">
                  Root Password
                </label>
                <input
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="••••"
                  required
                  className="w-full rounded-xl bg-[#06070a] border border-white/10 px-3 py-2 text-sm font-mono text-zinc-100 outline-none focus:border-emerald-500/60"
                />
              </div>
            </div>

            <div className="flex items-center gap-4 text-[11px] text-zinc-500">
              <span className="inline-flex items-center gap-1"><Wifi className="w-3 h-3 text-emerald-400" /> Direct LAN</span>
              <span className="inline-flex items-center gap-1"><Globe className="w-3 h-3 text-cyan-400" /> Anywhere HTTPS/WSS</span>
            </div>

            {error && (
              <div className="rounded-xl border border-red-500/30 bg-red-500/10 px-3 py-2 text-xs text-red-300">
                {error}
              </div>
            )}

            <div className="flex justify-end gap-2 pt-1">
              <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl text-xs font-medium text-zinc-400 hover:bg-white/5">
                Cancel
              </button>
              <button
                type="submit"
                disabled={busy}
                className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-zinc-950 text-xs font-bold disabled:opacity-50"
              >
                {busy ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <KeyRound className="w-3.5 h-3.5" />}
                Authenticate &amp; Connect
              </button>
            </div>
          </form>
        ) : step === 'connect' ? (
          <form onSubmit={handleRequestCode} className="p-5 space-y-4">
            <div>
              <label className="block text-[11px] font-semibold uppercase tracking-wider text-zinc-400 mb-1.5">
                Host Alias
              </label>
              <input
                value={label}
                onChange={(e) => setLabel(e.target.value)}
                placeholder="e.g. Rack Phone 01"
                className="w-full rounded-xl bg-[#06070a] border border-white/10 px-3.5 py-2.5 text-sm text-zinc-100 outline-none focus:border-emerald-500/60"
              />
            </div>

            <div>
              <label className="block text-[11px] font-semibold uppercase tracking-wider text-zinc-400 mb-1.5">
                LAN IP or Remote Relay URL
              </label>
              <input
                value={endpoint}
                onChange={(e) => setEndpoint(e.target.value)}
                placeholder="192.168.1.50:8765 or https://server.yourdomain.com"
                required
                className="w-full rounded-xl bg-[#06070a] border border-white/10 px-3.5 py-2.5 text-sm font-mono text-zinc-100 outline-none focus:border-emerald-500/60"
              />
            </div>

            {error && (
              <div className="rounded-xl border border-red-500/30 bg-red-500/10 px-3 py-2 text-xs text-red-300">
                {error}
              </div>
            )}

            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={onClose} className="px-4 py-2 rounded-xl text-xs font-medium text-zinc-400 hover:bg-white/5">
                Cancel
              </button>
              <button
                type="submit"
                disabled={busy}
                className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-zinc-950 text-xs font-bold disabled:opacity-50"
              >
                {busy && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                Request Pairing Code
              </button>
            </div>
          </form>
        ) : (
          <form onSubmit={handleConfirm} className="p-5 space-y-4">
            <p className="text-xs text-zinc-400 leading-relaxed">
              Check your phone screen running <span className="text-zinc-200 font-semibold">GravityPro</span>. Enter the 6-digit pairing code shown in the banner:
            </p>
            <input
              value={code}
              onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
              placeholder="000000"
              autoFocus
              maxLength={6}
              className="w-full text-center tracking-[0.45em] font-mono text-2xl font-bold rounded-xl bg-[#06070a] border border-white/15 py-3 text-white outline-none focus:border-emerald-500"
            />
            {error && (
              <div className="rounded-xl border border-red-500/30 bg-red-500/10 px-3 py-2 text-xs text-red-300">
                {error}
              </div>
            )}
            <div className="flex justify-between items-center pt-2">
              <button
                type="button"
                onClick={() => setStep('connect')}
                className="px-3 py-2 rounded-xl text-xs text-zinc-400 hover:bg-white/5"
              >
                Back
              </button>
              <button
                type="submit"
                disabled={busy || code.length !== 6}
                className="inline-flex items-center gap-2 px-5 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-zinc-950 text-xs font-bold disabled:opacity-50"
              >
                {busy && <Loader2 className="w-3.5 h-3.5 animate-spin" />}
                Verify &amp; Connect
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
};
