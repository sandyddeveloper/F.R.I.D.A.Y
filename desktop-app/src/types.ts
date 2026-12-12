export interface SavedHost {
  id: string;
  label: string;
  endpoint: string; // e.g. "192.168.1.50:8765" or "https://server.nextbin.sbs"
  token: string;
  deviceName?: string;
  lastConnectedAt?: number;
}

export interface ServerTelemetry {
  ip: string;
  uptimeSec: number;
  cpuPercent: number;
  ramUsedMb: number;
  ramTotalMb: number;
  storageFreeGb: number;
  storageTotalGb: number;
  batteryPercent: number;
  batteryTempC: number;
  isCharging: boolean;
  activeShells: number;
  wakeLockHeld: boolean;
  wifiLockHeld: boolean;
  dndPolicyGranted: boolean;
  dndActive: boolean;
  batteryExempt: boolean;
  pureLauncherEnabled: boolean;
  androidVersion: string;
  model: string;
  arch: string;
}

export interface ServerState {
  ok: boolean;
  telemetry: ServerTelemetry;
  settings: Record<string, string>;
  pairedDevices: Array<{
    id: string;
    name: string;
    platform: string;
    createdAt: number;
    lastSeenAt: number;
  }>;
  activeShells: Array<{
    id: string;
    clientName: string;
    createdAt: number;
  }>;
  logs: Array<{
    id: number;
    ts: number;
    category: string;
    message: string;
  }>;
}

export interface FsEntry {
  name: string;
  path: string;
  isDir: boolean;
  size: number;
  modified: number;
}

export interface DeployedProject {
  name: string;
  mode: 'static' | 'process';
  startCmd: string;
  port: number;
  fileCount: number;
  totalBytes: number;
  deployedAt: number;
  running: boolean;
  sitePath: string;
}

export interface TerminalTab {
  id: string;
  title: string;
  hostId: string;
}

declare global {
  interface Window {
    pocketNodeDesktop?: {
      listHosts: () => Promise<SavedHost[]>;
      saveHosts: (hosts: SavedHost[]) => Promise<boolean>;
      getHostname: () => Promise<string>;
      openLocalFile: () => Promise<{ name: string; size: number; contentB64: string } | null>;
      saveLocalFile: (payload: { defaultName: string; contentB64: string }) => Promise<boolean>;
      openLocalFolder: () => Promise<{ folderName: string; files: Array<{ path: string; contentB64: string }> } | null>;
      openExternal: (url: string) => Promise<void>;
      minimizeWindow: () => Promise<void>;
      maximizeWindow: () => Promise<void>;
      closeWindow: () => Promise<void>;
    };
  }
}
