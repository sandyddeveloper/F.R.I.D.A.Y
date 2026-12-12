import React, { useEffect, useState } from 'react';
import { Rocket, FolderUp, FileArchive, Play, Square, Trash2, ExternalLink, Terminal, RefreshCw, X } from 'lucide-react';
import { normalizeBaseUrl, pocketApi } from '../api';
import { DeployedProject, SavedHost } from '../types';

interface Props {
  host: SavedHost;
}

export const DeployPanel: React.FC<Props> = ({ host }) => {
  const [projects, setProjects] = useState<DeployedProject[]>([]);
  const [name, setName] = useState('');
  const [mode, setMode] = useState<'static' | 'process'>('static');
  const [startCmd, setStartCmd] = useState('./server');
  const [port, setPort] = useState('3000');
  const [sourceInfo, setSourceInfo] = useState<{
    kind: 'folder' | 'zip';
    label: string;
    files?: Array<{ path: string; contentB64: string }>;
    zipB64?: string;
  } | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [logsModal, setLogsModal] = useState<{ name: string; lines: string[] } | null>(null);

  const loadProjects = async () => {
    try {
      const res = await pocketApi.listProjects(host.endpoint, host.token);
      setProjects(res.projects);
    } catch {
      // ignore transient error
    }
  };

  useEffect(() => {
    loadProjects();
    const timer = setInterval(loadProjects, 3000);
    return () => clearInterval(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [host.id]);

  const pickFolder = async () => {
    const res = await window.pocketNodeDesktop?.openLocalFolder();
    if (!res) return;
    setSourceInfo({
      kind: 'folder',
      label: `${res.folderName} (${res.files.length} files)`,
      files: res.files
    });
    if (!name.trim()) setName(res.folderName.toLowerCase().replace(/[^a-z0-9_-]/g, '-'));
  };

  const pickZip = async () => {
    const res = await window.pocketNodeDesktop?.openLocalFile();
    if (!res) return;
    setSourceInfo({
      kind: 'zip',
      label: `${res.name} (${(res.size / 1024).toFixed(1)} KB)`,
      zipB64: res.contentB64
    });
    if (!name.trim()) {
      setName(res.name.replace(/\.zip$/i, '').toLowerCase().replace(/[^a-z0-9_-]/g, '-'));
    }
  };

  const handleDeploy = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!sourceInfo) {
      setError('Choose a project folder or .zip archive first');
      return;
    }
    setError('');
    setBusy(true);
    try {
      const pName = name.trim() || 'my-app';
      const pPort = parseInt(port, 10) || 0;
      if (sourceInfo.kind === 'folder' && sourceInfo.files) {
        await pocketApi.deployFiles(host.endpoint, host.token, {
          name: pName,
          mode,
          startCmd: mode === 'process' ? startCmd.trim() : '',
          port: mode === 'process' ? pPort : 0,
          files: sourceInfo.files
        });
      } else if (sourceInfo.kind === 'zip' && sourceInfo.zipB64) {
        await pocketApi.deployZip(host.endpoint, host.token, {
          name: pName,
          mode,
          startCmd: mode === 'process' ? startCmd.trim() : '',
          port: mode === 'process' ? pPort : 0,
          zipB64: sourceInfo.zipB64
        });
      }
      setSourceInfo(null);
      setName('');
      await loadProjects();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Deploy failed');
    } finally {
      setBusy(false);
    }
  };

  const viewLogs = async (projName: string) => {
    const res = await pocketApi.projectLogs(host.endpoint, host.token, projName);
    setLogsModal({ name: projName, lines: res.logs });
  };

  const baseHttp = normalizeBaseUrl(host.endpoint);

  return (
    <div className="flex-1 overflow-y-auto p-5 space-y-5 bg-[#06070a]">
      {/* 1-Click Deploy Card */}
      <form onSubmit={handleDeploy} className="rounded-2xl border border-white/8 bg-[#0b0d13] p-5 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <Rocket className="w-4 h-4 text-emerald-400" />
            <h2 className="text-xs font-bold uppercase tracking-widest text-zinc-200">
              1-Click Project Deploy to Phone
            </h2>
          </div>
          <span className="text-[11px] text-zinc-500">Static sites host at /sites/&lt;name&gt;/</span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          <button
            type="button"
            onClick={pickFolder}
            className="flex items-center justify-center gap-2.5 py-3 px-4 rounded-xl border border-dashed border-white/15 bg-[#06070a] hover:border-emerald-500/50 text-xs font-semibold text-zinc-200 transition"
          >
            <FolderUp className="w-4 h-4 text-emerald-400" />
            <span>Select Project Folder (dist / build / site)</span>
          </button>
          <button
            type="button"
            onClick={pickZip}
            className="flex items-center justify-center gap-2.5 py-3 px-4 rounded-xl border border-dashed border-white/15 bg-[#06070a] hover:border-cyan-500/50 text-xs font-semibold text-zinc-200 transition"
          >
            <FileArchive className="w-4 h-4 text-cyan-400" />
            <span>Select .ZIP Archive</span>
          </button>
        </div>

        {sourceInfo && (
          <div className="rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-3.5 py-2 text-xs text-emerald-300 font-mono">
            Ready: {sourceInfo.label}
          </div>
        )}

        <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
          <div>
            <label className="block text-[10px] font-semibold uppercase tracking-wider text-zinc-400 mb-1">
              Project Slug
            </label>
            <input
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="my-site"
              required
              className="w-full rounded-xl bg-[#06070a] border border-white/10 px-3 py-2 text-xs font-mono text-white outline-none focus:border-emerald-500/60"
            />
          </div>

          <div>
            <label className="block text-[10px] font-semibold uppercase tracking-wider text-zinc-400 mb-1">
              Deploy Mode
            </label>
            <select
              value={mode}
              onChange={(e) => setMode(e.target.value as 'static' | 'process')}
              className="w-full rounded-xl bg-[#06070a] border border-white/10 px-3 py-2 text-xs text-white outline-none focus:border-emerald-500/60"
            >
              <option value="static">Static Website (HTML/React/Vite)</option>
              <option value="process">Backend Process (arm64 Binary / Script)</option>
            </select>
          </div>

          {mode === 'process' && (
            <div>
              <label className="block text-[10px] font-semibold uppercase tracking-wider text-zinc-400 mb-1">
                Port &amp; Start Command
              </label>
              <div className="flex gap-2">
                <input
                  value={port}
                  onChange={(e) => setPort(e.target.value)}
                  placeholder="3000"
                  className="w-20 rounded-xl bg-[#06070a] border border-white/10 px-2.5 py-2 text-xs font-mono text-white outline-none"
                />
                <input
                  value={startCmd}
                  onChange={(e) => setStartCmd(e.target.value)}
                  placeholder="./server"
                  className="flex-1 rounded-xl bg-[#06070a] border border-white/10 px-3 py-2 text-xs font-mono text-white outline-none"
                />
              </div>
            </div>
          )}
        </div>

        {error && (
          <div className="rounded-xl border border-red-500/30 bg-red-500/10 px-3 py-2 text-xs text-red-300">
            {error}
          </div>
        )}

        <div className="flex justify-end">
          <button
            type="submit"
            disabled={busy || !sourceInfo}
            className="inline-flex items-center gap-2 px-5 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-zinc-950 text-xs font-bold disabled:opacity-40"
          >
            <Rocket className="w-3.5 h-3.5" />
            {busy ? 'Deploying...' : 'Deploy to Mobile Server'}
          </button>
        </div>
      </form>

      {/* Deployed Projects List */}
      <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-5">
        <div className="flex items-center justify-between mb-3">
          <h3 className="text-xs font-bold uppercase tracking-widest text-zinc-400">
            Deployed Projects ({projects.length})
          </h3>
          <button onClick={loadProjects} className="p-1.5 rounded-lg hover:bg-white/5 text-zinc-400">
            <RefreshCw className="w-3.5 h-3.5" />
          </button>
        </div>

        {projects.length === 0 ? (
          <div className="py-8 text-center text-xs text-zinc-500">
            No projects deployed yet. Select a folder or ZIP above to deploy your first site or service.
          </div>
        ) : (
          <div className="space-y-2.5">
            {projects.map((p) => {
              const liveUrl = `${baseHttp}${p.sitePath}`;
              return (
                <div
                  key={p.name}
                  className="flex flex-wrap items-center justify-between gap-3 p-3.5 rounded-xl border border-white/8 bg-[#06070a]"
                >
                  <div>
                    <div className="flex items-center gap-2.5">
                      <span className="text-sm font-bold text-white font-mono">{p.name}</span>
                      <span
                        className={`px-2 py-0.5 rounded-full text-[10px] font-bold uppercase ${
                          p.mode === 'static'
                            ? 'bg-cyan-500/15 text-cyan-400 border border-cyan-500/30'
                            : p.running
                            ? 'bg-emerald-500/15 text-emerald-400 border border-emerald-500/30'
                            : 'bg-zinc-800 text-zinc-400'
                        }`}
                      >
                        {p.mode === 'static' ? 'HOSTED' : p.running ? 'RUNNING' : 'STOPPED'}
                      </span>
                      <span className="text-[11px] font-mono text-zinc-500">
                        {p.fileCount} files • {(p.totalBytes / 1024).toFixed(1)} KB
                      </span>
                    </div>
                    {p.mode === 'static' ? (
                      <button
                        onClick={() => window.pocketNodeDesktop?.openExternal(liveUrl)}
                        className="mt-1 inline-flex items-center gap-1.5 text-xs font-mono text-emerald-400 hover:underline"
                      >
                        <span>{liveUrl}</span>
                        <ExternalLink className="w-3 h-3" />
                      </button>
                    ) : (
                      <div className="mt-1 text-xs font-mono text-zinc-400">
                        cmd: {p.startCmd} {p.port > 0 ? `• PORT=${p.port}` : ''}
                      </div>
                    )}
                  </div>

                  <div className="flex items-center gap-1.5">
                    {p.mode === 'process' && (
                      <>
                        {p.running ? (
                          <button
                            onClick={() => pocketApi.stopProject(host.endpoint, host.token, p.name).then(loadProjects)}
                            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-amber-500/15 text-amber-300 border border-amber-500/30 text-xs font-semibold"
                          >
                            <Square className="w-3 h-3" /> Stop
                          </button>
                        ) : (
                          <button
                            onClick={() => pocketApi.startProject(host.endpoint, host.token, p.name).then(loadProjects)}
                            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-emerald-500/15 text-emerald-300 border border-emerald-500/30 text-xs font-semibold"
                          >
                            <Play className="w-3 h-3" /> Start
                          </button>
                        )}
                        <button
                          onClick={() => viewLogs(p.name)}
                          className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-white/5 hover:bg-white/10 text-zinc-200 text-xs"
                        >
                          <Terminal className="w-3 h-3" /> Logs
                        </button>
                      </>
                    )}
                    <button
                      onClick={() => pocketApi.deleteProject(host.endpoint, host.token, p.name).then(loadProjects)}
                      className="p-1.5 rounded-lg hover:bg-red-500/15 text-red-400"
                      title="Delete Project"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* Logs Modal */}
      {logsModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-sm p-6">
          <div className="w-full max-w-2xl h-[65vh] flex flex-col rounded-2xl border border-white/10 bg-[#0b0d13] overflow-hidden">
            <div className="flex items-center justify-between px-4 py-3 border-b border-white/8">
              <span className="font-mono text-xs text-zinc-200">Logs: {logsModal.name}</span>
              <button onClick={() => setLogsModal(null)} className="p-1 rounded-lg hover:bg-white/10 text-zinc-400">
                <X className="w-4 h-4" />
              </button>
            </div>
            <pre className="flex-1 p-4 overflow-y-auto bg-[#06070a] font-mono text-xs text-zinc-300 whitespace-pre-wrap">
              {logsModal.lines.length > 0 ? logsModal.lines.join('\n') : 'No logs yet.'}
            </pre>
          </div>
        </div>
      )}
    </div>
  );
};
