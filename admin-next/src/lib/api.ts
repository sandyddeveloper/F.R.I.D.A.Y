/* F.R.I.D.A.Y. Admin API Client with WebCrypto AES-256-GCM E2E Relay support */

export interface AdminState {
  telemetry?: {
    deviceName?: string;
    ip?: string;
    port?: number;
    url?: string;
    adminUrl?: string;
    batteryPct?: number;
    charging?: boolean;
    tempC?: number;
    wifiRssi?: number;
    wifiConnected?: boolean;
    uptimeSec?: number;
    ramUsedMb?: number;
    ramTotalMb?: number;
    storageFreeGb?: number;
    storageTotalGb?: number;
    fgApp?: string;
    termuxSshUp?: boolean;
    wakeLock?: boolean;
    wifiLock?: boolean;
  };
  sensors?: {
    hasTorch?: boolean;
    torchOn?: boolean;
    lux?: number;
    near?: boolean;
    accel?: string;
  };
  audio?: {
    mediaVol?: number;
    mediaMuted?: boolean;
  };
  settings?: Record<string, string>;
  pages?: Array<{
    id: string;
    title: string;
    widgets: Array<{ id: string; type: string; x: number; y: number; w: number; h: number; title: string; opts?: Record<string, unknown> }>;
  }>;
  pairedDevices?: Array<{ id: string; name: string; platform: string; remoteIp?: string }>;
  macros?: Array<{ id: number; name: string; action: string }>;
  rules?: Array<{ id: number; name: string; trigger: string; action: string; enabled: boolean }>;
  monitors?: Array<{ id: number; name: string; url: string; lastStatus?: number; ok?: boolean }>;
  wolTargets?: Array<{ id: number; name: string; mac: string; ip?: string }>;
  feeds?: Array<{ id: number; title: string; url: string }>;
  notes?: Array<{ id: number; title: string; body: string; pinned?: boolean }>;
  checklists?: Array<{ id: number; text: string; done?: boolean }>;
  clipboard?: Array<{ id: number; content: string; source?: string }>;
  relay?: { enabled?: boolean; connected?: boolean; url?: string; room?: string };
}

function getRelayBase(): string {
  const m = window.location.pathname.match(/^(\/r\/[^/]+)/);
  return m ? m[1] : "";
}

export function isRelaySession(): boolean {
  return Boolean(getRelayBase());
}

export function getToken(): string {
  return localStorage.getItem("pb_token") || "";
}

export function getPin(): string {
  return localStorage.getItem("pb_pin") || "";
}

export function getDevId(): string {
  return localStorage.getItem("pb_dev_id") || "";
}

export function setAuthCreds(token: string, devId?: string) {
  if (token) localStorage.setItem("pb_token", token);
  if (devId) localStorage.setItem("pb_dev_id", devId);
}

export function setPinCred(pin: string) {
  if (pin) localStorage.setItem("pb_pin", pin);
}

export function clearAuthCreds() {
  localStorage.removeItem("pb_token");
  localStorage.removeItem("pb_dev_id");
  localStorage.removeItem("pb_pin");
}

async function deriveE2eKey(token: string): Promise<CryptoKey> {
  const raw = new TextEncoder().encode(token);
  const hash = await crypto.subtle.digest("SHA-256", raw);
  return crypto.subtle.importKey("raw", hash, { name: "AES-GCM" }, false, ["encrypt", "decrypt"]);
}

function toB64(bytes: Uint8Array): string {
  let s = "";
  for (let i = 0; i < bytes.length; i++) s += String.fromCharCode(bytes[i]);
  return btoa(s);
}

function fromB64(b64: string): Uint8Array {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

async function e2eFetch(path: string, init: RequestInit = {}): Promise<Response> {
  const token = getToken();
  const pin = getPin();
  const devId = getDevId();
  const base = getRelayBase();
  if (!base || !token || !devId || !crypto?.subtle) {
    const headers: Record<string, string> = { ...(init.headers as Record<string, string> || {}) };
    if (token) headers["X-PhoneBox-Token"] = token;
    if (pin) headers["X-PhoneBox-Pin"] = pin;
    return fetch(base + path, { ...init, headers });
  }
  const key = await deriveE2eKey(token);
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const inner = JSON.stringify({
    method: (init.method || "GET").toUpperCase(),
    path,
    body: typeof init.body === "string" ? init.body : "",
  });
  const ct = new Uint8Array(
    await crypto.subtle.encrypt({ name: "AES-GCM", iv }, key, new TextEncoder().encode(inner))
  );
  const res = await fetch(`${base}/_e2e`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ devId, iv: toB64(iv), ct: toB64(ct) }),
  });
  const env = await res.json();
  if (!env.iv || !env.ct) return new Response(JSON.stringify(env), { status: res.status });
  const decIv = fromB64(env.iv);
  const decCt = fromB64(env.ct);
  const ptBuf = await crypto.subtle.decrypt(
    { name: "AES-GCM", iv: decIv.buffer as ArrayBuffer },
    key,
    decCt.buffer as ArrayBuffer
  );
  const parsed = JSON.parse(new TextDecoder().decode(ptBuf));
  return new Response(parsed.body || "{}", {
    status: parsed.status || 200,
    headers: { "Content-Type": parsed.contentType || "application/json" },
  });
}

export async function api<T = Record<string, unknown>>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await e2eFetch(path, init);
  if (res.status === 401) {
    const err = new Error("UNAUTHORIZED") as Error & { status?: number };
    err.status = 401;
    throw err;
  }
  const txt = await res.text();
  try {
    return JSON.parse(txt) as T;
  } catch {
    return { raw: txt } as unknown as T;
  }
}

export function subscribeEvents(
  onState: (s: AdminState) => void,
  onStatus: (online: boolean) => void
): () => void {
  const base = getRelayBase();
  const token = getToken();
  const pin = getPin();
  const qs = token ? `?token=${encodeURIComponent(token)}` : (pin ? `?pin=${encodeURIComponent(pin)}` : "");
  const url = `${base}/api/events${qs}`;
  let es: EventSource | null = null;
  let closed = false;
  let timer: ReturnType<typeof setTimeout> | null = null;

  const connect = () => {
    if (closed) return;
    es = new EventSource(url);
    es.onopen = () => onStatus(true);
    es.addEventListener("state", (ev) => {
      try {
        onState(JSON.parse((ev as MessageEvent).data));
        onStatus(true);
      } catch {}
    });
    es.onerror = () => {
      onStatus(false);
      es?.close();
      if (!closed) timer = setTimeout(connect, 2500);
    };
  };
  connect();

  return () => {
    closed = true;
    if (timer) clearTimeout(timer);
    es?.close();
  };
}
