"use client";

import React, { useCallback, useEffect, useState } from "react";
import { ShieldCheck, KeyRound } from "lucide-react";
import { AppSidebar } from "@/components/app-sidebar";
import { Header } from "@/components/header";
import { OverviewView } from "@/components/views/overview-view";
import { CallAgentView } from "@/components/views/call-agent-view";
import { LayoutView } from "@/components/views/layout-view";
import { ControlsView } from "@/components/views/controls-view";
import { AutomationView } from "@/components/views/automation-view";
import { SettingsView } from "@/components/views/settings-view";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { type NavId } from "@/config/nav-config";
import { api, setAuthCreds, setPinCred, subscribeEvents, type AdminState } from "@/lib/api";

export default function AdminDashboardPage() {
  const [active, setActive] = useState<NavId>("overview");
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [state, setState] = useState<AdminState | null>(null);
  const [online, setOnline] = useState(false);
  const [toastMsg, setToastMsg] = useState<string | null>(null);
  const [needsAuth, setNeedsAuth] = useState(false);
  const [pairReqId, setPairReqId] = useState<string | null>(null);
  const [pairCode, setPairCode] = useState("");
  const [pinInput, setPinInput] = useState("");

  const toast = useCallback((msg: string) => {
    setToastMsg(msg);
    setTimeout(() => setToastMsg((prev) => (prev === msg ? null : prev)), 2800);
  }, []);

  const loadInitial = useCallback(async () => {
    try {
      const s = await api<AdminState>("/api/state");
      setState(s);
      setNeedsAuth(false);
      setOnline(true);
    } catch (e: unknown) {
      if ((e as { status?: number })?.status === 401) setNeedsAuth(true);
    }
  }, []);

  useEffect(() => {
    loadInitial();
    const unsub = subscribeEvents(
      (s) => {
        setState(s);
        setNeedsAuth(false);
      },
      setOnline
    );
    return unsub;
  }, [loadInitial]);

  const startBrowserPair = async () => {
    const res = await api<{ reqId?: string }>("/api/pair/request", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ deviceName: "Browser Admin", platform: navigator.platform || "Web" }),
    });
    if (res.reqId) {
      setPairReqId(res.reqId);
      toast("Tap Allow on your phone to reveal the 6-digit code");
    }
  };

  const confirmBrowserPair = async () => {
    if (!pairReqId || !pairCode.trim()) return;
    const res = await api<{ ok?: boolean; token?: string; devId?: string }>("/api/pair/confirm", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ reqId: pairReqId, code: pairCode.trim() }),
    });
    if (res.ok && res.token) {
      setAuthCreds(res.token, res.devId);
      setPairReqId(null);
      setPairCode("");
      await loadInitial();
      toast("Browser paired!");
    } else {
      toast("Invalid 6-digit code");
    }
  };

  const verifyPin = async () => {
    const res = await api<{ ok?: boolean; pinRequired?: boolean }>("/api/auth/check", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ pin: pinInput.trim() }),
    });
    if (res.ok) {
      setPinCred(pinInput.trim());
      setPinInput("");
      await loadInitial();
      toast("Unlocked with Admin PIN");
    } else {
      toast(res.pinRequired ? "Incorrect PIN" : "PIN auth disabled — use 6-digit pairing");
    }
  };

  return (
    <div className="flex h-screen w-screen overflow-hidden bg-[radial-gradient(circle_at_15%_10%,rgba(0,229,255,0.07),transparent_45%),#070a0f]">
      <AppSidebar
        active={active}
        onSelect={setActive}
        collapsed={collapsed}
        onToggleCollapse={() => setCollapsed(!collapsed)}
        mobileOpen={mobileOpen}
        onCloseMobile={() => setMobileOpen(false)}
        state={state}
        online={online}
      />

      <div className="flex flex-1 flex-col min-w-0 overflow-hidden">
        <Header
          active={active}
          online={online}
          onOpenMobile={() => setMobileOpen(true)}
          phoneUrl={state?.telemetry?.url}
        />

        <main className="flex-1 overflow-y-auto p-4 lg:p-6">
          <div className="mx-auto max-w-6xl">
            {active === "overview" && <OverviewView state={state} toast={toast} />}
            {active === "call-agent" && <CallAgentView state={state} toast={toast} />}
            {active === "layout" && <LayoutView state={state} toast={toast} />}
            {active === "controls" && <ControlsView state={state} toast={toast} />}
            {active === "automation" && <AutomationView state={state} toast={toast} />}
            {active === "settings" && <SettingsView state={state} toast={toast} />}
          </div>
        </main>
      </div>

      {/* Zero-Trust 6-Digit Pairing / PIN Gate */}
      {needsAuth && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-md p-4">
          <Card className="w-full max-w-md border-cyan-500/30">
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <ShieldCheck className="h-5 w-5 text-cyan-400" />
                Device Confirmation Required
              </CardTitle>
              <CardDescription>Pair this browser with your phone&apos;s 6-digit code or enter Admin PIN</CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              {!pairReqId ? (
                <Button className="w-full" onClick={startBrowserPair}>
                  Request 6-Digit Pairing Code on Phone
                </Button>
              ) : (
                <div className="flex gap-2">
                  <Input
                    value={pairCode}
                    onChange={(e) => setPairCode(e.target.value)}
                    placeholder="Enter 6-digit code"
                  />
                  <Button onClick={confirmBrowserPair}>Confirm</Button>
                </div>
              )}

              <div className="relative flex py-1 items-center">
                <div className="flex-grow border-t border-[var(--border)]" />
                <span className="shrink mx-3 text-[10px] uppercase text-slate-500">or Admin PIN</span>
                <div className="flex-grow border-t border-[var(--border)]" />
              </div>

              <div className="flex gap-2">
                <Input
                  type="password"
                  value={pinInput}
                  onChange={(e) => setPinInput(e.target.value)}
                  placeholder="Admin PIN"
                />
                <Button variant="secondary" onClick={verifyPin}>
                  <KeyRound className="h-4 w-4" /> Unlock
                </Button>
              </div>
            </CardContent>
          </Card>
        </div>
      )}

      {/* Toast */}
      {toastMsg && (
        <div className="fixed bottom-5 right-5 z-50 rounded-lg border border-cyan-500/40 bg-slate-900/95 px-4 py-2.5 text-sm font-medium text-cyan-200 shadow-lg">
          {toastMsg}
        </div>
      )}
    </div>
  );
}
