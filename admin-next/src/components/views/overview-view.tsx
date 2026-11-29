"use client";

import React from "react";
import { Battery, Cpu, HardDrive, Wifi, Flashlight, VolumeX, Play, Bell, Volume2 } from "lucide-react";
import { api, type AdminState } from "@/lib/api";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";

export function OverviewView({ state, toast }: { state: AdminState | null; toast: (m: string) => void }) {
  const t = state?.telemetry || {};
  const s = state?.sensors || {};
  const a = state?.audio || {};
  const ramPct = t.ramTotalMb ? Math.round(((t.ramUsedMb || 0) / t.ramTotalMb) * 100) : 0;
  const storagePct = t.storageTotalGb ? Math.round((((t.storageTotalGb || 0) - (t.storageFreeGb || 0)) / t.storageTotalGb) * 100) : 0;

  return (
    <div className="space-y-5">
      {/* KPI Cards */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Card>
          <CardHeader className="flex-row items-center justify-between pb-2">
            <CardDescription>Battery &amp; Thermal</CardDescription>
            <Battery className="h-4 w-4 text-cyan-400" />
          </CardHeader>
          <CardContent>
            <div className="text-2xl font-bold">{t.batteryPct ?? "--"}%</div>
            <p className="text-xs text-slate-400 mt-1">{t.charging ? "Charging" : "Discharging"} · {t.tempC ?? "--"}°C</p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="flex-row items-center justify-between pb-2">
            <CardDescription>Memory (RAM)</CardDescription>
            <Cpu className="h-4 w-4 text-emerald-400" />
          </CardHeader>
          <CardContent>
            <div className="text-2xl font-bold">{ramPct}%</div>
            <p className="text-xs text-slate-400 mt-1">{t.ramUsedMb ?? 0} / {t.ramTotalMb ?? 0} MB</p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="flex-row items-center justify-between pb-2">
            <CardDescription>Storage Used</CardDescription>
            <HardDrive className="h-4 w-4 text-amber-400" />
          </CardHeader>
          <CardContent>
            <div className="text-2xl font-bold">{storagePct}%</div>
            <p className="text-xs text-slate-400 mt-1">{t.storageFreeGb ?? 0} GB free of {t.storageTotalGb ?? 0} GB</p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader className="flex-row items-center justify-between pb-2">
            <CardDescription>Network &amp; SSH</CardDescription>
            <Wifi className="h-4 w-4 text-cyan-400" />
          </CardHeader>
          <CardContent>
            <div className="text-2xl font-bold">{t.wifiConnected ? `${t.wifiRssi ?? 0} dBm` : "Offline"}</div>
            <p className="text-xs text-slate-400 mt-1 truncate">{t.ip || "127.0.0.1"}:{t.port || 8765}</p>
          </CardContent>
        </Card>
      </div>

      {/* Quick Hardware Controls + Active App */}
      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>Instant Hardware Controls</CardTitle>
            <CardDescription>Direct control over phone flashlight, media, ringer &amp; volume</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
              <Button variant={s.torchOn ? "default" : "secondary"} onClick={() => api("/api/hw/torch", { method: "POST", body: "{}" }).then(() => toast("Torch toggled"))}>
                <Flashlight className="h-4 w-4" /> Torch
              </Button>
              <Button variant={a.mediaMuted ? "destructive" : "secondary"} onClick={() => api("/api/hw/mute", { method: "POST" }).then(() => toast("Mute toggled"))}>
                <VolumeX className="h-4 w-4" /> {a.mediaMuted ? "Muted" : "Mute"}
              </Button>
              <Button variant="secondary" onClick={() => api("/api/hw/media", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ action: "play_pause" }) }).then(() => toast("Media toggled"))}>
                <Play className="h-4 w-4" /> Play/Pause
              </Button>
              <Button variant="secondary" onClick={() => api("/api/hw/beep", { method: "POST" }).then(() => toast("Pinged phone"))}>
                <Bell className="h-4 w-4" /> Ping
              </Button>
            </div>
            <div className="space-y-1.5">
              <div className="flex justify-between text-xs text-slate-400">
                <span className="flex items-center gap-1.5"><Volume2 className="h-3.5 w-3.5" /> Phone Media Volume</span>
                <span className="font-semibold text-cyan-300">{a.mediaVol ?? 0}%</span>
              </div>
              <input
                type="range"
                min={0}
                max={100}
                value={a.mediaVol ?? 50}
                onChange={(e) => api("/api/hw/volume", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ percent: Number(e.target.value) }) })}
                className="w-full accent-[var(--primary)] cursor-pointer"
              />
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Live Sensors &amp; Monitors</CardTitle>
            <CardDescription>Active foreground app: <span className="text-slate-200">{t.fgApp || "Unknown"}</span></CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="flex flex-wrap gap-2">
              <Badge>Lux: {s.lux ?? "--"}</Badge>
              <Badge variant={s.near ? "warn" : "secondary"}>Proximity: {s.near ? "Near" : "Far"}</Badge>
              <Badge variant={t.wakeLock ? "ok" : "secondary"}>WakeLock: {t.wakeLock ? "Held" : "Off"}</Badge>
              <Badge variant={t.termuxSshUp ? "ok" : "warn"}>Termux SSH: {t.termuxSshUp ? "Online" : "Down"}</Badge>
            </div>
            <div className="space-y-1.5 pt-1">
              <div className="text-xs font-medium text-slate-400">Dashboard Pages ({state?.pages?.length || 0})</div>
              <div className="flex flex-wrap gap-1.5">
                {(state?.pages || []).map((p) => (
                  <Button
                    key={p.id}
                    size="sm"
                    variant="outline"
                    onClick={() => api(`/api/goto/${encodeURIComponent(p.id)}`, { method: "POST" }).then(() => toast(`Switched phone to ${p.title}`))}
                  >
                    {p.title}
                  </Button>
                ))}
              </div>
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
