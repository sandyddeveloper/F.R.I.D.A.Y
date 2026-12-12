#!/usr/bin/env node
const http = require('http');
const dgram = require('dgram');
const os = require('os');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { exec, spawn } = require('child_process');

const PORT = Number(process.env.FRIDAY_LAP_PORT || 9876);
const UDP_PORT = 9877;
const PAIR_CODE = String(Math.floor(100000 + Math.random() * 900000));
const TOKENS = new Set();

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
  const body = JSON.stringify(obj);
  res.writeHead(status, {
    'Content-Type': 'application/json',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type, X-Lap-Token',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS'
  });
  res.end(body);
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

function isAuthed(req) {
  const tok = (req.headers['x-lap-token'] || '').trim();
  return TOKENS.has(tok);
}

function launchApp(app, arg) {
  const target = (arg || '').trim();
  const isWin = process.platform === 'win32';
  const isMac = process.platform === 'darwin';

  if (app === 'antigravity') {
    const cmd = isWin ? 'start "" antigravity' : isMac ? 'open -a "Antigravity"' : 'antigravity &';
    exec(cmd, { windowsHide: true });
    return 'Launched Antigravity';
  }
  if (app === 'vscode') {
    const p = target ? `"${target}"` : '.';
    const cmd = isWin ? `code ${p}` : `code ${p}`;
    exec(cmd, { windowsHide: true });
    return 'Launched VS Code';
  }
  if (app === 'chrome') {
    const url = target || 'https://www.google.com';
    const cmd = isWin ? `start chrome "${url}"` : isMac ? `open -a "Google Chrome" "${url}"` : `google-chrome "${url}" &`;
    exec(cmd, { windowsHide: true });
    return `Opened Chrome (${url})`;
  }
  if (app === 'browser') {
    const url = target || 'https://www.google.com';
    const cmd = isWin ? `start "" "${url}"` : isMac ? `open "${url}"` : `xdg-open "${url}" &`;
    exec(cmd, { windowsHide: true });
    return `Opened Browser (${url})`;
  }
  if (app === 'explorer' || app === 'files') {
    const dir = target || os.homedir();
    const cmd = isWin ? `explorer "${dir}"` : isMac ? `open "${dir}"` : `xdg-open "${dir}" &`;
    exec(cmd, { windowsHide: true });
    return `Opened File Explorer (${dir})`;
  }
  if (app === 'terminal') {
    const cmd = isWin ? 'start wt || start powershell' : isMac ? 'open -a Terminal' : 'x-terminal-emulator &';
    exec(cmd, { windowsHide: true });
    return 'Opened Terminal';
  }
  return `Unknown app: ${app}`;
}

function runSystemAction(action) {
  if (process.platform !== 'win32') return `Action '${action}' queued`;
  const cmds = {
    lock: 'rundll32.exe user32.dll,LockWorkStation',
    mute: 'powershell -c "(New-Object -ComObject WScript.Shell).SendKeys([char]173)"',
    vol_up: 'powershell -c "(New-Object -ComObject WScript.Shell).SendKeys([char]175)"',
    vol_down: 'powershell -c "(New-Object -ComObject WScript.Shell).SendKeys([char]174)"'
  };
  const c = cmds[action];
  if (c) exec(c, { windowsHide: true });
  return c ? `Executed ${action}` : `Unsupported action: ${action}`;
}

const server = http.createServer(async (req, res) => {
  if (req.method === 'OPTIONS') return sendJson(res, 204, {});
  const url = new URL(req.url, `http://127.0.0.1:${PORT}`);

  if (req.method === 'GET' && url.pathname === '/api/ping') {
    return sendJson(res, 200, { ok: true, hostname: os.hostname(), platform: process.platform, port: PORT });
  }

  if (req.method === 'POST' && url.pathname === '/api/pair') {
    const body = await readBody(req);
    if (String(body.code || '').trim() !== PAIR_CODE) {
      return sendJson(res, 401, { ok: false, error: 'Invalid 6-digit key' });
    }
    const token = 'LAP-' + crypto.randomBytes(16).toString('hex');
    TOKENS.add(token);
    console.log(`[PAIR] Connected: ${body.deviceName || 'Friday OS'}`);
    return sendJson(res, 200, { ok: true, token, hostname: os.hostname(), platform: process.platform, homeDir: os.homedir() });
  }

  if (!isAuthed(req)) return sendJson(res, 401, { ok: false, error: 'Unauthorized' });

  if (req.method === 'GET' && url.pathname === '/api/status') {
    const totalMem = os.totalmem();
    const freeMem = os.freemem();
    return sendJson(res, 200, {
      ok: true,
      hostname: os.hostname(),
      platform: process.platform,
      uptimeSec: Math.floor(os.uptime()),
      ramUsedPct: Math.round(((totalMem - freeMem) / totalMem) * 100),
      homeDir: os.homedir()
    });
  }

  if (req.method === 'POST' && url.pathname === '/api/exec') {
    const body = await readBody(req);
    const cmd = String(body.cmd || '').trim();
    if (!cmd) return sendJson(res, 400, { ok: false, error: 'cmd required' });
    const shell = process.platform === 'win32' ? 'powershell.exe' : '/bin/sh';
    exec(cmd, { shell, cwd: body.cwd || os.homedir(), timeout: 30000, maxBuffer: 1024 * 1024 }, (err, stdout, stderr) => {
      sendJson(res, 200, {
        ok: !err,
        exitCode: err ? (err.code || 1) : 0,
        output: (stdout || '') + (stderr ? `\n${stderr}` : '')
      });
    });
    return;
  }

  if (req.method === 'POST' && url.pathname === '/api/app') {
    const body = await readBody(req);
    const msg = launchApp(String(body.app || '').toLowerCase(), body.arg);
    return sendJson(res, 200, { ok: true, message: msg });
  }

  if (req.method === 'POST' && url.pathname === '/api/system') {
    const body = await readBody(req);
    const msg = runSystemAction(String(body.action || '').toLowerCase());
    return sendJson(res, 200, { ok: true, message: msg });
  }

  if (req.method === 'GET' && url.pathname === '/api/files') {
    const dir = url.searchParams.get('path') || os.homedir();
    try {
      const entries = fs.readdirSync(dir, { withFileTypes: true }).slice(0, 80).map((e) => ({
        name: e.name,
        isDir: e.isDirectory(),
        fullPath: path.join(dir, e.name)
      }));
      entries.sort((a, b) => Number(b.isDir) - Number(a.isDir) || a.name.localeCompare(b.name));
      return sendJson(res, 200, { ok: true, path: dir, parent: path.dirname(dir), entries });
    } catch (e) {
      return sendJson(res, 400, { ok: false, error: e.message });
    }
  }

  if (req.method === 'GET' && url.pathname === '/api/file') {
    const fp = url.searchParams.get('path') || '';
    try {
      const content = fs.readFileSync(fp, 'utf8').slice(0, 8000);
      return sendJson(res, 200, { ok: true, path: fp, content });
    } catch (e) {
      return sendJson(res, 400, { ok: false, error: e.message });
    }
  }

  sendJson(res, 404, { ok: false, error: 'Not found' });
});

// UDP LAN discovery responder so Friday OS finds this laptop with just the 6-digit key
const udp = dgram.createSocket('udp4');
udp.on('error', () => { });
udp.on('message', (msg, rinfo) => {
  if (msg.toString().trim() === 'FRIDAY_LAP_DISCOVER') {
    const reply = Buffer.from(JSON.stringify({ service: 'friday-lap', port: PORT, hostname: os.hostname() }));
    udp.send(reply, rinfo.port, rinfo.address);
  }
});
udp.bind(UDP_PORT);

const BIG_DIGITS = {
  '0': ['█████', '█   █', '█   █', '█   █', '█████'],
  '1': ['  ██ ', ' ███ ', '  ██ ', '  ██ ', '█████'],
  '2': ['█████', '    █', '█████', '█    ', '█████'],
  '3': ['█████', '    █', '█████', '    █', '█████'],
  '4': ['█   █', '█   █', '█████', '    █', '    █'],
  '5': ['█████', '█    ', '█████', '    █', '█████'],
  '6': ['█████', '█    ', '█████', '█   █', '█████'],
  '7': ['█████', '    █', '   █ ', '  █  ', '  █  '],
  '8': ['█████', '█   █', '█████', '█   █', '█████'],
  '9': ['█████', '█   █', '█████', '    █', '█████']
};

function oscLink(url, label) {
  return `\x1b]8;;${url}\x07${label}\x1b]8;;\x07`;
}

function printBanner(ip) {
  const LIME = '\x1b[38;2;212;255;51m';
  const VIOLET = '\x1b[38;2;179;102;255m';
  const WHITE = '\x1b[97m';
  const MUTED = '\x1b[38;2;150;150;160m';
  const LI_BG = '\x1b[48;2;10;102;194m\x1b[97m';
  const PF_BG = '\x1b[48;2;179;102;255m\x1b[38;2;17;17;17m';
  const KEY_BG = '\x1b[48;2;24;24;28m';
  const BOLD = '\x1b[1m';
  const RST = '\x1b[0m';

  const linkedInUrl = process.env.FRIDAY_LINKEDIN || 'https://www.linkedin.com/in/santhoshraj';
  const portfolioUrl = process.env.FRIDAY_PORTFOLIO || 'https://santhoshraj.dev';

  const bigRows = [0, 1, 2, 3, 4].map((r) =>
    PAIR_CODE.split('').map((d) => BIG_DIGITS[d][r]).join('  ')
  );

  const liBadge = oscLink(linkedInUrl, `${LI_BG}${BOLD} in ${RST} ${WHITE}${BOLD}LinkedIn${RST}`);
  const pfBadge = oscLink(portfolioUrl, `${PF_BG}${BOLD} ◈ ${RST} ${VIOLET}${BOLD}Portfolio${RST}`);
  const boxRow = (text, visLen) =>
    `${VIOLET}${BOLD}  ║${RST}  ${text}${' '.repeat(Math.max(0, 60 - visLen))}${VIOLET}${BOLD}║${RST}`;
  const hostText = `Host: ${os.hostname()}  •  LAN: ${ip}:${PORT}`;
  const hostStyled = `${MUTED}Host:${RST} ${WHITE}${os.hostname()}${RST}  ${MUTED}•${RST}  ${MUTED}LAN:${RST} ${VIOLET}${ip}:${PORT}${RST}`;
  const linkVisLen = ' in  LinkedIn   •    ◈  Portfolio  (Ctrl+Click to open)'.length;

  console.log('');
  console.log(`${VIOLET}${BOLD}  ╔══════════════════════════════════════════════════════════════╗${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}██████╗██████╗ ██╗██████╗  █████╗ ██╗   ██╗${RST}                 ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}██╔═══╝██╔══██╗██║██╔══██╗██╔══██╗╚██╗ ██╔╝${RST}                 ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}█████╗ ██████╔╝██║██║  ██║███████║ ╚████╔╝ ${RST}   ${VIOLET}${BOLD}LAPTOP OS${RST}     ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}██╔══╝ ██╔══██╗██║██║  ██║██╔══██║  ╚██╔╝  ${RST}   ${MUTED}v1.0 // PRO${RST}   ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}██║    ██║  ██║██║██████╔╝██║  ██║   ██║   ${RST}                 ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}╚═╝    ╚═╝  ╚═╝╚═╝╚═════╝ ╚═╝  ╚═╝   ╚═╝   ${RST}                 ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ╠══════════════════════════════════════════════════════════════╣${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${WHITE}${BOLD}◆ WELCOME TO F.R.I.D.A.Y${RST} ${MUTED}•${RST} ${LIME}YOUR LAPTOP. YOUR RULES.${RST}        ${VIOLET}${BOLD}║${RST}`);
  console.log(boxRow(hostStyled, hostText.length));
  console.log(`${VIOLET}${BOLD}  ╠══════════════════════════════════════════════════════════════╣${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${MUTED}ENTER THIS 6-DIGIT PAIRING KEY IN FRIDAY OS APP:${RST}            ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}                                                              ${VIOLET}${BOLD}║${RST}`);
  for (const row of bigRows) {
    console.log(`${VIOLET}${BOLD}  ║${RST}         ${KEY_BG}  ${LIME}${BOLD}${row}${RST}${KEY_BG}  ${RST}         ${VIOLET}${BOLD}║${RST}`);
  }
  console.log(`${VIOLET}${BOLD}  ║${RST}                                                              ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ╠══════════════════════════════════════════════════════════════╣${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${MUTED}Developed by${RST} ${LIME}${BOLD}Santhoshraj${RST}                                    ${VIOLET}${BOLD}║${RST}`);
  console.log(boxRow(`${liBadge}   ${MUTED}•${RST}   ${pfBadge}  ${MUTED}(Ctrl+Click to open)${RST}`, linkVisLen));
  console.log(`${VIOLET}${BOLD}  ╚══════════════════════════════════════════════════════════════╝${RST}`);
  console.log('');
}

server.listen(PORT, '0.0.0.0', () => {
  printBanner(getLanIp());
});
