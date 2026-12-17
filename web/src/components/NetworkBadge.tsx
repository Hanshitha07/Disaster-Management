import React from 'react';
import { Wifi, WifiLow, WifiOff, Volume2 } from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import type { NetworkQuality } from '../types/astra';

export const NetworkBadge: React.FC<{
  quality: NetworkQuality;
  latencyMs: number | null;
  effectiveType: string | null;
  manualWeakOverride: boolean;
  onToggleManualWeak: () => void;
}> = ({ quality, latencyMs, effectiveType, manualWeakOverride, onToggleManualWeak }) => {
  const { t, speakScreen } = useAstra();

  const config = {
    GOOD: {
      icon: Wifi,
      label: t('network_good'),
      classes: 'border-emerald-300 bg-emerald-50 text-emerald-900',
      dot: 'bg-emerald-500',
    },
    WEAK: {
      icon: WifiLow,
      label: t('network_weak'),
      classes: 'border-amber-300 bg-amber-50 text-amber-900',
      dot: 'bg-amber-500',
    },
    OFFLINE: {
      icon: WifiOff,
      label: t('network_offline'),
      classes: 'border-red-300 bg-red-50 text-red-900',
      dot: 'bg-red-500',
    },
  }[quality];

  const Icon = config.icon;
  const detail =
    quality === 'OFFLINE'
      ? 'Offline'
      : [effectiveType?.toUpperCase(), latencyMs !== null ? `${latencyMs}ms` : null]
          .filter(Boolean)
          .join(' • ');

  return (
    <div className={`rounded-2xl border p-3 flex flex-wrap items-center justify-between gap-2 shadow-xs ${config.classes}`}>
      <div className="flex items-center gap-2.5">
        <span className={`h-3 w-3 rounded-full ${config.dot} animate-pulse`} />
        <Icon className="h-5 w-5 shrink-0" />
        <div>
          <div className="text-sm font-extrabold leading-tight">{config.label}</div>
          {detail && <div className="text-xs opacity-80">{detail}</div>}
        </div>
      </div>

      <div className="flex items-center gap-2">
        <button
          type="button"
          onClick={() => speakScreen(`${config.label}. ${detail}`)}
          aria-label={t('speak_screen')}
          className="rounded-xl bg-white/80 border border-black/10 px-2.5 py-1.5 text-xs font-semibold hover:bg-white"
        >
          <Volume2 className="h-4 w-4" />
        </button>

        {quality !== 'OFFLINE' && (
          <button
            type="button"
            onClick={onToggleManualWeak}
            className={`rounded-xl border px-3 py-1.5 text-xs font-bold transition ${
              manualWeakOverride
                ? 'border-amber-500 bg-amber-500 text-white'
                : 'border-black/15 bg-white/80 hover:bg-white text-slate-800'
            }`}
          >
            {manualWeakOverride ? 'Lite Mode: ON' : 'My network is weak'}
          </button>
        )}
      </div>
    </div>
  );
};
