"use client";

import React, { useEffect, useState } from "react";
import { Smartphone, Clipboard, Volume2, Keyboard, Bell, ExternalLink } from "lucide-react";
import { api, type AdminState } from "@/lib/api";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

interface AppItem {
  pkg: string;
  label: string;
}

interface PhoneNotif {
  key: string;
  app?: string;
  title?: string;
  text?: string;
}

export function ControlsView({ state, toast }: { state: AdminState | null; toast: (m: string) => void }) {
  const [apps, setApps] = useState<AppItem[]>([]);
  const [appQuery, setAppQuery] = useState("");
  const [clipText, setClipText] = useState("");
  const [ttsText, setTtsText] = useState("");
  const [typeText, setTypeText] = useState("");
  const [notifs, setNotifs] = useState<PhoneNotif[]>([]);

  useEffect(() => {
    api<{ apps: AppItem[] }>("/api/apps").then((r) => setApps(r.apps || [])).catch(() => {});
    api<{ items: PhoneNotif[] }>("/api/phone-notifications").then((r) => setNotifs(r.items || [])).catch(() => {});
  }, []);

  const filteredApps = apps
    .filter((a) => (a.label + a.pkg).toLowerCase().includes(appQuery.toLowerCase()))
    .slice(0, 24);

  return (
    <div className="space-y-5">
      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2"><Clipboard className="h-4 w-4 text-cyan-400" /> Clipboard, Speak &amp; Remote Input</CardTitle>
            <CardDescription>Push clipboard text, speak via phone TTS, or inject accessibility input</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            <div className="flex gap-2">
              <Input value={clipText} onChange={(e) => setClipText(e.target.value)} placeholder="Push text to phone clipboard..." />
              <Button onClick={() => api("/api/clipboard", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ content: clipText, source: "admin", copyToDevice: true }) }).then(() => { setClipText(""); toast("Clipboard pushed"); })}>
                Push
              </Button>
            </div>
            <div className="flex gap-2">
              <Input value={ttsText} onChange={(e) => setTtsText(e.target.value)} placeholder="Speak aloud on phone (TTS)..." />
              <Button variant="secondary" onClick={() => api("/api/hw/tts", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ text: ttsText }) }).then(() => { setTtsText(""); toast("Speaking on phone"); })}>
                <Volume2 className="h-4 w-4" /> Speak
              </Button>
            </div>
            <div className="flex gap-2">
              <Input value={typeText} onChange={(e) => setTypeText(e.target.value)} placeholder="Type text via Accessibility..." />
              <Button variant="secondary" onClick={() => api("/api/a11y/type", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ text: typeText }) }).then(() => { setTypeText(""); toast("Typed on phone"); })}>
                <Keyboard className="h-4 w-4" /> Type
              </Button>
            </div>
            <div className="flex flex-wrap gap-2 pt-1">
              {(["back", "home", "recents", "notifications"] as const).map((g) => (
                <Button key={g} size="sm" variant="outline" onClick={() => api("/api/a11y/global", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ action: g }) })}>
                  {g.toUpperCase()}
                </Button>
              ))}
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div className="flex items-center justify-between">
              <div>
                <CardTitle className="flex items-center gap-2"><Bell className="h-4 w-4 text-emerald-400" /> Live Phone Notifications</CardTitle>
                <CardDescription>Active mails, WhatsApp &amp; system alerts ({notifs.length})</CardDescription>
              </div>
              <Button size="sm" variant="outline" onClick={() => api<{ items: PhoneNotif[] }>("/api/phone-notifications").then((r) => setNotifs(r.items || []))}>
                Refresh
              </Button>
            </div>
          </CardHeader>
          <CardContent className="max-h-60 overflow-y-auto space-y-2">
            {notifs.map((n) => (
              <div key={n.key} className="flex items-start justify-between gap-2 rounded-lg border border-[var(--border)] bg-slate-950/60 p-2.5 text-xs">
                <div className="min-w-0">
                  <div className="font-semibold text-slate-200 truncate">{n.title || n.app}</div>
                  <div className="text-slate-400 line-clamp-2">{n.text}</div>
                </div>
                <Button size="sm" variant="ghost" onClick={() => api("/api/phone-notifications/dismiss", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ key: n.key }) }).then(() => setNotifs(notifs.filter((x) => x.key !== n.key)))}>
                  Dismiss
                </Button>
              </div>
            ))}
            {notifs.length === 0 && <div className="text-xs text-slate-500 py-6 text-center">No active notifications (or enable Notification Access on phone).</div>}
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle className="flex items-center gap-2"><Smartphone className="h-4 w-4 text-cyan-400" /> Installed Android Apps ({apps.length})</CardTitle>
              <CardDescription>Tap any app to launch it remotely on your phone</CardDescription>
            </div>
            <Input className="max-w-xs" value={appQuery} onChange={(e) => setAppQuery(e.target.value)} placeholder="Search apps..." />
          </div>
        </CardHeader>
        <CardContent className="grid gap-2 sm:grid-cols-2 lg:grid-cols-4">
          {filteredApps.map((a) => (
            <button
              key={a.pkg}
              onClick={() => api("/api/apps/launch", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ pkg: a.pkg }) }).then(() => toast(`Launched ${a.label}`))}
              className="flex items-center justify-between gap-2 rounded-lg border border-[var(--border)] bg-slate-950/50 p-2.5 text-left hover:border-cyan-400/40 cursor-pointer"
            >
              <div className="min-w-0">
                <div className="text-xs font-semibold text-slate-200 truncate">{a.label}</div>
                <div className="text-[10px] text-slate-500 truncate">{a.pkg}</div>
              </div>
              <ExternalLink className="h-3.5 w-3.5 text-slate-500 shrink-0" />
            </button>
          ))}
        </CardContent>
      </Card>
    </div>
  );
}
