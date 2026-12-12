const { app, BrowserWindow, ipcMain, dialog, shell } = require('electron');
const path = require('path');
const fs = require('fs');
const os = require('os');

const HOSTS_FILE = () => path.join(app.getPath('userData'), 'hosts.json');

function readHosts() {
  try {
    const file = HOSTS_FILE();
    if (!fs.existsSync(file)) return [];
    return JSON.parse(fs.readFileSync(file, 'utf-8'));
  } catch {
    return [];
  }
}

function writeHosts(hosts) {
  const file = HOSTS_FILE();
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(hosts, null, 2), 'utf-8');
}

function createWindow() {
  const win = new BrowserWindow({
    width: 1400,
    height: 880,
    minWidth: 1060,
    minHeight: 700,
    backgroundColor: '#06070a',
    frame: false,
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  const devUrl = process.env.VITE_DEV_SERVER_URL;
  if (devUrl) {
    win.loadURL(devUrl);
  } else {
    win.loadFile(path.join(__dirname, '..', 'dist', 'index.html'));
  }
}

app.whenReady().then(() => {
  ipcMain.handle('hosts:list', () => readHosts());
  ipcMain.handle('hosts:save', (_e, hosts) => {
    writeHosts(hosts);
    return true;
  });
  ipcMain.handle('system:hostname', () => os.hostname());
  ipcMain.handle('dialog:openFile', async () => {
    const res = await dialog.showOpenDialog({ properties: ['openFile'] });
    if (res.canceled || res.filePaths.length === 0) return null;
    const filePath = res.filePaths[0];
    const buf = fs.readFileSync(filePath);
    return {
      name: path.basename(filePath),
      size: buf.length,
      contentB64: buf.toString('base64')
    };
  });
  ipcMain.handle('dialog:saveFile', async (_e, { defaultName, contentB64 }) => {
    const res = await dialog.showSaveDialog({ defaultPath: defaultName });
    if (res.canceled || !res.filePath) return false;
    fs.writeFileSync(res.filePath, Buffer.from(contentB64, 'base64'));
    return true;
  });

  ipcMain.handle('dialog:openFolder', async () => {
    const res = await dialog.showOpenDialog({ properties: ['openDirectory'] });
    if (res.canceled || res.filePaths.length === 0) return null;
    const rootDir = res.filePaths[0];
    const skip = new Set(['node_modules', '.git', '.gradle', 'build', 'release']);
    const files = [];
    const walk = (dir) => {
      for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
        if (skip.has(entry.name)) continue;
        const full = path.join(dir, entry.name);
        if (entry.isDirectory()) {
          walk(full);
        } else if (entry.isFile()) {
          const stat = fs.statSync(full);
          if (stat.size <= 15 * 1024 * 1024) {
            files.push({
              path: path.relative(rootDir, full).replace(/\\/g, '/'),
              contentB64: fs.readFileSync(full).toString('base64')
            });
          }
        }
      }
    };
    walk(rootDir);
    return { folderName: path.basename(rootDir), files };
  });

  ipcMain.handle('shell:openExternal', (_e, url) => shell.openExternal(url));

  ipcMain.handle('win:minimize', (e) => {
    BrowserWindow.fromWebContents(e.sender)?.minimize();
  });
  ipcMain.handle('win:maximize', (e) => {
    const w = BrowserWindow.fromWebContents(e.sender);
    if (w) {
      if (w.isMaximized()) w.unmaximize();
      else w.maximize();
    }
  });
  ipcMain.handle('win:close', (e) => {
    BrowserWindow.fromWebContents(e.sender)?.close();
  });

  createWindow();

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
