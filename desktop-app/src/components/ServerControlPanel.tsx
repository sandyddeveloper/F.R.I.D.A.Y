import React from 'react';
import { Cpu, HardDrive, Battery, Shield, Moon, Lock, Power, Activity } from 'lucide-react';
import { pocketApi } from '../api';
import { SavedHost, ServerState } from '../types';

interface Props {
  host: SavedHost;
  state: ServerState | null;
  onStateUpdate: (s: ServerState) => void;
}

export const ServerControlPanel: React.FC<Props> = ({ host, state, onStateUpdate }) => {
  if (!state) {
    return (
      <div className="flex-1 flex items-center justify-center text-sm text-zinc-500">
        Loading live server telemetry...
      </div>
    );
  }

  const t = state.telemetry;
  const s = state.settings;

  const toggleSetting = async (key: string, nextVal: boolean) => {
    const updated = await pocketApi.updateAppliance(host.endpoint, host.token, { [key]: nextVal });
    onStateUpdate(updated);
  };

  return (
    <div className="flex-1 overflow-y-auto p-5 space-y-5 bg-[#06070a]">
      {/* Hardware Metrics */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3.5">
        <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-4">
          <div className="flex items-center justify-between text-[11px] font-semibold uppercase tracking-wider text-zinc-400">
            <span>CPU Load</span>
            <Cpu className="w-4 h-4 text-cyan-400" />
          </div>
          <div className="mt-2 text-2xl font-mono font-bold text-white">{t.cpuPercent}%</div>
          <div className="mt-2 h-1.5 rounded-full bg-white/5 overflow-hidden">
            <div className="h-full bg-cyan-400 transition-all" style={{ width: `${t.cpuPercent}%` }} />
          </div>
        </div>

        <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-4">
          <div className="flex items-center justify-between text-[11px] font-semibold uppercase tracking-wider text-zinc-400">
            <span>Memory</span>
            <Activity className="w-4 h-4 text-indigo-400" />
          </div>
          <div className="mt-2 text-2xl font-mono font-bold text-white">{t.ramUsedMb} MB</div>
          <div className="mt-1 text-[11px] font-mono text-zinc-500">of {t.ramTotalMb} MB total</div>
        </div>

        <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-4">
          <div className="flex items-center justify-between text-[11px] font-semibold uppercase tracking-wider text-zinc-400">
            <span>Storage Free</span>
            <HardDrive className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="mt-2 text-2xl font-mono font-bold text-white">{t.storageFreeGb} GB</div>
          <div className="mt-1 text-[11px] font-mono text-zinc-500">of {t.storageTotalGb} GB</div>
        </div>

        <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-4">
          <div className="flex items-center justify-between text-[11px] font-semibold uppercase tracking-wider text-zinc-400">
            <span>Power &amp; Thermal</span>
            <Battery className="w-4 h-4 text-amber-400" />
          </div>
          <div className="mt-2 text-2xl font-mono font-bold text-white">
            {t.batteryPercent}%{t.isCharging ? ' ⚡' : ''}
          </div>
          <div className="mt-1 text-[11px] font-mono text-zinc-500">{t.batteryTempC}°C • {t.model}</div>
        </div>
      </div>

      {/* Remote Pure Server Appliance Controls */}
      <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-5">
        <h3 className="text-xs font-bold uppercase tracking-widest text-zinc-400 mb-4">
          Remote Pure Server Appliance Controls
        </h3>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {[
            {
              key: 'pureServerMode',
              label: 'Pure Server Lock',
              desc: 'Silence calls/DND, hold CPU WakeLock & Wi-Fi High-Perf lock',
              icon: Shield,
              checked: s.pureServerMode === 'true'
            },
            {
              key: 'oledBlackout',
              label: 'OLED Rack Blackout',
              desc: 'Dim phone display to pure black headless server mode',
              icon: Moon,
              checked: s.oledBlackout === 'true'
            },
            {
              key: 'kioskPinLock',
              label: 'Kiosk Screen Pinning',
              desc: 'Lock Android foreground exclusively to PocketNode',
              icon: Lock,
              checked: s.kioskPinLock === 'true'
            },
            {
              key: 'autoStartOnBoot',
              label: 'Auto-Start on Boot',
              desc: 'Start PocketNode Server automatically after reboot',
              icon: Power,
              checked: s.autoStartOnBoot !== 'false'
            }
          ].map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.key}
                onClick={() => toggleSetting(item.key, !item.checked)}
                className={`flex items-center justify-between p-3.5 rounded-xl border text-left transition ${
                  item.checked
                    ? 'border-emerald-500/40 bg-emerald-500/10'
                    : 'border-white/8 bg-[#06070a] hover:border-white/15'
                }`}
              >
                <div className="flex items-start gap-3">
                  <Icon className={`w-4 h-4 mt-0.5 ${item.checked ? 'text-emerald-400' : 'text-zinc-500'}`} />
                  <div>
                    <div className="text-xs font-semibold text-zinc-100">{item.label}</div>
                    <div className="text-[11px] text-zinc-400 mt-0.5">{item.desc}</div>
                  </div>
                </div>
                <span
                  className={`px-2 py-0.5 rounded-full text-[10px] font-bold uppercase ${
                    item.checked ? 'bg-emerald-500 text-zinc-950' : 'bg-white/10 text-zinc-400'
                  }`}
                >
                  {item.checked ? 'ON' : 'OFF'}
                </span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Audit Logs */}
      <div className="rounded-2xl border border-white/8 bg-[#0b0d13] p-5">
        <h3 className="text-xs font-bold uppercase tracking-widest text-zinc-400 mb-3">
          Live Server Audit Stream
        </h3>
        <div className="space-y-1.5 max-h-64 overflow-y-auto font-mono text-[11px]">
          {state.logs.map((log) => (
            <div key={log.id} className="flex items-baseline gap-2.5 px-3 py-1.5 rounded-lg bg-[#06070a] border border-white/[0.04]">
              <span className="text-zinc-500 shrink-0">{new Date(log.ts).toLocaleTimeString()}</span>
              <span className="text-cyan-400 uppercase font-bold w-20 shrink-0">{log.category}</span>
              <span className="text-zinc-300">{log.message}</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
