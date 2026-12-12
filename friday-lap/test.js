const assert = require('assert');
const http = require('http');
const path = require('path');
const { spawn, execFileSync } = require('child_process');

const cliPath = path.join(__dirname, 'bin', 'friday.js');
execFileSync(process.execPath, ['--check', cliPath], { stdio: 'inherit' });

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

function stripAnsi(s) {
  return s.replace(/\x1b\]8;;.*?\x07/g, '').replace(/\x1b\[[0-9;]*m/g, '');
}

function decodePairCode(stdout) {
  const lines = stripAnsi(stdout).split(/\r?\n/);
  const rows = [];
  for (const line of lines) {
    const idx = line.indexOf('║');
    const lastIdx = line.lastIndexOf('║');
    if (idx === -1 || lastIdx <= idx + 50) continue;
    const mid = line.slice(idx + 12, idx + 52);
    if (mid.includes('█') && /^[█ ]{40}$/.test(mid)) rows.push(mid);
  }
  assert(rows.length >= 5, `Expected 5 big-digit rows, got ${rows.length}. Lines with block:\n${lines.filter(l => l.includes('█')).join('\n')}`);
  const r5 = rows.slice(-5);
  let code = '';
  for (let i = 0; i < 6; i++) {
    const start = i * 7;
    const glyph = r5.map((r) => (r.slice(start, start + 5) + '     ').slice(0, 5));
    const match = Object.keys(BIG_DIGITS).find((d) =>
      BIG_DIGITS[d].every((pat, idx) => pat === glyph[idx])
    );
    assert(match, `Failed to decode digit ${i}: ${JSON.stringify(glyph)}`);
    code += match;
  }
  return code;
}

function request(port, method, urlPath, headers = {}, body = null) {
  return new Promise((resolve, reject) => {
    const req = http.request({ host: '127.0.0.1', port, path: urlPath, method, headers }, (res) => {
      let data = '';
      res.on('data', (c) => (data += c));
      res.on('end', () => {
        try { resolve({ status: res.statusCode, json: JSON.parse(data) }); }
        catch { resolve({ status: res.statusCode, raw: data }); }
      });
    });
    req.on('error', reject);
    if (body) req.write(JSON.stringify(body));
    req.end();
  });
}

(async () => {
  const port = 19876 + Math.floor(Math.random() * 1000);
  const child = spawn(process.execPath, [cliPath], {
    env: { ...process.env, FRIDAY_LAP_PORT: String(port) },
    stdio: ['ignore', 'pipe', 'pipe']
  });

  let stdout = '';
  const code = await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('Timed out waiting for banner')), 5000);
    child.stdout.on('data', (chunk) => {
      stdout += chunk.toString();
      if (stdout.includes('Developed by') && stdout.includes('Ctrl+Click')) {
        clearTimeout(timer);
        try { resolve(decodePairCode(stdout)); } catch (e) { reject(e); }
      }
    });
    child.on('exit', (c) => {
      clearTimeout(timer);
      reject(new Error(`friday.js exited early with code ${c}`));
    });
  });

  try {
    const ping = await request(port, 'GET', '/api/ping');
    assert.strictEqual(ping.status, 200);
    assert.strictEqual(ping.json.ok, true);
    assert.strictEqual(ping.json.port, port);

    const unauth = await request(port, 'GET', '/api/files');
    assert.strictEqual(unauth.status, 401);

    const badPair = await request(port, 'POST', '/api/pair', { 'Content-Type': 'application/json' }, { code: '000000' });
    assert.strictEqual(badPair.status, 401);

    const goodPair = await request(port, 'POST', '/api/pair', { 'Content-Type': 'application/json' }, { code });
    assert.strictEqual(goodPair.status, 200);
    assert.strictEqual(goodPair.json.ok, true);
    assert(goodPair.json.token, 'Expected auth token on valid pair');

    const files = await request(port, 'GET', '/api/files', { 'X-Lap-Token': goodPair.json.token });
    assert.strictEqual(files.status, 200);
    assert.strictEqual(files.json.ok, true);
    assert(Array.isArray(files.json.entries));

    console.log(`FRIDAY_LAP_TEST_OK (port=${port}, code=${code})`);
  } finally {
    child.kill();
  }
})().catch((err) => {
  console.error(err);
  process.exit(1);
});
