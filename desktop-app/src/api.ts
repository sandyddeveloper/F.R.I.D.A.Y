import { DeployedProject, FsEntry, ServerState } from './types';

export function normalizeBaseUrl(raw: string): string {
  const trimmed = raw.trim().replace(/\/+$/, '');
  if (!trimmed) return '';
  if (trimmed.startsWith('http://') || trimmed.startsWith('https://')) {
    return trimmed;
  }
  const hasPort = /:\d+$/.test(trimmed);
  return `http://${trimmed}${hasPort ? '' : ':8765'}`;
}

export function buildWsUrl(endpoint: string, token: string, clientName: string): string {
  const httpBase = normalizeBaseUrl(endpoint);
  const wsBase = httpBase.replace(/^https:\/\//i, 'wss://').replace(/^http:\/\//i, 'ws://');
  const params = new URLSearchParams({ token, client: clientName });
  return `${wsBase}/ws/shell?${params.toString()}`;
}

async function apiFetch<T>(endpoint: string, path: string, token = '', init?: RequestInit): Promise<T> {
  const base = normalizeBaseUrl(endpoint);
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(init?.headers as Record<string, string> | undefined)
  };
  if (token) headers['X-Server-Token'] = token;

  const res = await fetch(`${base}${path}`, { ...init, headers });
  const data = await res.json();
  if (!res.ok) {
    throw new Error(data?.error || `HTTP ${res.status}`);
  }
  return data as T;
}

export const pocketApi = {
  health: (endpoint: string) =>
    apiFetch<{ ok: boolean; deviceName: string; ip: string; port: number; pureServerMode: boolean }>(
      endpoint,
      '/api/health'
    ),

  requestPair: (endpoint: string, deviceName: string) =>
    apiFetch<{ ok: boolean; requestId: string; expiresAt: number }>(endpoint, '/api/pair/request', '', {
      method: 'POST',
      body: JSON.stringify({ deviceName, platform: 'desktop' })
    }),

  confirmPair: (endpoint: string, requestId: string, code: string) =>
    apiFetch<{ ok: boolean; token: string; deviceId: string; deviceName: string }>(
      endpoint,
      '/api/pair/confirm',
      '',
      {
        method: 'POST',
        body: JSON.stringify({ requestId, code })
      }
    ),

  rootLogin: (endpoint: string, username: string, password: string, deviceName: string) =>
    apiFetch<{ ok: boolean; token: string; deviceId: string; deviceName: string; username: string }>(
      endpoint,
      '/api/auth/login',
      '',
      {
        method: 'POST',
        body: JSON.stringify({ username, password, deviceName, platform: 'desktop' })
      }
    ),

  getState: (endpoint: string, token: string) => apiFetch<ServerState>(endpoint, '/api/state', token),

  updateAppliance: (endpoint: string, token: string, patch: Record<string, unknown>) =>
    apiFetch<ServerState>(endpoint, '/api/appliance', token, {
      method: 'POST',
      body: JSON.stringify(patch)
    }),

  listFiles: (endpoint: string, token: string, path: string) =>
    apiFetch<{ ok: boolean; cwd: string; absPath: string; entries: FsEntry[] }>(
      endpoint,
      `/api/fs/list?path=${encodeURIComponent(path)}`,
      token
    ),

  readFile: (endpoint: string, token: string, path: string) =>
    apiFetch<{ ok: boolean; name: string; path: string; size: number; contentB64: string }>(
      endpoint,
      `/api/fs/read?path=${encodeURIComponent(path)}`,
      token
    ),

  writeFile: (endpoint: string, token: string, path: string, contentB64: string) =>
    apiFetch<{ ok: boolean; path: string; size: number }>(endpoint, '/api/fs/write', token, {
      method: 'POST',
      body: JSON.stringify({ path, contentB64 })
    }),

  mkdir: (endpoint: string, token: string, path: string) =>
    apiFetch<{ ok: boolean; path: string }>(endpoint, '/api/fs/mkdir', token, {
      method: 'POST',
      body: JSON.stringify({ path })
    }),

  deleteFile: (endpoint: string, token: string, path: string) =>
    apiFetch<{ ok: boolean }>(endpoint, `/api/fs/delete?path=${encodeURIComponent(path)}`, token, {
      method: 'DELETE'
    }),

  listProjects: (endpoint: string, token: string) =>
    apiFetch<{ ok: boolean; projects: DeployedProject[] }>(endpoint, '/api/projects', token),

  deployFiles: (
    endpoint: string,
    token: string,
    payload: { name: string; mode: 'static' | 'process'; startCmd: string; port: number; files: Array<{ path: string; contentB64: string }> }
  ) =>
    apiFetch<{ ok: boolean; project: DeployedProject }>(endpoint, '/api/projects/deploy', token, {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  deployZip: (
    endpoint: string,
    token: string,
    payload: { name: string; mode: 'static' | 'process'; startCmd: string; port: number; zipB64: string }
  ) =>
    apiFetch<{ ok: boolean; project: DeployedProject }>(endpoint, '/api/projects/deploy-zip', token, {
      method: 'POST',
      body: JSON.stringify(payload)
    }),

  startProject: (endpoint: string, token: string, name: string) =>
    apiFetch<{ ok: boolean }>(endpoint, `/api/projects/${encodeURIComponent(name)}/start`, token, { method: 'POST' }),

  stopProject: (endpoint: string, token: string, name: string) =>
    apiFetch<{ ok: boolean }>(endpoint, `/api/projects/${encodeURIComponent(name)}/stop`, token, { method: 'POST' }),

  projectLogs: (endpoint: string, token: string, name: string) =>
    apiFetch<{ ok: boolean; logs: string[] }>(endpoint, `/api/projects/${encodeURIComponent(name)}/logs`, token),

  deleteProject: (endpoint: string, token: string, name: string) =>
    apiFetch<{ ok: boolean }>(endpoint, `/api/projects/${encodeURIComponent(name)}`, token, { method: 'DELETE' })
};
