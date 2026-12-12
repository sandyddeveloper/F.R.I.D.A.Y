import React, { useEffect, useState } from 'react';
import {
  Server,
  Terminal as TerminalIcon,
  FolderOpen,
  Sliders,
  Plus,
  Trash2,
  X,
  ShieldCheck,
  Minus,
  Square,
  Rocket,
  Sparkles
} from 'lucide-react';
import { pocketApi } from './api';
import { SavedHost, ServerState, TerminalTab } from './types';
import { PairingModal } from './components/PairingModal';
import { TerminalPane } from './components/TerminalPane';
import { FileExplorer } from './components/FileExplorer';
import { ServerControlPanel } from './components/ServerControlPanel';
import { DeployPanel } from './components/DeployPanel';
import { AiGatewayPanel } from './components/AiGatewayPanel';

type ViewMode = 'terminal' | 'files' | 'deploy' | 'ai' | 'appliance';

export function App() {
  const [hosts, setHosts] = useState<SavedHost[]>([]);
  const [activeHostId, setActiveHostId] = useState<string>('');
  const [viewMode, setViewMode] = useState<ViewMode>('terminal');
  const [tabs, setTabs] = useState<TerminalTab[]>([]);
  const [activeTabId, setActiveTabId] = useState<string>('');
  const [showPairing, setShowPairing] = useState(false);
  const [serverState, setServerState] = useState<ServerState | null>(null);

  useEffect(() => {
    (async () => {
      const saved = (await window.pocketNodeDesktop?.listHosts()) || [];
      setHosts(saved);
      if (saved.length > 0) {
        selectHost(saved[0]);
      }
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const persistHosts = async (next: SavedHost[]) => {
    setHosts(next);
    await window.pocketNodeDesktop?.saveHosts(next);
  };

  const selectHost = (host: SavedHost) => {
    setActiveHostId(host.id);
    setServerState(null);
    const existing = tabs.filter((t) => t.hostId === host.id);
    if (existing.length === 0) {
      const tabId = `tab_${Date.now()}`;
      const newTab: TerminalTab = { id: tabId, title: `${host.label} #1`, hostId: host.id };
      setTabs((prev) => [...prev, newTab]);
      setActiveTabId(tabId);
    } else {
      setActiveTabId(existing[0].id);
    }
  };

  const activeHost = hosts.find((h) => h.id === activeHostId) || null;

  useEffect(() => {
    if (!activeHost) return;
    let cancelled = false;
    const poll = async () => {
      try {
        const st = await pocketApi.getState(activeHost.endpoint, activeHost.token);
        if (!cancelled) setServerState(st);
      } catch {
        // Ignore transient offline errors
      }
    };
    poll();
    const timer = setInterval(poll, 2500);
    return () => {
      cancelled = true;
      clearInterval(timer);
    };
  }, [activeHost?.id, activeHost?.endpoint, activeHost?.token]);

  const handleNewTab = () => {
    if (!activeHost) return;
    const hostTabs = tabs.filter((t) => t.hostId === activeHost.id);
    const id = `tab_${Date.now()}`;
    const next: TerminalTab = {
      id,
      title: `${activeHost.label} #${hostTabs.length + 1}`,
      hostId: activeHost.id
    };
    setTabs((prev) => [...prev, next]);
    setActiveTabId(id);
    setViewMode('terminal');
  };

  const closeTab = (id: string, e: React.MouseEvent) => {
    e.stopPropagation();
    const remaining = tabs.filter((t) => t.id !== id);
    setTabs(remaining);
    if (activeTabId === id) {
      const sameHost = remaining.filter((t) => t.hostId === activeHostId);
      setActiveTabId(sameHost[0]?.id || '');
    }
  };

  const removeHost = async (id: string, e: React.MouseEvent) => {
    e.stopPropagation();
    const next = hosts.filter((h) => h.id !== id);
    await persistHosts(next);
    setTabs((prev) => prev.filter((t) => t.hostId !== id));
    if (activeHostId === id) {
      if (next.length > 0) selectHost(next[0]);
      else {
        setActiveHostId('');
        setServerState(null);
      }
    }
  };

  const hostTabs = tabs.filter((t) => t.hostId === activeHostId);

  return (
    <div className="flex flex-col h-screen w-screen bg-[#06070a] text-zinc-100 select-none border border-white/10">
      {/* Custom Frameless Desktop Titlebar */}
      <div
        style={{ WebkitAppRegion: 'drag' } as React.CSSProperties}
        className="h-9 shrink-0 px-3.5 bg-[#07090d] border-b border-white/8 flex items-center justify-between"
      >
        <div className="flex items-center gap-2 text-[11px] font-semibold tracking-widest text-zinc-300">
          <span className="w-2 h-2 rounded-full bg-emerald-400 shadow-[0_0_8px_#10b981]" />
          <span>GRAVITYPRO</span>
          {activeHost && (
            <span className="text-zinc-500 font-mono font-normal tracking-normal">
              — {activeHost.label} ({activeHost.endpoint})
            </span>
          )}
        </div>
        <div
          style={{ WebkitAppRegion: 'no-drag' } as React.CSSProperties}
          className="flex items-center gap-1"
        >
          <button
            onClick={() => window.pocketNodeDesktop?.minimizeWindow()}
            className="p-1.5 rounded-md hover:bg-white/10 text-zinc-400 hover:text-white transition"
            title="Minimize"
          >
            <Minus className="w-3.5 h-3.5" />
          </button>
          <button
            onClick={() => window.pocketNodeDesktop?.maximizeWindow()}
            className="p-1.5 rounded-md hover:bg-white/10 text-zinc-400 hover:text-white transition"
            title="Maximize"
          >
            <Square className="w-3 h-3" />
          </button>
          <button
            onClick={() => window.pocketNodeDesktop?.closeWindow()}
            className="p-1.5 rounded-md hover:bg-red-500/80 text-zinc-400 hover:text-white transition"
            title="Close"
          >
            <X className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      <div className="flex flex-1 min-h-0">
      {/* Left Hosts Vault */}
      <aside className="w-64 shrink-0 border-r border-white/8 bg-[#090b10] flex flex-col">
        <div className="px-4 py-4 border-b border-white/8 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-7 h-7 rounded-lg bg-emerald-500/15 border border-emerald-500/35 flex items-center justify-center">
              <Server className="w-4 h-4 text-emerald-400" />
            </div>
            <div>
              <div className="text-xs font-bold tracking-widest text-white">GRAVITYPRO</div>
              <div className="text-[10px] text-zinc-500 tracking-wider">SERVER CONNECTOR</div>
            </div>
          </div>
          <button
            onClick={() => setShowPairing(true)}
            title="Pair New Mobile Server"
            className="p-1.5 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-zinc-950 transition"
          >
            <Plus className="w-4 h-4" />
          </button>
        </div>

        <div className="px-3 pt-3 pb-1 text-[10px] font-bold uppercase tracking-widest text-zinc-500">
          Server Vault ({hosts.length})
        </div>

        <div className="flex-1 overflow-y-auto px-2 py-1 space-y-1">
          {hosts.map((h) => {
            const isSelected = h.id === activeHostId;
            return (
              <div
                key={h.id}
                onClick={() => selectHost(h)}
                className={`group flex items-center justify-between px-3 py-2.5 rounded-xl cursor-pointer transition ${
                  isSelected
                    ? 'bg-emerald-500/12 border border-emerald-500/35 text-white'
                    : 'border border-transparent hover:bg-white/[0.04] text-zinc-400'
                }`}
              >
                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <span
                      className={`w-2 h-2 rounded-full shrink-0 ${
                        isSelected && serverState ? 'bg-emerald-400 shadow-[0_0_8px_#10b981]' : 'bg-zinc-600'
                      }`}
                    />
                    <span className="text-xs font-semibold truncate">{h.label}</span>
                  </div>
                  <div className="text-[11px] font-mono text-zinc-500 truncate pl-4 mt-0.5">{h.endpoint}</div>
                </div>
                <button
                  onClick={(e) => removeHost(h.id, e)}
                  className="opacity-0 group-hover:opacity-100 p-1 rounded-md hover:bg-red-500/15 text-red-400 transition"
                  title="Remove Host"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            );
          })}
        </div>

        <div className="p-3 border-t border-white/8 text-[11px] text-zinc-500 flex items-center justify-between">
          <span>Encrypted Token Auth</span>
          <ShieldCheck className="w-3.5 h-3.5 text-emerald-500" />
        </div>
      </aside>

      {/* Main Workspace */}
      <main className="flex-1 flex flex-col min-w-0">
        {activeHost ? (
          <>
            {/* Top Workspace Header */}
            <header className="h-12 px-4 border-b border-white/8 bg-[#090b10] flex items-center justify-between gap-4">
              <div className="flex items-center gap-1.5 bg-[#06070a] p-1 rounded-xl border border-white/8">
                <button
                  onClick={() => setViewMode('terminal')}
                  className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-lg text-xs font-semibold transition ${
                    viewMode === 'terminal' ? 'bg-white/10 text-white' : 'text-zinc-400 hover:text-zinc-200'
                  }`}
                >
                  <TerminalIcon className="w-3.5 h-3.5 text-emerald-400" /> Terminal
                </button>
                <button
                  onClick={() => setViewMode('files')}
                  className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-lg text-xs font-semibold transition ${
                    viewMode === 'files' ? 'bg-white/10 text-white' : 'text-zinc-400 hover:text-zinc-200'
                  }`}
                >
                  <FolderOpen className="w-3.5 h-3.5 text-amber-400" /> SFTP Files
                </button>
                <button
                  onClick={() => setViewMode('deploy')}
                  className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-lg text-xs font-semibold transition ${
                    viewMode === 'deploy' ? 'bg-white/10 text-white' : 'text-zinc-400 hover:text-zinc-200'
                  }`}
                >
                  <Rocket className="w-3.5 h-3.5 text-emerald-400" /> Deploy
                </button>
                <button
                  onClick={() => setViewMode('ai')}
                  className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-lg text-xs font-semibold transition ${
                    viewMode === 'ai' ? 'bg-white/10 text-white' : 'text-zinc-400 hover:text-zinc-200'
                  }`}
                >
                  <Sparkles className="w-3.5 h-3.5 text-indigo-400" /> F.I.R.D.A.Y AI
                </button>
                <button
                  onClick={() => setViewMode('appliance')}
                  className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-lg text-xs font-semibold transition ${
                    viewMode === 'appliance' ? 'bg-white/10 text-white' : 'text-zinc-400 hover:text-zinc-200'
                  }`}
                >
                  <Sliders className="w-3.5 h-3.5 text-cyan-400" /> Pure Server Control
                </button>
              </div>

              <div className="flex items-center gap-3">
                {serverState && (
                  <div className="hidden md:flex items-center gap-3 text-[11px] font-mono text-zinc-400">
                    <span>CPU {serverState.telemetry.cpuPercent}%</span>
                    <span>RAM {serverState.telemetry.ramUsedMb}MB</span>
                    <span>BAT {serverState.telemetry.batteryPercent}%</span>
                  </div>
                )}
                <button
                  onClick={handleNewTab}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white/[0.06] hover:bg-white/10 border border-white/10 text-xs font-semibold text-zinc-100"
                >
                  <Plus className="w-3.5 h-3.5" /> New Shell
                </button>
              </div>
            </header>

            {/* Shell Tabs Strip (when in Terminal view) */}
            {viewMode === 'terminal' && (
              <div className="flex items-center gap-1 px-3 pt-2 border-b border-white/8 bg-[#080a0f] overflow-x-auto">
                {hostTabs.map((tab) => {
                  const isActive = tab.id === activeTabId;
                  return (
                    <div
                      key={tab.id}
                      onClick={() => setActiveTabId(tab.id)}
                      className={`flex items-center gap-2 px-3 py-1.5 rounded-t-lg text-xs cursor-pointer border-t border-x transition ${
                        isActive
                          ? 'bg-[#06070a] border-white/10 text-white font-semibold'
                          : 'bg-transparent border-transparent text-zinc-500 hover:text-zinc-300'
                      }`}
                    >
                      <TerminalIcon className="w-3 h-3 text-emerald-400" />
                      <span>{tab.title}</span>
                      <button
                        onClick={(e) => closeTab(tab.id, e)}
                        className="p-0.5 rounded hover:bg-white/10 text-zinc-500 hover:text-zinc-200"
                      >
                        <X className="w-3 h-3" />
                      </button>
                    </div>
                  );
                })}
              </div>
            )}

            {/* Active View Body */}
            <div className="flex-1 flex flex-col min-h-0">
              {viewMode === 'terminal' &&
                hostTabs.map((tab) => (
                  <TerminalPane
                    key={tab.id}
                    host={activeHost}
                    tabId={tab.id}
                    active={tab.id === activeTabId}
                  />
                ))}

              {viewMode === 'files' && <FileExplorer host={activeHost} />}

              {viewMode === 'deploy' && <DeployPanel host={activeHost} />}

              {viewMode === 'ai' && <AiGatewayPanel host={activeHost} />}

              {viewMode === 'appliance' && (
                <ServerControlPanel
                  host={activeHost}
                  state={serverState}
                  onStateUpdate={(s) => setServerState(s)}
                />
              )}
            </div>
          </>
        ) : (
          <div className="flex-1 flex flex-col items-center justify-center p-8 text-center">
            <div className="w-16 h-16 rounded-2xl bg-emerald-500/10 border border-emerald-500/30 flex items-center justify-center mb-5">
              <Server className="w-8 h-8 text-emerald-400" />
            </div>
            <h1 className="text-xl font-bold text-white tracking-tight">GravityPro Desktop</h1>
            <p className="text-sm text-zinc-400 max-w-md mt-2 leading-relaxed">
              Connect to your Android Pure Server over local Wi-Fi or a public HTTPS/WSS tunnel to open interactive shells, transfer files, and control server lock modes from anywhere.
            </p>
            <button
              onClick={() => setShowPairing(true)}
              className="mt-6 inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-zinc-950 text-sm font-bold shadow-lg shadow-emerald-500/20"
            >
              <Plus className="w-4 h-4" /> Pair Mobile Server
            </button>
          </div>
        )}
      </main>

      {showPairing && (
        <PairingModal
          onClose={() => setShowPairing(false)}
          onPaired={async (host) => {
            const next = [host, ...hosts];
            await persistHosts(next);
            setShowPairing(false);
            selectHost(host);
          }}
        />
      )}
      </div>
    </div>
  );
}

export default App;
