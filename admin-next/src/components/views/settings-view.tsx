"use client";

import React, { useEffect, useState } from "react";
import { Shield, Terminal, Save, Trash2, Cloud } from "lucide-react";
import { api, type AdminState } from "@/lib/api";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input, Select } from "@/components/ui/input";
import { Switch } from "@/components/ui/badge";

export function SettingsView({ state, toast }: { state: AdminState | null; toast: (m: string) => void }) {
  const s = state?.settings || {};
  const [reqPair, setReqPair] = useState(s.require_pairing !== "0");
  const [pinEnabled, setPinEnabled] = useState(s.pin_enabled === "1");
  const [pin, setPin] = useState(s.pin || "1234");
  const [remoteUrl, setRemoteUrl] = useState(s.remote_url || "");
  const [relayOn, setRelayOn] = useState(s.relay_enabled === "1");
  const [relayUrl, setRelayUrl] = useState(s.relay_url || "");
  const [proxLock, setProxLock] = useState(s.presence_auto_lock === "1");
  const [proxProfile, setProxProfile] = useState(s.presence_arrive_profile || "coding");
  const [proxBt, setProxBt] = useState(s.presence_bt_device || "");
  const [keepOn, setKeepOn] = useState(s.keep_screen_on !== "0");
  const [city, setCity] = useState(s.weather_city || "");

  useEffect(() => {
    if (!state?.settings) return;
    const x = state.settings;
    setReqPair(x.require_pairing !== "0");
    setPinEnabled(x.pin_enabled === "1");
    setPin(x.pin || "1234");
    setRemoteUrl(x.remote_url || "");
    setRelayOn(x.relay_enabled === "1");
    setRelayUrl(x.relay_url || "");
    setProxLock(x.presence_auto_lock === "1");
    setProxProfile(x.presence_arrive_profile || "coding");
    setProxBt(x.presence_bt_device || "");
    setKeepOn(x.keep_screen_on !== "0");
    setCity(x.weather_city || "");
  }, [state?.settings]);

  const saveAll = async () => {
    await api("/api/settings", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        require_pairing: reqPair ? "1" : "0",
        pin_enabled: pinEnabled ? "1" : "0",
        pin,
        remote_url: remoteUrl.trim(),
        relay_enabled: relayOn ? "1" : "0",
        relay_url: relayUrl.trim(),
        presence_auto_lock: proxLock ? "1" : "0",
        presence_arrive_profile: proxProfile,
        presence_bt_device: proxBt.trim(),
        keep_screen_on: keepOn ? "1" : "0",
        weather_city: city.trim(),
      }),
    });
    toast("Security, Relay & System settings saved!");
  };

  return (
    <div className="space-y-5">
      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2"><Shield className="h-4 w-4 text-cyan-400" /> Security, Pairing &amp; Proximity</CardTitle>
            <CardDescription>Zero-trust 6-digit pairing, Admin PIN &amp; Walk-Away Auto-Lock</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <Switch label="Require 6-Digit Pairing Gate" checked={reqPair} onCheckedChange={setReqPair} />
            <Switch label="Require Admin PIN" checked={pinEnabled} onCheckedChange={setPinEnabled} />
            <div className="grid gap-2 sm:grid-cols-2">
              <Input value={pin} onChange={(e) => setPin(e.target.value)} placeholder="Admin PIN (1234)" />
              <Input value={city} onChange={(e) => setCity(e.target.value)} placeholder="Weather City" />
            </div>
            <Switch label="Proximity Walk-Away Auto-Lock" checked={proxLock} onCheckedChange={setProxLock} />
            <div className="grid gap-2 sm:grid-cols-2">
              <Select value={proxProfile} onChange={(e) => setProxProfile(e.target.value)}>
                <option value="coding">Arrive Scene: Coding</option>
                <option value="music">Arrive Scene: Music</option>
                <option value="meeting">Arrive Scene: Meeting</option>
                <option value="night">Arrive Scene: Night</option>
                <option value="none">Arrive Scene: None</option>
              </Select>
              <Input value={proxBt} onChange={(e) => setProxBt(e.target.value)} placeholder="Nearby BT Name (optional)" />
            </div>
            <Switch label="Keep Phone Screen Awake" checked={keepOn} onCheckedChange={setKeepOn} />
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2"><Cloud className="h-4 w-4 text-emerald-400" /> Anywhere Relay &amp; Termux Server</CardTitle>
            <CardDescription>Global E2E encrypted relay access &amp; 24/7 Termux SSH</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <Switch label="Connect to Self-Host Relay (4G/5G Global Access)" checked={relayOn} onCheckedChange={setRelayOn} />
            <Input value={relayUrl} onChange={(e) => setRelayUrl(e.target.value)} placeholder="https://your-relay.example.com" />
            <Input value={remoteUrl} onChange={(e) => setRemoteUrl(e.target.value)} placeholder="Tailscale / Tunnel Remote URL (optional)" />
            <div className="text-xs text-slate-400">
              Relay Room: <code className="text-cyan-300">{s.relay_room || "--"}</code>
            </div>
            <div className="flex flex-wrap gap-2 pt-1">
              <Button size="sm" variant="secondary" onClick={() => api("/api/hw/ensure-ssh", { method: "POST" }).then(() => toast("Started Termux SSH + Ollama"))}>
                <Terminal className="h-3.5 w-3.5" /> Start Termux SSH &amp; AI
              </Button>
              <Button size="sm" variant="outline" onClick={() => api("/api/apps/launch", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ pkg: "com.termux" }) })}>
                Open Termux
              </Button>
            </div>
          </CardContent>
        </Card>
      </div>

      <div className="flex justify-end">
        <Button onClick={saveAll}><Save className="h-4 w-4" /> Save All Security &amp; System Settings</Button>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Paired Laptops &amp; Browsers ({state?.pairedDevices?.length || 0})</CardTitle>
          <CardDescription>Cryptographically authorized devices via 6-digit confirmation</CardDescription>
        </CardHeader>
        <CardContent className="space-y-2">
          {(state?.pairedDevices || []).map((d) => (
            <div key={d.id} className="flex items-center justify-between rounded-lg border border-[var(--border)] bg-slate-950/60 p-3 text-sm">
              <div>
                <span className="font-semibold text-slate-200">{d.name}</span>
                <span className="text-xs text-slate-400 ml-2">({d.platform}) · {d.remoteIp || "Paired"}</span>
              </div>
              <Button size="sm" variant="destructive" onClick={() => api(`/api/pair/devices/${encodeURIComponent(d.id)}`, { method: "DELETE" }).then(() => toast("Device revoked"))}>
                <Trash2 className="h-3.5 w-3.5" /> Revoke
              </Button>
            </div>
          ))}
          {!(state?.pairedDevices?.length) && (
            <p className="text-xs text-slate-500 py-4 text-center">No paired devices yet. Run <code>friday connect</code> on your laptop.</p>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
