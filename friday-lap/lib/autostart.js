const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');
const { getHomeDir } = require('./store');

const WIN_REG_KEY = 'HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run';
const WIN_REG_NAME = 'FridayLapDaemon';

function vbsPath() {
  return path.join(getHomeDir(), 'launch-daemon.vbs');
}

function macPlistPath() {
  return path.join(os.homedir(), 'Library', 'LaunchAgents', 'dev.friday.lap.plist');
}

function linuxServicePath() {
  return path.join(os.homedir(), '.config', 'systemd', 'user', 'friday-lap.service');
}

function enableAutostart(cliPath) {
  const nodeExe = process.execPath;
  if (process.platform === 'win32') {
    const cmd = `""${nodeExe}"" ""${cliPath}"" --daemon`;
    const vbs = `Set WshShell = CreateObject("WScript.Shell")\r\nWshShell.Run "${cmd}", 0, False\r\n`;
    fs.writeFileSync(vbsPath(), vbs);
    execFileSync('reg', ['add', WIN_REG_KEY, '/v', WIN_REG_NAME, '/t', 'REG_SZ', '/d', `wscript.exe "${vbsPath()}"`, '/f']);
    return `Windows login autostart enabled (${WIN_REG_NAME})`;
  }
  if (process.platform === 'darwin') {
    const plistDir = path.dirname(macPlistPath());
    fs.mkdirSync(plistDir, { recursive: true });
    const plist = `<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
  <key>Label</key><string>dev.friday.lap</string>
  <key>ProgramArguments</key><array><string>${nodeExe}</string><string>${cliPath}</string><string>--daemon</string></array>
  <key>RunAtLoad</key><true/>
  <key>KeepAlive</key><true/>
</dict></plist>\n`;
    fs.writeFileSync(macPlistPath(), plist);
    try { execFileSync('launchctl', ['load', macPlistPath()]); } catch { }
    return `macOS LaunchAgent enabled (${macPlistPath()})`;
  }
  const svcDir = path.dirname(linuxServicePath());
  fs.mkdirSync(svcDir, { recursive: true });
  const unit = `[Unit]\nDescription=F.R.I.D.A.Y. Laptop Controller\nAfter=network.target\n\n[Service]\nExecStart=${nodeExe} ${cliPath} --daemon\nRestart=always\n\n[Install]\nWantedBy=default.target\n`;
  fs.writeFileSync(linuxServicePath(), unit);
  try { execFileSync('systemctl', ['--user', 'enable', '--now', 'friday-lap.service']); } catch { }
  return `Linux systemd user service enabled (${linuxServicePath()})`;
}

function disableAutostart() {
  if (process.platform === 'win32') {
    try { execFileSync('reg', ['delete', WIN_REG_KEY, '/v', WIN_REG_NAME, '/f'], { stdio: 'ignore' }); } catch { }
    try { fs.unlinkSync(vbsPath()); } catch { }
    return 'Windows login autostart removed';
  }
  if (process.platform === 'darwin') {
    try { execFileSync('launchctl', ['unload', macPlistPath()], { stdio: 'ignore' }); } catch { }
    try { fs.unlinkSync(macPlistPath()); } catch { }
    return 'macOS LaunchAgent removed';
  }
  try { execFileSync('systemctl', ['--user', 'disable', '--now', 'friday-lap.service'], { stdio: 'ignore' }); } catch { }
  try { fs.unlinkSync(linuxServicePath()); } catch { }
  return 'Linux systemd user service removed';
}

function isAutostartEnabled() {
  if (process.platform === 'win32') return fs.existsSync(vbsPath());
  if (process.platform === 'darwin') return fs.existsSync(macPlistPath());
  return fs.existsSync(linuxServicePath());
}

module.exports = { enableAutostart, disableAutostart, isAutostartEnabled };
