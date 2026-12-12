import React, { useEffect, useState } from 'react';
import { Folder, FileText, Upload, Download, FolderPlus, Trash2, ArrowUp, RefreshCw, Save, X } from 'lucide-react';
import { pocketApi } from '../api';
import { FsEntry, SavedHost } from '../types';

interface Props {
  host: SavedHost;
}

function formatSize(bytes: number) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export const FileExplorer: React.FC<Props> = ({ host }) => {
  const [cwd, setCwd] = useState('');
  const [entries, setEntries] = useState<FsEntry[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [editing, setEditing] = useState<{ path: string; name: string; content: string } | null>(null);
  const [newFolderName, setNewFolderName] = useState('');
  const [showMkdir, setShowMkdir] = useState(false);

  const loadDir = async (dir: string) => {
    setLoading(true);
    setError('');
    try {
      const res = await pocketApi.listFiles(host.endpoint, host.token, dir);
      setCwd(res.cwd);
      setEntries(res.entries);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to list directory');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDir('');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [host.id]);

  const goUp = () => {
    if (!cwd) return;
    const parts = cwd.split('/').filter(Boolean);
    parts.pop();
    loadDir(parts.join('/'));
  };

  const handleUpload = async () => {
    const file = await window.pocketNodeDesktop?.openLocalFile();
    if (!file) return;
    const targetPath = cwd ? `${cwd}/${file.name}` : file.name;
    await pocketApi.writeFile(host.endpoint, host.token, targetPath, file.contentB64);
    loadDir(cwd);
  };

  const handleDownload = async (entry: FsEntry) => {
    const res = await pocketApi.readFile(host.endpoint, host.token, entry.path);
    await window.pocketNodeDesktop?.saveLocalFile({
      defaultName: entry.name,
      contentB64: res.contentB64
    });
  };

  const handleOpenEditor = async (entry: FsEntry) => {
    const res = await pocketApi.readFile(host.endpoint, host.token, entry.path);
    const decoded = new TextDecoder().decode(Uint8Array.from(atob(res.contentB64), (c) => c.charCodeAt(0)));
    setEditing({ path: entry.path, name: entry.name, content: decoded });
  };

  const handleSaveEditor = async () => {
    if (!editing) return;
    const bytes = new TextEncoder().encode(editing.content);
    let bin = '';
    bytes.forEach((b) => {
      bin += String.fromCharCode(b);
    });
    const b64 = btoa(bin);
    await pocketApi.writeFile(host.endpoint, host.token, editing.path, b64);
    setEditing(null);
    loadDir(cwd);
  };

  const handleCreateFolder = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newFolderName.trim()) return;
    const target = cwd ? `${cwd}/${newFolderName.trim()}` : newFolderName.trim();
    await pocketApi.mkdir(host.endpoint, host.token, target);
    setNewFolderName('');
    setShowMkdir(false);
    loadDir(cwd);
  };

  const handleDelete = async (entry: FsEntry) => {
    await pocketApi.deleteFile(host.endpoint, host.token, entry.path);
    loadDir(cwd);
  };

  return (
    <div className="flex flex-col h-full bg-[#06070a]">
      {/* Toolbar */}
      <div className="flex items-center justify-between px-4 py-2.5 border-b border-white/8 bg-[#0b0d13]">
        <div className="flex items-center gap-2">
          <button
            onClick={goUp}
            disabled={!cwd}
            className="p-1.5 rounded-lg bg-white/5 hover:bg-white/10 disabled:opacity-30 text-zinc-200"
            title="Parent directory"
          >
            <ArrowUp className="w-3.5 h-3.5" />
          </button>
          <div className="px-3 py-1 rounded-lg bg-[#06070a] border border-white/10 font-mono text-xs text-zinc-300">
            /home/{cwd}
          </div>
          <button
            onClick={() => loadDir(cwd)}
            className="p-1.5 rounded-lg hover:bg-white/5 text-zinc-400 hover:text-zinc-200"
            title="Refresh"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={() => setShowMkdir((v) => !v)}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-white/5 hover:bg-white/10 border border-white/10 text-xs text-zinc-200"
          >
            <FolderPlus className="w-3.5 h-3.5 text-cyan-400" /> New Folder
          </button>
          <button
            onClick={handleUpload}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-zinc-950 text-xs font-bold"
          >
            <Upload className="w-3.5 h-3.5" /> Upload File
          </button>
        </div>
      </div>

      {showMkdir && (
        <form onSubmit={handleCreateFolder} className="flex items-center gap-2 px-4 py-2 border-b border-white/8 bg-[#0d1017]">
          <input
            value={newFolderName}
            onChange={(e) => setNewFolderName(e.target.value)}
            placeholder="Folder name..."
            autoFocus
            className="flex-1 max-w-xs rounded-lg bg-[#06070a] border border-white/15 px-3 py-1.5 text-xs text-zinc-100 outline-none"
          />
          <button type="submit" className="px-3 py-1.5 rounded-lg bg-cyan-500 text-zinc-950 text-xs font-bold">
            Create
          </button>
        </form>
      )}

      {error && (
        <div className="m-4 rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-2.5 text-xs text-red-300">
          {error}
        </div>
      )}

      {/* Table */}
      <div className="flex-1 overflow-y-auto p-3">
        <div className="rounded-xl border border-white/8 bg-[#0b0d13] overflow-hidden">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="border-b border-white/8 text-[11px] uppercase tracking-wider text-zinc-500">
                <th className="py-2.5 px-4 font-semibold">Name</th>
                <th className="py-2.5 px-4 font-semibold w-28">Size</th>
                <th className="py-2.5 px-4 font-semibold w-44">Modified</th>
                <th className="py-2.5 px-4 font-semibold w-32 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.04] text-xs">
              {entries.length === 0 ? (
                <tr>
                  <td colSpan={4} className="py-10 text-center text-zinc-500">
                    Empty directory
                  </td>
                </tr>
              ) : (
                entries.map((entry) => (
                  <tr key={entry.path} className="hover:bg-white/[0.03] group">
                    <td className="py-2.5 px-4">
                      <button
                        onClick={() => (entry.isDir ? loadDir(entry.path) : handleOpenEditor(entry))}
                        className="flex items-center gap-2.5 text-zinc-200 hover:text-emerald-400 font-medium"
                      >
                        {entry.isDir ? (
                          <Folder className="w-4 h-4 text-amber-400 shrink-0" />
                        ) : (
                          <FileText className="w-4 h-4 text-cyan-400 shrink-0" />
                        )}
                        <span className="font-mono">{entry.name}</span>
                      </button>
                    </td>
                    <td className="py-2.5 px-4 font-mono text-zinc-400">
                      {entry.isDir ? '—' : formatSize(entry.size)}
                    </td>
                    <td className="py-2.5 px-4 font-mono text-zinc-500">
                      {new Date(entry.modified).toLocaleString()}
                    </td>
                    <td className="py-2.5 px-4 text-right">
                      <div className="inline-flex items-center gap-1 opacity-75 group-hover:opacity-100">
                        {!entry.isDir && (
                          <button
                            onClick={() => handleDownload(entry)}
                            className="p-1.5 rounded-md hover:bg-white/10 text-zinc-300"
                            title="Download"
                          >
                            <Download className="w-3.5 h-3.5" />
                          </button>
                        )}
                        <button
                          onClick={() => handleDelete(entry)}
                          className="p-1.5 rounded-md hover:bg-red-500/15 text-red-400"
                          title="Delete"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* File Editor Modal */}
      {editing && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-sm p-6">
          <div className="w-full max-w-3xl h-[75vh] flex flex-col rounded-2xl border border-white/10 bg-[#0b0d13] overflow-hidden shadow-2xl">
            <div className="flex items-center justify-between px-4 py-3 border-b border-white/8">
              <span className="font-mono text-xs text-zinc-200">{editing.path}</span>
              <div className="flex items-center gap-2">
                <button
                  onClick={handleSaveEditor}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-emerald-500 text-zinc-950 text-xs font-bold"
                >
                  <Save className="w-3.5 h-3.5" /> Save
                </button>
                <button
                  onClick={() => setEditing(null)}
                  className="p-1.5 rounded-lg hover:bg-white/10 text-zinc-400"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
            </div>
            <textarea
              value={editing.content}
              onChange={(e) => setEditing({ ...editing, content: e.target.value })}
              spellCheck={false}
              className="flex-1 p-4 bg-[#06070a] text-zinc-100 font-mono text-xs leading-relaxed outline-none resize-none"
            />
          </div>
        </div>
      )}
    </div>
  );
};
