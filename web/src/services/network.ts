import type { NetworkQuality } from '../types/astra';

interface NetworkInformationLike {
  effectiveType?: string;
  downlink?: number;
  rtt?: number;
  saveData?: boolean;
  addEventListener?: (type: string, listener: () => void) => void;
  removeEventListener?: (type: string, listener: () => void) => void;
}

export interface NetworkProbeSnapshot {
  detectedQuality: NetworkQuality;
  effectiveQuality: NetworkQuality;
  latencyMs: number | null;
  effectiveType: string | null;
  downlinkMbps: number | null;
  rttMs: number | null;
  saveData: boolean;
  successRate: number;
  lastProbeAt: number | null;
}

export function getConnectionInfo(): NetworkInformationLike | null {
  if (typeof navigator === 'undefined') return null;
  const nav = navigator as unknown as {
    connection?: NetworkInformationLike;
    mozConnection?: NetworkInformationLike;
    webkitConnection?: NetworkInformationLike;
  };
  return nav.connection || nav.mozConnection || nav.webkitConnection || null;
}

export async function runActiveNetworkProbe(): Promise<{
  ok: boolean;
  latencyMs: number | null;
}> {
  if (typeof navigator !== 'undefined' && !navigator.onLine) {
    return { ok: false, latencyMs: null };
  }

  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), 4000);
  const start = performance.now();

  try {
    const res = await fetch(`/ping.txt?t=${Date.now()}`, {
      cache: 'no-store',
      signal: controller.signal,
    });
    window.clearTimeout(timer);
    if (!res.ok) return { ok: false, latencyMs: null };
    const latencyMs = Math.round(performance.now() - start);
    return { ok: true, latencyMs };
  } catch {
    window.clearTimeout(timer);
    return { ok: false, latencyMs: null };
  }
}

export function classifyConnectivity(params: {
  online: boolean;
  probeOk: boolean;
  latencyMs: number | null;
  recentSuccessRate: number;
  conn: NetworkInformationLike | null;
  manualWeakOverride: boolean;
}): { detected: NetworkQuality; effective: NetworkQuality } {
  const { online, probeOk, latencyMs, recentSuccessRate, conn, manualWeakOverride } = params;

  let detected: NetworkQuality = 'GOOD';

  if (!online || !probeOk) {
    detected = 'OFFLINE';
  } else {
    const eff = conn?.effectiveType || '';
    const slowType = eff === 'slow-2g' || eff === '2g' || eff === '3g';
    const lowDownlink = typeof conn?.downlink === 'number' && conn.downlink > 0 && conn.downlink < 1.0;
    const highRtt = typeof conn?.rtt === 'number' && conn.rtt > 650;
    const highProbeLatency = typeof latencyMs === 'number' && latencyMs > 1200;
    const packetLoss = recentSuccessRate < 0.75;

    if (conn?.saveData || slowType || lowDownlink || highRtt || highProbeLatency || packetLoss) {
      detected = 'WEAK';
    }
  }

  let effective = detected;
  if (manualWeakOverride && effective === 'GOOD') {
    effective = 'WEAK';
  }

  return { detected, effective };
}
