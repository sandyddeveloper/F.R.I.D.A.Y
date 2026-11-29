"use client";

import React, { useState } from "react";
import { Play, Trash2, Plus, Globe, Cpu } from "lucide-react";
import { api, type AdminState } from "@/lib/api";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Badge } from "@/components/ui/badge";

export function AutomationView({ state, toast }: { state: AdminState | null; toast: (m: string) => void }) {
  const [monName, setMonName] = useState("");
  const [monUrl, setMonUrl] = useState("");
  const [wolName, setWolName] = useState("");
  const [wolMac, setWolMac] = useState("");
  const [feedTitle, setFeedTitle] = useState("");
  const [feedUrl, setFeedUrl] = useState("");

  return (
    <div className="grid gap-4 lg:grid-cols-2">
      {/* Macros & Rules */}
      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2"><Cpu className="h-4 w-4 text-cyan-400" /> Macros &amp; Automation Rules</CardTitle>
          <CardDescription>One-tap phone macros and event-driven automation</CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          {(state?.macros || []).map((m) => (
            <div key={m.id} className="flex items-center justify-between gap-2 rounded-lg border border-[var(--border)] bg-slate-950/60 p-2.5 text-xs">
              <div>
                <div className="font-semibold text-slate-200">{m.name}</div>
                <div className="text-slate-500">{m.action}</div>
              </div>
              <div className="flex gap-1.5">
                <Button size="sm" variant="secondary" onClick={() => api(`/api/macros/${m.id}/run`, { method: "POST" }).then(() => toast(`Ran ${m.name}`))}><Play className="h-3 w-3" /></Button>
                <Button size="sm" variant="ghost" onClick={() => api(`/api/macros/${m.id}`, { method: "DELETE" })}><Trash2 className="h-3 w-3 text-red-400" /></Button>
              </div>
            </div>
          ))}
          {(state?.rules || []).map((r) => (
            <div key={r.id} className="flex items-center justify-between gap-2 rounded-lg border border-[var(--border)] bg-slate-950/60 p-2.5 text-xs">
              <div>
                <div className="font-semibold text-slate-200">{r.name}</div>
                <div className="text-slate-500">{r.trigger} &rarr; {r.action}</div>
              </div>
              <Badge variant={r.enabled ? "ok" : "secondary"}>{r.enabled ? "Active" : "Paused"}</Badge>
            </div>
          ))}
          {!(state?.macros?.length || state?.rules?.length) && (
            <p className="text-xs text-slate-500 py-4 text-center">No macros or rules configured yet.</p>
          )}
        </CardContent>
      </Card>

      {/* Uptime Monitors */}
      <Card>
        <CardHeader>
          <div className="flex items-center justify-between">
            <div>
              <CardTitle className="flex items-center gap-2"><Globe className="h-4 w-4 text-emerald-400" /> Uptime Monitors</CardTitle>
              <CardDescription>Phone periodically pings endpoints</CardDescription>
            </div>
            <Button size="sm" variant="outline" onClick={() => api("/api/monitors/run", { method: "POST" }).then(() => toast("Checking monitors..."))}>Run Now</Button>
          </div>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="flex gap-2">
            <Input value={monName} onChange={(e) => setMonName(e.target.value)} placeholder="Name" />
            <Input value={monUrl} onChange={(e) => setMonUrl(e.target.value)} placeholder="https://..." />
            <Button size="sm" onClick={() => api("/api/monitors", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ name: monName, url: monUrl }) }).then(() => { setMonName(""); setMonUrl(""); toast("Monitor added"); })}><Plus className="h-4 w-4" /></Button>
          </div>
          {(state?.monitors || []).map((m) => (
            <div key={m.id} className="flex items-center justify-between gap-2 rounded-lg border border-[var(--border)] bg-slate-950/60 p-2.5 text-xs">
              <div className="min-w-0">
                <div className="font-semibold text-slate-200 truncate">{m.name}</div>
                <div className="text-slate-500 truncate">{m.url}</div>
              </div>
              <div className="flex items-center gap-2">
                <Badge variant={m.ok ? "ok" : "warn"}>{m.lastStatus || "Pending"}</Badge>
                <Button size="icon" variant="ghost" onClick={() => api(`/api/monitors/${m.id}`, { method: "DELETE" })}><Trash2 className="h-3.5 w-3.5 text-red-400" /></Button>
              </div>
            </div>
          ))}
        </CardContent>
      </Card>

      {/* Wake on LAN */}
      <Card>
        <CardHeader>
          <CardTitle>Wake-on-LAN Targets</CardTitle>
          <CardDescription>Boot sleeping PCs over LAN from your phone</CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="flex gap-2">
            <Input value={wolName} onChange={(e) => setWolName(e.target.value)} placeholder="PC Name" />
            <Input value={wolMac} onChange={(e) => setWolMac(e.target.value)} placeholder="AA:BB:CC:DD:EE:FF" />
            <Button size="sm" onClick={() => api("/api/wol", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ name: wolName, mac: wolMac }) }).then(() => { setWolName(""); setWolMac(""); toast("WOL target added"); })}><Plus className="h-4 w-4" /></Button>
          </div>
          {(state?.wolTargets || []).map((w) => (
            <div key={w.id} className="flex items-center justify-between rounded-lg border border-[var(--border)] bg-slate-950/60 p-2.5 text-xs">
              <div><b>{w.name}</b> <span className="text-slate-500">{w.mac}</span></div>
              <Button size="icon" variant="ghost" onClick={() => api(`/api/wol/${w.id}`, { method: "DELETE" })}><Trash2 className="h-3.5 w-3.5 text-red-400" /></Button>
            </div>
          ))}
        </CardContent>
      </Card>

      {/* RSS Feeds */}
      <Card>
        <CardHeader>
          <div className="flex items-center justify-between">
            <div>
              <CardTitle>RSS News Feeds</CardTitle>
              <CardDescription>Used by Phone News widget &amp; Call Agent</CardDescription>
            </div>
            <Button size="sm" variant="outline" onClick={() => api("/api/news/refresh", { method: "POST" }).then(() => toast("Feeds refreshed"))}>Refresh</Button>
          </div>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="flex gap-2">
            <Input value={feedTitle} onChange={(e) => setFeedTitle(e.target.value)} placeholder="Feed Title" />
            <Input value={feedUrl} onChange={(e) => setFeedUrl(e.target.value)} placeholder="https://.../rss.xml" />
            <Button size="sm" onClick={() => api("/api/feeds", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ title: feedTitle, url: feedUrl }) }).then(() => { setFeedTitle(""); setFeedUrl(""); toast("Feed added"); })}><Plus className="h-4 w-4" /></Button>
          </div>
          {(state?.feeds || []).map((f) => (
            <div key={f.id} className="flex items-center justify-between gap-2 rounded-lg border border-[var(--border)] bg-slate-950/60 p-2.5 text-xs">
              <div className="min-w-0">
                <div className="font-semibold text-slate-200 truncate">{f.title}</div>
                <div className="text-slate-500 truncate">{f.url}</div>
              </div>
              <Button size="icon" variant="ghost" onClick={() => api(`/api/feeds/${f.id}`, { method: "DELETE" })}><Trash2 className="h-3.5 w-3.5 text-red-400" /></Button>
            </div>
          ))}
        </CardContent>
      </Card>
    </div>
  );
}
