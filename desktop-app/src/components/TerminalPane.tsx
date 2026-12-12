import React, { useEffect, useRef, useState } from 'react';
import { Terminal } from '@xterm/xterm';
import { FitAddon } from '@xterm/addon-fit';
import { RefreshCw, Square, Trash2 } from 'lucide-react';
import { buildWsUrl } from '../api';
import { SavedHost } from '../types';

interface Props {
  host: SavedHost;
  tabId: string;
  active: boolean;
}

const SNIPPETS = [
  { label: 'sysinfo', cmd: 'sysinfo' },
  { label: 'netinfo', cmd: 'netinfo' },
  { label: 'disk', cmd: 'df -h /data' },
  { label: 'ps', cmd: 'ps -A | head -n 25' },
  { label: 'ports', cmd: 'ports' },
  { label: 'ls -la', cmd: 'ls -la' },
  { label: 'uname', cmd: 'uname -a' },
  { label: 'id', cmd: 'id' },
  { label: 'env', cmd: 'env | sort' }
];

export const TerminalPane: React.FC<Props> = ({ host, tabId, active }) => {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const termRef = useRef<Terminal | null>(null);
  const fitRef = useRef<FitAddon | null>(null);
  const wsRef = useRef<WebSocket | null>(null);
  const lineBufRef = useRef<string>('');
  const historyRef = useRef<string[]>([]);
  const historyIdxRef = useRef<number>(-1);
  const [status, setStatus] = useState<'connecting' | 'connected' | 'disconnected'>('connecting');

  const connect = () => {
    if (!termRef.current) return;
    if (wsRef.current && wsRef.current.readyState <= 1) {
      wsRef.current.close();
    }
    lineBufRef.current = '';
    setStatus('connecting');
    const url = buildWsUrl(host.endpoint, host.token, `Desktop-${tabId.slice(-4)}`);
    const ws = new WebSocket(url);
    wsRef.current = ws;

    ws.onopen = () => {
      setStatus('connected');
      termRef.current?.writeln(`\x1b[32m● Connected to ${host.label} (${host.endpoint})\x1b[0m`);
      fitRef.current?.fit();
      termRef.current?.focus();
    };

    ws.onmessage = (ev) => {
      try {
        const msg = JSON.parse(ev.data);
        if (msg.type === 'output' && typeof msg.data === 'string') {
          termRef.current?.write(msg.data);
        }
      } catch {
        termRef.current?.write(String(ev.data));
      }
    };

    ws.onclose = () => {
      setStatus('disconnected');
      termRef.current?.writeln('\r\n\x1b[31m● Session disconnected\x1b[0m');
    };

    ws.onerror = () => {
      setStatus('disconnected');
    };
  };

  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;

    const term = new Terminal({
      cursorBlink: true,
      convertEol: true,
      fontFamily: 'JetBrains Mono, Cascadia Code, Consolas, monospace',
      fontSize: 13.5,
      lineHeight: 1.35,
      theme: {
        background: '#06070a',
        foreground: '#e4e4e7',
        cursor: '#10b981',
        selectionBackground: 'rgba(16, 185, 129, 0.25)',
        black: '#18181b',
        red: '#ef4444',
        green: '#10b981',
        yellow: '#f59e0b',
        blue: '#6366f1',
        magenta: '#a855f7',
        cyan: '#06b6d4',
        white: '#f4f4f5'
      }
    });
    const fit = new FitAddon();
    term.loadAddon(fit);
    term.open(el);
    fit.fit();

    termRef.current = term;
    fitRef.current = fit;

    const replaceCurrentLine = (next: string) => {
      const curLen = lineBufRef.current.length;
      if (curLen > 0) {
        term.write('\b \b'.repeat(curLen));
      }
      lineBufRef.current = next;
      if (next.length > 0) {
        term.write(next);
      }
    };

    const disposable = term.onData((data) => {
      if (wsRef.current?.readyState !== WebSocket.OPEN) return;

      // Enter
      if (data === '\r') {
        const cmd = lineBufRef.current;
        term.write('\r\n');
        if (cmd.trim().length > 0) {
          historyRef.current = [cmd, ...historyRef.current.slice(0, 99)];
        }
        historyIdxRef.current = -1;
        lineBufRef.current = '';
        wsRef.current.send(JSON.stringify({ type: 'input', data: cmd + '\n' }));
        return;
      }

      // Ctrl+C
      if (data === '\x03') {
        term.write('^C\r\n');
        lineBufRef.current = '';
        historyIdxRef.current = -1;
        wsRef.current.send(JSON.stringify({ type: 'signal', data: 'SIGINT' }));
        return;
      }

      // Backspace
      if (data === '\x7f' || data === '\b') {
        if (lineBufRef.current.length > 0) {
          lineBufRef.current = lineBufRef.current.slice(0, -1);
          term.write('\b \b');
        }
        return;
      }

      // Up Arrow
      if (data === '\x1b[A') {
        const hist = historyRef.current;
        if (hist.length === 0) return;
        const nextIdx = Math.min(hist.length - 1, historyIdxRef.current + 1);
        historyIdxRef.current = nextIdx;
        replaceCurrentLine(hist[nextIdx]);
        return;
      }

      // Down Arrow
      if (data === '\x1b[B') {
        const hist = historyRef.current;
        if (historyIdxRef.current <= 0) {
          historyIdxRef.current = -1;
          replaceCurrentLine('');
        } else {
          const nextIdx = historyIdxRef.current - 1;
          historyIdxRef.current = nextIdx;
          replaceCurrentLine(hist[nextIdx]);
        }
        return;
      }

      // Ignore other ANSI escape sequences (Left/Right/etc. for now)
      if (data.startsWith('\x1b')) return;

      // Printable text / paste (strip CR/LF if multi-char paste, execute if ends with newline)
      const cleaned = data.replace(/\r\n/g, '\n').replace(/\r/g, '\n');
      if (cleaned.includes('\n')) {
        const parts = cleaned.split('\n');
        const fullCmd = lineBufRef.current + parts[0];
        term.write(parts[0] + '\r\n');
        if (fullCmd.trim().length > 0) {
          historyRef.current = [fullCmd, ...historyRef.current.slice(0, 99)];
        }
        lineBufRef.current = '';
        wsRef.current.send(JSON.stringify({ type: 'input', data: fullCmd + '\n' }));
        return;
      }

      lineBufRef.current += cleaned;
      term.write(cleaned);
    });

    connect();

    const ro = new ResizeObserver(() => {
      if (active) fit.fit();
    });
    ro.observe(el);

    return () => {
      ro.disconnect();
      disposable.dispose();
      wsRef.current?.close();
      term.dispose();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [host.id, host.endpoint, host.token, tabId]);

  useEffect(() => {
    if (active) {
      setTimeout(() => {
        fitRef.current?.fit();
        termRef.current?.focus();
      }, 30);
    }
  }, [active]);

  const sendSnippet = (cmd: string) => {
    if (wsRef.current?.readyState === WebSocket.OPEN) {
      lineBufRef.current = '';
      termRef.current?.writeln(cmd);
      wsRef.current.send(JSON.stringify({ type: 'input', data: cmd + '\n' }));
      termRef.current?.focus();
    }
  };

  const sendSigInt = () => {
    if (wsRef.current?.readyState === WebSocket.OPEN) {
      termRef.current?.write('^C\r\n');
      lineBufRef.current = '';
      wsRef.current.send(JSON.stringify({ type: 'signal', data: 'SIGINT' }));
    }
  };

  return (
    <div className={`flex flex-col h-full ${active ? 'flex' : 'hidden'}`}>
      {/* Snippets & Controls Bar */}
      <div className="flex items-center justify-between px-3 py-2 border-b border-white/8 bg-[#0b0d13]">
        <div className="flex items-center gap-1.5 overflow-x-auto">
          <span
            className={`inline-flex items-center gap-1.5 px-2 py-0.5 rounded-full text-[11px] font-semibold mr-2 ${
              status === 'connected'
                ? 'bg-emerald-500/15 text-emerald-400 border border-emerald-500/30'
                : status === 'connecting'
                ? 'bg-amber-500/15 text-amber-300 border border-amber-500/30'
                : 'bg-red-500/15 text-red-400 border border-red-500/30'
            }`}
          >
            <span className="w-1.5 h-1.5 rounded-full bg-current" />
            {status.toUpperCase()}
          </span>
          {SNIPPETS.map((s) => (
            <button
              key={s.label}
              onClick={() => sendSnippet(s.cmd)}
              className="px-2.5 py-1 rounded-md bg-white/[0.04] hover:bg-white/[0.09] border border-white/8 text-[11px] font-mono text-zinc-300 transition"
            >
              {s.label}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-1.5">
          <button
            onClick={sendSigInt}
            title="Send SIGINT (Ctrl+C)"
            className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md bg-red-500/10 hover:bg-red-500/20 border border-red-500/30 text-[11px] text-red-300"
          >
            <Square className="w-3 h-3" /> Ctrl+C
          </button>
          <button
            onClick={() => termRef.current?.clear()}
            title="Clear Terminal"
            className="p-1.5 rounded-md hover:bg-white/5 text-zinc-400 hover:text-zinc-200"
          >
            <Trash2 className="w-3.5 h-3.5" />
          </button>
          <button
            onClick={connect}
            title="Reconnect Shell"
            className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md bg-white/[0.05] hover:bg-white/10 text-[11px] text-zinc-200"
          >
            <RefreshCw className="w-3 h-3" /> Reconnect
          </button>
        </div>
      </div>

      {/* Xterm Canvas */}
      <div
        ref={containerRef}
        onClick={() => termRef.current?.focus()}
        className="flex-1 p-2 overflow-hidden bg-[#06070a] cursor-text"
      />
    </div>
  );
};
