"use client";

import React, { useEffect, useState } from "react";
import { Plus, Trash2, Save, Eye, LayoutGrid } from "lucide-react";
import { api, type AdminState } from "@/lib/api";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";

interface WidgetSpec {
  type: string;
  title: string;
  category: string;
  group?: string;
  desc?: string;
  defaultW?: number;
  defaultH?: number;
}

export function LayoutView({ state, toast }: { state: AdminState | null; toast: (m: string) => void }) {
  const [pages, setPages] = useState(state?.pages || []);
  const [activeIdx, setActiveIdx] = useState(0);
  const [catalog, setCatalog] = useState<WidgetSpec[]>([]);
  const [dirty, setDirty] = useState(false);

  useEffect(() => {
    if (state?.pages && !dirty) setPages(state.pages);
  }, [state?.pages, dirty]);

  useEffect(() => {
    api<{ widgets: WidgetSpec[] }>("/api/catalog")
      .then((r) => setCatalog(r.widgets || []))
      .catch(() => {});
  }, []);

  const currentPage = pages[activeIdx] || pages[0];

  const addWidget = (spec: WidgetSpec) => {
    if (!currentPage) return;
    const next = pages.map((p, idx) =>
      idx === activeIdx
        ? {
            ...p,
            widgets: [
              ...p.widgets,
              {
                id: "w_" + Date.now(),
                type: spec.type,
                title: spec.title,
                x: 0,
                y: p.widgets.length * 3,
                w: spec.defaultW || 4,
                h: spec.defaultH || 3,
                opts: {},
              },
            ],
          }
        : p
    );
    setPages(next);
    setDirty(true);
  };

  const removeWidget = (wid: string) => {
    const next = pages.map((p, idx) =>
      idx === activeIdx ? { ...p, widgets: p.widgets.filter((w) => w.id !== wid) } : p
    );
    setPages(next);
    setDirty(true);
  };

  const addPage = () => {
    const name = prompt("New page name:");
    if (!name?.trim()) return;
    setPages([...pages, { id: "page_" + Date.now(), title: name.trim(), widgets: [] }]);
    setActiveIdx(pages.length);
    setDirty(true);
  };

  const deletePage = () => {
    if (pages.length <= 1) return toast("Keep at least 1 page");
    const next = pages.filter((_, idx) => idx !== activeIdx);
    setPages(next);
    setActiveIdx(0);
    setDirty(true);
  };

  const saveLayout = async () => {
    await api("/api/pages", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ pages }),
    });
    setDirty(false);
    toast("Layout applied to phone!");
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-1.5">
          {pages.map((p, idx) => (
            <Button
              key={p.id}
              size="sm"
              variant={idx === activeIdx ? "default" : "outline"}
              onClick={() => setActiveIdx(idx)}
            >
              {p.title}
            </Button>
          ))}
          <Button size="sm" variant="secondary" onClick={addPage}>
            <Plus className="h-3.5 w-3.5" /> New Page
          </Button>
        </div>
        <div className="flex items-center gap-2">
          {currentPage && (
            <Button
              size="sm"
              variant="outline"
              onClick={() => api(`/api/goto/${encodeURIComponent(currentPage.id)}`, { method: "POST" }).then(() => toast("Shown on phone"))}
            >
              <Eye className="h-3.5 w-3.5" /> Show on Phone
            </Button>
          )}
          <Button size="sm" variant="destructive" onClick={deletePage}>
            <Trash2 className="h-3.5 w-3.5" />
          </Button>
          <Button size="sm" onClick={saveLayout} disabled={!dirty}>
            <Save className="h-3.5 w-3.5" /> {dirty ? "Apply to Phone" : "Synced"}
          </Button>
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <LayoutGrid className="h-4 w-4 text-cyan-400" />
              {currentPage ? `${currentPage.title} (${currentPage.widgets.length} widgets)` : "No Page"}
            </CardTitle>
            <CardDescription>Active widgets on this dashboard page</CardDescription>
          </CardHeader>
          <CardContent className="grid gap-2.5 sm:grid-cols-2">
            {(currentPage?.widgets || []).map((w) => (
              <div
                key={w.id}
                className="flex items-center justify-between gap-2 rounded-lg border border-[var(--border)] bg-slate-950/60 p-3"
              >
                <div className="min-w-0">
                  <div className="text-sm font-semibold text-slate-200 truncate">{w.title || w.type}</div>
                  <div className="text-xs text-slate-500">
                    {w.type} · {w.w}×{w.h}
                  </div>
                </div>
                <Button size="icon" variant="ghost" onClick={() => removeWidget(w.id)}>
                  <Trash2 className="h-3.5 w-3.5 text-red-400" />
                </Button>
              </div>
            ))}
            {(!currentPage || currentPage.widgets.length === 0) && (
              <div className="col-span-full text-sm text-slate-500 py-8 text-center">
                No widgets on this page yet. Add widgets from the catalog on the right.
              </div>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Widget Catalog</CardTitle>
            <CardDescription>Click to add to {currentPage?.title || "page"}</CardDescription>
          </CardHeader>
          <CardContent className="max-h-[420px] overflow-y-auto space-y-2">
            {catalog.map((c) => (
              <button
                key={c.type}
                onClick={() => addWidget(c)}
                className="w-full text-left rounded-lg border border-[var(--border)] bg-slate-950/50 p-2.5 hover:border-cyan-400/40 hover:bg-cyan-500/5 transition-all cursor-pointer"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-semibold text-slate-200">{c.title}</span>
                  <Badge variant="secondary">{c.category}</Badge>
                </div>
                {c.desc && <p className="text-[11px] text-slate-400 mt-1 line-clamp-2">{c.desc}</p>}
              </button>
            ))}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
