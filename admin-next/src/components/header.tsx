"use client";

import React from "react";
import { Menu, Radio, ExternalLink } from "lucide-react";
import { navItems, type NavId } from "@/config/nav-config";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";

interface HeaderProps {
  active: NavId;
  online: boolean;
  onOpenMobile: () => void;
  phoneUrl?: string;
}

export function Header({ active, online, onOpenMobile, phoneUrl }: HeaderProps) {
  const current = navItems.find((n) => n.id === active) || navItems[0];

  return (
    <header className="flex h-14 shrink-0 items-center justify-between gap-4 border-b border-[var(--border)] bg-[#080c14]/90 px-4 lg:px-6 backdrop-blur-md">
      <div className="flex items-center gap-3 min-w-0">
        <button
          onClick={onOpenMobile}
          className="lg:hidden grid h-8 w-8 place-items-center rounded-lg border border-[var(--border)] text-slate-300 hover:bg-white/5"
        >
          <Menu className="h-4 w-4" />
        </button>
        <div className="min-w-0">
          <div className="flex items-center gap-2 text-xs text-slate-500">
            <span>Admin</span>
            <span>/</span>
            <span className="text-slate-300 font-medium">{current.title}</span>
          </div>
          <p className="text-xs text-slate-400 truncate hidden sm:block">{current.subtitle}</p>
        </div>
      </div>

      <div className="flex items-center gap-2.5 shrink-0">
        <Badge variant={online ? "ok" : "warn"}>
          <Radio className="h-3 w-3" />
          {online ? "SSE Connected" : "Reconnecting"}
        </Badge>
        {phoneUrl && (
          <a href={phoneUrl} target="_blank" rel="noreferrer">
            <Button size="sm" variant="outline">
              <ExternalLink className="h-3.5 w-3.5" />
              <span className="hidden sm:inline">Phone IP</span>
            </Button>
          </a>
        )}
      </div>
    </header>
  );
}
