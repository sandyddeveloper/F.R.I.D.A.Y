const fs = require('fs');
const os = require('os');
const path = require('path');
const crypto = require('crypto');

const THIRTY_DAYS_MS = 30 * 24 * 60 * 60 * 1000;

function getHomeDir() {
  const dir = process.env.FRIDAY_LAP_HOME || path.join(os.homedir(), '.friday-lap');
  fs.mkdirSync(dir, { recursive: true });
  return dir;
}

function authPath() { return path.join(getHomeDir(), 'auth.json'); }
function daemonJsonPath() { return path.join(getHomeDir(), 'daemon.json'); }
function logPath() { return path.join(getHomeDir(), 'daemon.log'); }

function loadAuth() {
  const fp = authPath();
  if (!fs.existsSync(fp)) return [];
  try {
    const raw = JSON.parse(fs.readFileSync(fp, 'utf8'));
    if (!Array.isArray(raw)) return [];
    const now = Date.now();
    const valid = raw.filter((item) =>
      item && typeof item.token === 'string' && (!item.expiresAt || item.expiresAt > now)
    );
    if (valid.length !== raw.length) {
      fs.writeFileSync(fp, JSON.stringify(valid, null, 2));
    }
    return valid;
  } catch {
    return [];
  }
}

function saveAuth(list) {
  fs.writeFileSync(authPath(), JSON.stringify(list, null, 2));
}

function issueToken(deviceName = 'Friday OS', permanent = false) {
  const now = Date.now();
  const entry = {
    token: 'LAP-' + crypto.randomBytes(16).toString('hex'),
    deviceName: String(deviceName || 'Friday OS'),
    createdAt: now,
    expiresAt: permanent ? 0 : now + THIRTY_DAYS_MS
  };
  const list = loadAuth();
  list.push(entry);
  saveAuth(list);
  return entry;
}

function getTokenInfo(token) {
  const tok = String(token || '').trim();
  if (!tok) return null;
  const entry = loadAuth().find((x) => x.token === tok);
  if (!entry) return null;
  const daysRemaining = entry.expiresAt
    ? Math.max(0, Math.ceil((entry.expiresAt - Date.now()) / (24 * 60 * 60 * 1000)))
    : null;
  return { ...entry, permanent: !entry.expiresAt, daysRemaining };
}

function revokeAll() {
  saveAuth([]);
}

function readDaemonInfo() {
  try {
    return JSON.parse(fs.readFileSync(daemonJsonPath(), 'utf8'));
  } catch {
    return null;
  }
}

function writeDaemonInfo(info) {
  fs.writeFileSync(daemonJsonPath(), JSON.stringify(info, null, 2));
}

function removeDaemonInfo() {
  try { fs.unlinkSync(daemonJsonPath()); } catch { }
}

module.exports = {
  THIRTY_DAYS_MS,
  getHomeDir,
  logPath,
  loadAuth,
  issueToken,
  getTokenInfo,
  revokeAll,
  readDaemonInfo,
  writeDaemonInfo,
  removeDaemonInfo
};
