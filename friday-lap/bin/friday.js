#!/usr/bin/env node
const http = require('http');
const dgram = require('dgram');
const os = require('os');
const fs = require('fs');
const path = require('path');
const { exec, spawn } = require('child_process');
const store = require('../lib/store');
const autostart = require('../lib/autostart');
const { printBanner } = require('../lib/banner');

const PORT = Number(process.env.FRIDAY_LAP_PORT || 9876);
const UDP_PORT = 9877;
const PAIR_CODE = String(Math.floor(100000 + Math.random() * 900000));
const args = process.argv.slice(2);
const PERMANENT_DEFAULT = args.includes('--permanent') || process.env.FRIDAY_LAP_PERMANENT === '1';

function getLanIp() {
  const nets = os.networkInterfaces();
  for (const name of Object.keys(nets)) {
    for (const net of nets[name] || []) {
      if (net.family === 'IPv4' && !net.internal) return net.address;
    }
  }
  return '127.0.0.1';
}

function sendJson(res, status, obj) {
  res.writeHead(status, {
    'Content-Type': 'application/json',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type, X-Lap-Token',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS'
  });
  res.end(JSON.stringify(obj));
}

function readBody(req) {
  return new Promise((resolve) => {
    let data = '';
    req.on('data', (c) => { data += c; if (data.length > 1e6) req.destroy(); });
    req.on('end', () => {
      try { resolve(data ? JSON.parse(data) : {}); } catch { resolve({}); }
    });
  });
}

function launchApp(app, arg) {
  const target = (arg || '').trim();
  const isWin = process.platform === 'win32';
  const isMac = process.platform === 'darwin';
  if (app === 'antigravity') {
    exec(isWin ? 'start "" antigravity' : isMac ? 'open -a "Antigravity"' : 'antigravity &', { windowsHide: true });
    return 'Launched Antigravity';
  }
  if (app === 'vscode') {
    const p = target ? `"${target}"` : '.';
    exec(`code ${p}`, { windowsHide: true });
    return 'Launched VS Code';
  }
  if (app === 'chrome') {
    const url = target || 'https://www.google.com';
    exec(isWin ? `start chrome "${url}"` : isMac ? `open -a "Google Chrome" "${url}"` : `google-chrome "${url}" &`, { windowsHide: true });
    return `Opened Chrome (${url})`;
  }
  if (app === 'browser') {
    const url = target || 'https://www.google.com';
    exec(isWin ? `start "" "${url}"` : isMac ? `open "${url}"` : `xdg-open "${url}" &`, { windowsHide: true });
    return `Opened Browser (${url})`;
  }
  if (app === 'explorer' || app === 'files') {
    const dir = target || os.homedir();
    exec(isWin ? `explorer "${dir}"` : isMac ? `open "${dir}"` : `xdg-open "${dir}" &`, { windowsHide: true });
    return `Opened Files (${dir})`;
  }
  if (app === 'terminal') {
    if (isWin) spawn('cmd.exe', ['/c', 'start', 'powershell.exe'], { detached: true, stdio: 'ignore' }).unref();
    else if (isMac) exec('open -a Terminal');
    else exec('x-terminal-emulator &');
    return 'Opened Terminal';
  }
  return `Unknown app: ${app}`;
}

function runSystemAction(action) {
  const isWin = process.platform === 'win32';
  const isMac = process.platform === 'darwin';
  if (action === 'lock') {
    exec(isWin ? 'rundll32.exe user32.dll,LockWorkStation' : isMac ? 'pmset displaysleepnow' : 'loginctl lock-session');
    return 'Locked screen';
  }
  if (action === 'mute') {
    if (isWin) exec('powershell -c "(New-Object -ComObject WScript.Shell).SendKeys([char]173)"');
    else if (isMac) exec('osascript -e "set volume output muted true"');
    else exec('amixer -D pulse sset Master toggle');
    return 'Toggled mute';
  }
  if (action === 'vol_up' && isWin) {
    exec('powershell -c "(New-Object -ComObject WScript.Shell).SendKeys([char]175)"');
    return 'Volume up';
  }
  if (action === 'vol_down' && isWin) {
    exec('powershell -c "(New-Object -ComObject WScript.Shell).SendKeys([char]174)"');
    return 'Volume down';
  }
  return `Executed ${action}`;
}

function startServer(isDaemon) {
  const server = http.createServer(async (req, res) => {
    if (req.method === 'OPTIONS') return sendJson(res, 204, {});
    const url = new URL(req.url, `http://127.0.0.1:${PORT}`);

    if (req.method === 'GET' && url.pathname === '/api/ping') {
      return sendJson(res, 200, { ok: true, hostname: os.hostname(), platform: process.platform, port: PORT, pid: process.pid });
    }

    if (req.method === 'POST' && url.pathname === '/api/pair') {
      const body = await readBody(req);
      if (String(body.code || '').trim() !== PAIR_CODE) {
        return sendJson(res, 401, { ok: false, error: 'Invalid 6-digit key' });
      }
      const perm = Boolean(body.permanent) || PERMANENT_DEFAULT;
      const issued = store.issueToken(body.deviceName || 'Friday OS', perm);
      console.log(`[PAIR] Connected: ${issued.deviceName} (${perm ? 'permanent' : '30d'})`);
      return sendJson(res, 200, {
        ok: true, token: issued.token, expiresAt: issued.expiresAt,
        daysValid: perm ? 0 : 30, hostname: os.hostname(), platform: process.platform, homeDir: os.homedir()
      });
    }

    const tokInfo = store.getTokenInfo(req.headers['x-lap-token']);
    if (!tokInfo) return sendJson(res, 401, { ok: false, error: 'Unauthorized or expired' });

    if (req.method === 'GET' && url.pathname === '/api/status') {
      const totalMem = os.totalmem();
      const freeMem = os.freemem();
      return sendJson(res, 200, {
        ok: true, hostname: os.hostname(), platform: process.platform,
        uptimeSec: Math.floor(os.uptime()), ramUsedPct: Math.round(((totalMem - freeMem) / totalMem) * 100),
        homeDir: os.homedir(), expiresAt: tokInfo.expiresAt, daysRemaining: tokInfo.daysRemaining, permanent: tokInfo.permanent
      });
    }

    if (req.method === 'POST' && url.pathname === '/api/exec') {
      const body = await readBody(req);
      const cmd = String(body.cmd || '').trim();
      if (!cmd) return sendJson(res, 400, { ok: false, error: 'cmd required' });
      const shell = process.platform === 'win32' ? 'powershell.exe' : '/bin/sh';
      exec(cmd, { shell, cwd: body.cwd || os.homedir(), timeout: 30000, maxBuffer: 1024 * 1024 }, (err, stdout, stderr) => {
        const out = [stdout, stderr].filter(Boolean).join('\n').trim();
        sendJson(res, 200, { ok: !err, exitCode: err ? (err.code || 1) : 0, output: out || (err ? err.message : '(done)') });
      });
      return;
    }

    if (req.method === 'POST' && url.pathname === '/api/app') {
      const body = await readBody(req);
      return sendJson(res, 200, { ok: true, message: launchApp(String(body.app || ''), body.arg) });
    }

    if (req.method === 'POST' && url.pathname === '/api/system') {
      const body = await readBody(req);
      return sendJson(res, 200, { ok: true, message: runSystemAction(String(body.action || '')) });
    }

    if (req.method === 'GET' && url.pathname === '/api/files') {
      const targetDir = path.resolve(url.searchParams.get('path') || os.homedir());
      try {
        const entries = fs.readdirSync(targetDir, { withFileTypes: true }).slice(0, 120).map((e) => ({
          name: e.name, isDir: e.isDirectory(), fullPath: path.join(targetDir, e.name)
        })).sort((a, b) => Number(b.isDir) - Number(a.isDir) || a.name.localeCompare(b.name));
        return sendJson(res, 200, { ok: true, path: targetDir, parent: path.dirname(targetDir), entries });
      } catch (e) {
        return sendJson(res, 400, { ok: false, error: e.message });
      }
    }

    if (req.method === 'GET' && url.pathname === '/api/file') {
      const fp = url.searchParams.get('path') || '';
      try {
        return sendJson(res, 200, { ok: true, path: fp, content: fs.readFileSync(fp, 'utf8').slice(0, 8000) });
      } catch (e) {
        return sendJson(res, 400, { ok: false, error: e.message });
      }
    }

    sendJson(res, 404, { ok: false, error: 'Not found' });
  });

  const udp = dgram.createSocket('udp4');
  udp.on('error', () => { });
  udp.on('message', (msg, rinfo) => {
    if (msg.toString().trim() === 'FRIDAY_LAP_DISCOVER') {
      udp.send(Buffer.from(JSON.stringify({ service: 'friday-lap', port: PORT, hostname: os.hostname() })), rinfo.port, rinfo.address);
    }
  });
  udp.bind(UDP_PORT);

  const cleanup = () => { store.removeDaemonInfo(); process.exit(0); };
  process.on('SIGINT', cleanup);
  process.on('SIGTERM', cleanup);

  server.listen(PORT, '0.0.0.0', () => {
    store.writeDaemonInfo({ pid: process.pid, port: PORT, pairCode: PAIR_CODE, startedAt: Date.now() });
    if (!isDaemon) {
      printBanner(getLanIp(), PORT, PAIR_CODE, 'Foreground mode (Ctrl+C will stop the server)');
    } else {
      console.log(`[DAEMON] F.R.I.D.A.Y. Lap running on ${getLanIp()}:${PORT} (PID ${process.pid})`);
    }
  });
}

function pingLocal(port) {
  return new Promise((resolve) => {
    const req = http.get({ host: '127.0.0.1', port, path: '/api/ping', timeout: 700 }, (res) => {
      let data = '';
      res.on('data', (c) => (data += c));
      res.on('end', () => { try { resolve(JSON.parse(data)); } catch { resolve(null); } });
    });
    req.on('error', () => resolve(null));
    req.on('timeout', () => { req.destroy(); resolve(null); });
  });
}

async function ensureDaemonAndShowBanner() {
  let alive = await pingLocal(PORT);
  if (!alive) {
    const logFd = fs.openSync(store.logPath(), 'a');
    const child = spawn(process.execPath, [__filename, '--daemon', ...(PERMANENT_DEFAULT ? ['--permanent'] : [])], {
      detached: true, windowsHide: true, stdio: ['ignore', logFd, logFd], env: process.env
    });
    child.unref();
    fs.closeSync(logFd);
    for (let i = 0; i < 20; i++) {
      await new Promise((r) => setTimeout(r, 150));
      alive = await pingLocal(PORT);
      if (alive) break;
    }
  }
  const info = store.readDaemonInfo();
  if (!info || !alive) {
    console.error(`Failed to start friday-lap background daemon. Check ${store.logPath()}`);
    process.exit(1);
  }
  const tokens = store.loadAuth();
  const note = `Running in background (PID ${info.pid} • ${tokens.length} paired device(s) • 30-day persistent). Safe to Ctrl+C or close terminal.`;
  printBanner(getLanIp(), PORT, info.pairCode, note);
}

(async () => {
  const cmd = args.find((a) => !a.startsWith('--')) || 'start';
  if (args.includes('--daemon')) return startServer(true);
  if (args.includes('--foreground')) return startServer(false);
  if (cmd === 'start') return ensureDaemonAndShowBanner();

  if (cmd === 'status') {
    const alive = await pingLocal(PORT);
    const info = store.readDaemonInfo();
    const tokens = store.loadAuth();
    console.log(`Daemon   : ${alive ? `RUNNING (PID ${alive.pid}, ${getLanIp()}:${PORT})` : 'STOPPED'}`);
    console.log(`Pair Key : ${alive && info ? info.pairCode : 'N/A'}`);
    console.log(`Autostart: ${autostart.isAutostartEnabled() ? 'ENABLED' : 'disabled'}`);
    console.log(`Paired   : ${tokens.length} device(s)`);
    tokens.forEach((t, i) => {
      const days = t.expiresAt ? `${Math.max(0, Math.ceil((t.expiresAt - Date.now()) / 86400000))}d left` : 'permanent';
      console.log(`  [${i + 1}] ${t.deviceName} (${days})`);
    });
    return;
  }

  if (cmd === 'stop') {
    const info = store.readDaemonInfo();
    const alive = await pingLocal(PORT);
    const pid = alive?.pid || info?.pid;
    if (!pid) return console.log('friday-lap daemon is not running.');
    try { process.kill(pid); } catch { }
    store.removeDaemonInfo();
    return console.log(`Stopped friday-lap daemon (PID ${pid}).`);
  }

  if (cmd === 'revoke') {
    store.revokeAll();
    return console.log('Revoked all paired Friday OS tokens.');
  }

  if (cmd === 'logs') {
    if (!fs.existsSync(store.logPath())) return console.log('No logs yet.');
    const lines = fs.readFileSync(store.logPath(), 'utf8').trim().split(/\r?\n/);
    return console.log(lines.slice(-40).join('\n'));
  }

  if (cmd === 'autostart') {
    const sub = args[args.indexOf('autostart') + 1] || 'on';
    const msg = sub === 'off' ? autostart.disableAutostart() : autostart.enableAutostart(__filename);
    return console.log(msg);
  }

  console.log('Usage: friday [start | status | stop | revoke | logs | autostart on|off] [--foreground] [--permanent]');
})();
