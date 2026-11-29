"use client";

import React, { useEffect, useState } from "react";
import { Bot, PhoneCall, Save, Languages, Sparkles } from "lucide-react";
import { api, type AdminState } from "@/lib/api";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Input, Select } from "@/components/ui/input";
import { Badge } from "@/components/ui/badge";

export function CallAgentView({ state, toast }: { state: AdminState | null; toast: (m: string) => void }) {
  const s = state?.settings || {};
  const [lang, setLang] = useState(s.agent_language || "english");
  const [boss, setBoss] = useState(s.agent_boss || "Boss");
  const [schedule, setSchedule] = useState(s.agent_schedule || "08:30, 13:30, 20:30");
  const [model, setModel] = useState(s.agent_model || "friday");
  const [markets, setMarkets] = useState(
    s.agent_markets || "^NSEI:NIFTY 50, ^BSESN:SENSEX, ^NSEBANK:Bank NIFTY, GC=F:Gold, SI=F:Silver, INR=X:USD/INR"
  );

  useEffect(() => {
    if (!state?.settings) return;
    setLang(state.settings.agent_language || "english");
    setBoss(state.settings.agent_boss || "Boss");
    setSchedule(state.settings.agent_schedule || "08:30, 13:30, 20:30");
    setModel(state.settings.agent_model || "friday");
    if (state.settings.agent_markets) setMarkets(state.settings.agent_markets);
  }, [state?.settings]);

  const saveAgent = async () => {
    await api("/api/settings", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        agent_language: lang,
        agent_boss: boss.trim() || "Boss",
        agent_schedule: schedule.trim() || "08:30, 13:30, 20:30",
        agent_model: model.trim() || "friday",
        agent_markets: markets.trim(),
      }),
    });
    toast("Call Agent & Language settings saved!");
  };

  const ringTest = async () => {
    const scripts: Record<string, string> = {
      english: `Good day, ${boss}. F.R.I.D.A.Y. Call Agent is online and ready for your voice commands.`,
      tanglish: `Vanakkam ${boss}. F.R.I.D.A.Y. Call Agent ippo ready-aa irukku, sollunga.`,
      tamil: `வணக்கம் ${boss}. ஃப்ரைடே கால் ஏஜென்ட் தயாராக உள்ளது.`,
    };
    await api("/api/briefing/call", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        caller: "F.R.I.D.A.Y.",
        title: "Admin Test Briefing",
        script: scripts[lang] || scripts.english,
        lang,
        ring: true,
      }),
    });
    toast("Ringing your phone now!");
  };

  return (
    <div className="space-y-5">
      <div className="grid gap-4 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader>
            <div className="flex items-center justify-between gap-2">
              <div>
                <CardTitle className="flex items-center gap-2"><Bot className="h-4 w-4 text-cyan-400" /> F.R.I.D.A.Y. Autonomous Call Agent</CardTitle>
                <CardDescription>Configure 3-language voice, clocked call schedule, local Ollama model &amp; market feeds</CardDescription>
              </div>
              <Badge variant="ok">100% Grounded</Badge>
            </div>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-slate-400 flex items-center gap-1.5">
                  <Languages className="h-3.5 w-3.5 text-cyan-400" /> Voice &amp; Reply Language
                </label>
                <Select value={lang} onChange={(e) => setLang(e.target.value)}>
                  <option value="english">English</option>
                  <option value="tanglish">Tanglish (Tamil in English)</option>
                  <option value="tamil">Tamil (தமிழ்)</option>
                </Select>
              </div>
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-slate-400">Your Call Name</label>
                <Input value={boss} onChange={(e) => setBoss(e.target.value)} placeholder="Boss" />
              </div>
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-slate-400">Clocked Call Times (24h, comma separated)</label>
                <Input value={schedule} onChange={(e) => setSchedule(e.target.value)} placeholder="08:30, 13:30, 20:30" />
              </div>
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-slate-400">Local Mobile Ollama Model</label>
                <Input value={model} onChange={(e) => setModel(e.target.value)} placeholder="friday (or gemma3:1b)" />
              </div>
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-slate-400">Tracked Markets &amp; Commodities (symbol:Label)</label>
              <Input value={markets} onChange={(e) => setMarkets(e.target.value)} />
            </div>

            <div className="flex flex-wrap gap-2.5 pt-2">
              <Button onClick={saveAgent}><Save className="h-4 w-4" /> Save Call Agent Settings</Button>
              <Button variant="secondary" onClick={ringTest}><PhoneCall className="h-4 w-4 text-emerald-400" /> Ring Test Call Now</Button>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2"><Sparkles className="h-4 w-4 text-emerald-400" /> Hands-Free Voice Actions</CardTitle>
            <CardDescription>Speak naturally after answering a call</CardDescription>
          </CardHeader>
          <CardContent className="space-y-2.5 text-xs text-slate-300">
            <div className="rounded-lg border border-[var(--border)] bg-slate-950/50 p-2.5">
              <div className="font-semibold text-cyan-300">Markets, Gold &amp; Silver</div>
              <div className="text-slate-400">&ldquo;How is Gold and Silver?&rdquo; / &ldquo;NIFTY status?&rdquo;</div>
            </div>
            <div className="rounded-lg border border-[var(--border)] bg-slate-950/50 p-2.5">
              <div className="font-semibold text-cyan-300">Mails, Messages &amp; Tasks</div>
              <div className="text-slate-400">&ldquo;Add task call client&rdquo; · &ldquo;Save note ...&rdquo;</div>
            </div>
            <div className="rounded-lg border border-[var(--border)] bg-slate-950/50 p-2.5">
              <div className="font-semibold text-cyan-300">Reply with Safety Gate</div>
              <div className="text-slate-400">&ldquo;Reply to Rahul saying I&apos;m on my way&rdquo; (asks confirm)</div>
            </div>
            <div className="rounded-lg border border-[var(--border)] bg-slate-950/50 p-2.5">
              <div className="font-semibold text-cyan-300">Live Language Switch</div>
              <div className="text-slate-400">&ldquo;Speak in Tamil&rdquo; / &ldquo;Speak in Tanglish&rdquo; / &ldquo;End call&rdquo;</div>
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
