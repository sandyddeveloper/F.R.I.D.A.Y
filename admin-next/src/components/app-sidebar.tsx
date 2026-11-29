"use client";

import React from "react";
import {
  Activity,
  Bot,
  LayoutGrid,
  Smartphone,
  Workflow,
  Shield,
  PanelLeftClose,
  PanelLeftOpen,
  X,
} from "lucide-react";
import { navItems, type NavId } from "@/config/nav-config";
import type { AdminState } from "@/lib/api";
import { cn } from "@/lib/utils";
import { Badge } from "@/components/ui/badge";

const ICONS: Record<NavId, React.ComponentType<{ className?: string }>> = {
  overview: Activity,
  "call-agent": Bot,
  layout: LayoutGrid,
  controls: Smartphone,
  automation: Workflow,
  settings: Shield,
};

interface AppSidebarProps {
  active: NavId;
  onSelect: (id: NavId) => void;
  collapsed: boolean;
  onToggleCollapse: () => void;
  mobileOpen: boolean;
  onCloseMobile: () => void;
  state: AdminState | null;
  online: boolean;
}

export function AppSidebar({
  active,
  onSelect,
  collapsed,
  onToggleCollapse,
  mobileOpen,
  onCloseMobile,
  state,
  online,
}: AppSidebarProps) {
  const t = state?.telemetry || {};
  const groups = ["Core", "Workspace", "System"] as const;

  const content = (
    <div className="flex h-full flex-col bg-[#090d16]/95 border-r border-[var(--border)] select-none">
      {/* Brand Header */}
      <div className="flex h-14 items-center justify-between px-3.5 border-b border-[var(--border)]">
        <div className={cn("flex items-center gap-2.5 overflow-hidden", collapsed && "justify-center w-full")}>
          <img
            src="/shared/friday-logo.png"
            alt="F.R.I.D.A.Y."
            className="h-7 w-7 rounded-lg border border-cyan-400/40 object-cover shrink-0 shadow-[0_0_12px_rgba(0,229,255,0.25)]"
          />
          {!collapsed && (
            <div className="min-w-0">
              <div className="text-sm font-bold tracking-tight text-slate-100 truncate">F.R.I.D.A.Y.</div>
              <div className="text-[10px] font-medium text-cyan-400/90 uppercase tracking-wider">Admin Studio</div>
            </div>
          )}
        </div>
        <button
          onClick={onToggleCollapse}
          className="hidden lg:grid h-7 w-7 place-items-center rounded-md text-slate-400 hover:bg-white/5 hover:text-slate-100 cursor-pointer"
          title={collapsed ? "Expand sidebar" : "Collapse sidebar"}
        >
          {collapsed ? <PanelLeftOpen className="h-4 w-4" /> : <PanelLeftClose className="h-4 w-4" />}
        </button>
        <button
          onClick={onCloseMobile}
          className="lg:hidden grid h-7 w-7 place-items-center rounded-md text-slate-400 hover:bg-white/5"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      {/* Navigation Groups */}
      <div className="flex-1 overflow-y-auto px-2.5 py-3 space-y-4">
        {groups.map((grp) => (
          <div key={grp} className="space-y-1">
            {!collapsed && (
              <div className="px-2.5 pb-1 text-[10px] font-bold uppercase tracking-widest text-slate-500">
                {grp}
              </div>
            )}
            {navItems
              .filter((n) => n.group === grp)
              .map((item) => {
                const Icon = ICONS[item.id];
                const isActive = active === item.id;
                return (
                  <button
                    key={item.id}
                    onClick={() => {
                      onSelect(item.id);
                      onCloseMobile();
                    }}
                    title={collapsed ? item.title : undefined}
                    className={cn(
                      "w-full flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-sm font-medium transition-all cursor-pointer",
                      isActive
                        ? "bg-cyan-500/15 text-cyan-300 border border-cyan-500/30 shadow-[0_0_16px_rgba(0,229,255,0.12)]"
                        : "text-slate-400 hover:bg-white/5 hover:text-slate-100 border border-transparent",
                      collapsed && "justify-center px-0"
                    )}
                  >
                    <Icon className={cn("h-4 w-4 shrink-0", isActive && "text-cyan-400")} />
                    {!collapsed && <span className="truncate">{item.title}</span>}
                  </button>
                );
              })}
          </div>
        ))}
      </div>

      {/* Live Phone Server Footer */}
      {!collapsed && (
        <div className="p-3 border-t border-[var(--border)] bg-slate-950/50">
          <div className="rounded-lg border border-[var(--border)] bg-slate-900/60 p-2.5 space-y-2">
            <div className="flex items-center justify-between gap-2">
              <span className="text-xs font-semibold text-slate-200 truncate">
                {t.deviceName || "Android Server"}
              </span>
              <Badge variant={online ? "ok" : "danger"}>{online ? "Live" : "Offline"}</Badge>
            </div>
            <div className="grid grid-cols-3 gap-1.5 text-[11px] text-slate-400">
              <div>
                <div className="text-[9px] uppercase text-slate-500">Bat</div>
                <div className="font-semibold text-slate-200">{t.batteryPct != null ? `${t.batteryPct}%` : "--"}</div>
              </div>
              <div>
                <div className="text-[9px] uppercase text-slate-500">Temp</div>
                <div className="font-semibold text-slate-200">{t.tempC != null ? `${t.tempC}°C` : "--"}</div>
              </div>
              <div>
                <div className="text-[9px] uppercase text-slate-500">SSH</div>
                <div className="font-semibold text-slate-200">{t.termuxSshUp ? "UP" : "OFF"}</div>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );

  return (
    <>
      <aside className={cn("hidden lg:block shrink-0 transition-all duration-200", collapsed ? "w-16" : "w-64")}>
        {content}
      </aside>
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="w-64 h-full">{content}</div>
          <div className="flex-1 bg-black/60 backdrop-blur-xs" onClick={onCloseMobile} />
        </div>
      )}
    </>
  );
}
