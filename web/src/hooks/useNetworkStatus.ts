import { useCallback, useEffect, useRef, useState } from 'react';
import {
  classifyConnectivity,
  getConnectionInfo,
  runActiveNetworkProbe,
  type NetworkProbeSnapshot,
} from '../services/network';

export function useNetworkStatus(manualWeakOverride: boolean): NetworkProbeSnapshot & {
  probeNow: () => Promise<void>;
} {
  const historyRef = useRef<boolean[]>([true]);
  const [snapshot, setSnapshot] = useState<NetworkProbeSnapshot>(() => {
    const conn = getConnectionInfo();
    const initialOnline = typeof navigator !== 'undefined' ? navigator.onLine : true;
    const cls = classifyConnectivity({
      online: initialOnline,
      probeOk: initialOnline,
      latencyMs: null,
      recentSuccessRate: 1,
      conn,
      manualWeakOverride,
    });
    return {
      detectedQuality: cls.detected,
      effectiveQuality: cls.effective,
      latencyMs: null,
      effectiveType: conn?.effectiveType || null,
      downlinkMbps: typeof conn?.downlink === 'number' ? conn.downlink : null,
      rttMs: typeof conn?.rtt === 'number' ? conn.rtt : null,
      saveData: Boolean(conn?.saveData),
      successRate: 1,
      lastProbeAt: null,
    };
  });

  const probeNow = useCallback(async () => {
    const online = typeof navigator !== 'undefined' ? navigator.onLine : true;
    const conn = getConnectionInfo();
    const res = await runActiveNetworkProbe();

    const hist = [...historyRef.current, res.ok].slice(-5);
    historyRef.current = hist;
    const successRate = hist.filter(Boolean).length / hist.length;

    const cls = classifyConnectivity({
      online,
      probeOk: res.ok,
      latencyMs: res.latencyMs,
      recentSuccessRate: successRate,
      conn,
      manualWeakOverride,
    });

    setSnapshot({
      detectedQuality: cls.detected,
      effectiveQuality: cls.effective,
      latencyMs: res.latencyMs,
      effectiveType: conn?.effectiveType || null,
      downlinkMbps: typeof conn?.downlink === 'number' ? conn.downlink : null,
      rttMs: typeof conn?.rtt === 'number' ? conn.rtt : null,
      saveData: Boolean(conn?.saveData),
      successRate,
      lastProbeAt: Date.now(),
    });
  }, [manualWeakOverride]);

  useEffect(() => {
    void probeNow();
    const interval = window.setInterval(() => {
      void probeNow();
    }, 20000);

    const onOnline = () => void probeNow();
    const onOffline = () => void probeNow();
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);

    const conn = getConnectionInfo();
    const onConnChange = () => void probeNow();
    conn?.addEventListener?.('change', onConnChange);

    return () => {
      window.clearInterval(interval);
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
      conn?.removeEventListener?.('change', onConnChange);
    };
  }, [probeNow]);

  return { ...snapshot, probeNow };
}
