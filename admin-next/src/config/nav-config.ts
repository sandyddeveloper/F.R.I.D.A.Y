export type NavId =
  | "overview"
  | "call-agent"
  | "layout"
  | "controls"
  | "automation"
  | "settings";

export interface NavItem {
  id: NavId;
  title: string;
  subtitle: string;
  group: "Core" | "Workspace" | "System";
}

export const navItems: NavItem[] = [
  {
    id: "overview",
    title: "Overview",
    subtitle: "Live phone telemetry, quick actions & sensors",
    group: "Core",
  },
  {
    id: "call-agent",
    title: "Call Agent & AI",
    subtitle: "3-language voice (English / Tanglish / Tamil), Ollama & markets",
    group: "Core",
  },
  {
    id: "layout",
    title: "Pages & Widgets",
    subtitle: "Customize phone dashboard pages, presets & widget grid",
    group: "Workspace",
  },
  {
    id: "controls",
    title: "Remote & Apps",
    subtitle: "App launcher, accessibility remote, clipboard & notifications",
    group: "Workspace",
  },
  {
    id: "automation",
    title: "Automation & Feeds",
    subtitle: "Macros, rules, uptime monitors, Wake-on-LAN & RSS",
    group: "System",
  },
  {
    id: "settings",
    title: "Security & System",
    subtitle: "6-digit pairing, E2E relay, proximity lock & Termux SSH",
    group: "System",
  },
];
