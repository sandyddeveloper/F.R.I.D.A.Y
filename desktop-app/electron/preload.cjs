const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('pocketNodeDesktop', {
  listHosts: () => ipcRenderer.invoke('hosts:list'),
  saveHosts: (hosts) => ipcRenderer.invoke('hosts:save', hosts),
  getHostname: () => ipcRenderer.invoke('system:hostname'),
  openLocalFile: () => ipcRenderer.invoke('dialog:openFile'),
  saveLocalFile: (payload) => ipcRenderer.invoke('dialog:saveFile', payload),
  openLocalFolder: () => ipcRenderer.invoke('dialog:openFolder'),
  openExternal: (url) => ipcRenderer.invoke('shell:openExternal', url),
  minimizeWindow: () => ipcRenderer.invoke('win:minimize'),
  maximizeWindow: () => ipcRenderer.invoke('win:maximize'),
  closeWindow: () => ipcRenderer.invoke('win:close')
});
