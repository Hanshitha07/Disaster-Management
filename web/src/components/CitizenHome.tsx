import React, { useEffect, useRef, useState } from 'react';
import {
  AlertOctagon,
  CloudOff,
  CheckCircle2,
  Clock,
  PhoneCall,
  Settings,
  ShieldCheck,
  UserPlus,
  Volume2,
  Flashlight,
  MessageSquare,
  Search,
  MapPin,
  Bell,
  BookOpen,
} from 'lucide-react';
import {
  AlertsAndContactsModal,
  FirstAidGuideModal,
  MissingPersonModal,
  SafePlacesModal,
} from './CitizenCommunityModals';
import { subscribeAlerts } from '../services/community';
import type { AlertBroadcast } from '../types/astra';
import { useAstra } from '../context/AstraContext';
import { DEFAULT_VERIFIED_HELPLINES, type HelplineEntry } from '../data/helplines';
import { useNetworkStatus } from '../hooks/useNetworkStatus';
import { fetchAndCacheTeams, haversineDistanceMeters } from '../services/geo';
import {
  flushOfflineSosQueue,
  subscribeCitizenSosList,
  subscribeOfflineSosQueue,
  updateCitizenSosLocation,
  type CloudSosRecord,
  type QueuedSosEntry,
} from '../services/sos';
import type { RescueTeamProfile } from '../types/astra';
import { CitizenSosFlow } from './CitizenSosFlow';
import { CloudSosStatusView, QueuedSosStatusView } from './CitizenSosStatus';
import { NetworkBadge } from './NetworkBadge';
import { ReadAloudButton } from './SpeechControls';

export const CitizenHome: React.FC<{ onOpenSettings: () => void }> = ({ onOpenSettings }) => {
  const { authUser, citizenProfile, settings, updateSettings, t } = useAstra();
  const net = useNetworkStatus(settings.dataSaverOverride);

  const [cloudSosList, setCloudSosList] = useState<CloudSosRecord[]>([]);
  const [queuedList, setQueuedList] = useState<QueuedSosEntry[]>([]);
  const [areaTeams, setAreaTeams] = useState<RescueTeamProfile[]>([]);

  const [sosFlowMode, setSosFlowMode] = useState<'none' | 'self' | 'proxy'>('none');
  const [selectedCloudId, setSelectedCloudId] = useState<string | null>(null);
  const [selectedQueueId, setSelectedQueueId] = useState<string | null>(null);
  const [communityModal, setCommunityModal] = useState<
    'none' | 'missing' | 'safe_places' | 'alerts' | 'first_aid'
  >('none');
  const [latestAlerts, setLatestAlerts] = useState<AlertBroadcast[]>([]);
  const [cloudPermWarning, setCloudPermWarning] = useState<string | null>(() => {
    try {
      return sessionStorage.getItem('astra_cloud_perm_warning');
    } catch {
      return null;
    }
  });
  const lastAlertIdRef = useRef<string | null>(null);

  const [wakeLockActive, setWakeLockActive] = useState(false);
  const [liveGpsActive, setLiveGpsActive] = useState(false);
  const [whistleOn, setWhistleOn] = useState(false);
  const [torchOn, setTorchOn] = useState(false);
  const [torchSupported, setTorchSupported] = useState(true);
  const whistleCtxRef = useRef<{ stop: () => void } | null>(null);
  const torchStreamRef = useRef<MediaStream | null>(null);
  const lastMovedPosRef = useRef<{ lat: number; lng: number } | null>(null);

  useEffect(() => {
    if (!authUser) return;
    const u1 = subscribeCitizenSosList(authUser.uid, setCloudSosList);
    const u2 = subscribeOfflineSosQueue(setQueuedList);
    const u3 = subscribeAlerts((items) => {
      setLatestAlerts(items);
      const newest = items[0];
      if (newest && lastAlertIdRef.current && newest.id !== lastAlertIdRef.current) {
        if (newest.severity === 'critical' && navigator.vibrate) {
          navigator.vibrate([400, 150, 400]);
        }
      }
      if (newest) lastAlertIdRef.current = newest.id;
    });
    void fetchAndCacheTeams().then(setAreaTeams);
    return () => {
      u1();
      u2();
      u3();
    };
  }, [authUser]);

  // Exponential backoff auto-flush for queued offline SOS items
  useEffect(() => {
    if (queuedList.length === 0 || net.effectiveQuality === 'OFFLINE') return;

    let cancelled = false;
    let attempt = 0;
    let timer: number | null = null;

    const runFlush = async () => {
      if (cancelled) return;
      const res = await flushOfflineSosQueue();
      if (!cancelled && res.remainingCount > 0) {
        const delayMs = Math.min(60000, 5000 * Math.pow(2, attempt));
        attempt += 1;
        timer = window.setTimeout(runFlush, delayMs);
      }
    };

    void runFlush();
    return () => {
      cancelled = true;
      if (timer) window.clearTimeout(timer);
    };
  }, [queuedList.length, net.effectiveQuality]);

  const activeCloudSos =
    cloudSosList.find((s) => s.status !== 'RESOLVED' && s.status !== 'CANCELLED') || null;

  // Adaptive live location sharing while an SOS is active
  useEffect(() => {
    if (
      !activeCloudSos ||
      citizenProfile?.locationSharingEnabled === false ||
      !navigator.geolocation
    ) {
      setLiveGpsActive(false);
      setWakeLockActive(false);
      return;
    }

    setLiveGpsActive(true);
    let wakeLockSentinel: { release: () => Promise<void> } | null = null;
    const navAny = navigator as unknown as {
      wakeLock?: { request: (type: 'screen') => Promise<{ release: () => Promise<void> }> };
    };
    if (navAny.wakeLock?.request) {
      navAny.wakeLock
        .request('screen')
        .then((sentinel) => {
          wakeLockSentinel = sentinel;
          setWakeLockActive(true);
        })
        .catch(() => setWakeLockActive(false));
    }

    const minIntervalMs =
      settings.lowPowerMode || net.effectiveQuality !== 'GOOD' ? 40000 : 8000;
    let lastSentAt = 0;

    const watchId = navigator.geolocation.watchPosition(
      (pos) => {
        const now = Date.now();
        if (now - lastSentAt < minIntervalMs) return;

        const nextPt = {
          lat: Number(pos.coords.latitude.toFixed(6)),
          lng: Number(pos.coords.longitude.toFixed(6)),
        };
        if (lastMovedPosRef.current) {
          const movedMeters = haversineDistanceMeters(lastMovedPosRef.current, nextPt);
          if (movedMeters < 20) return;
        }

        lastMovedPosRef.current = nextPt;
        lastSentAt = now;
        void updateCitizenSosLocation(activeCloudSos.id, {
          ...activeCloudSos.location,
          lat: nextPt.lat,
          lng: nextPt.lng,
          accuracy: Math.round(pos.coords.accuracy),
          isApproximate: false,
          updatedAt: now,
        });
      },
      () => {},
      { enableHighAccuracy: true, maximumAge: 10000, timeout: 15000 }
    );

    return () => {
      navigator.geolocation.clearWatch(watchId);
      setLiveGpsActive(false);
      setWakeLockActive(false);
      if (wakeLockSentinel) {
        void wakeLockSentinel.release().catch(() => {});
      }
    };
  }, [activeCloudSos?.id, citizenProfile?.locationSharingEnabled, net.effectiveQuality, settings.lowPowerMode]);

  const toggleWhistle = () => {
    if (whistleOn && whistleCtxRef.current) {
      whistleCtxRef.current.stop();
      whistleCtxRef.current = null;
      setWhistleOn(false);
      return;
    }

    try {
      const ctx = new AudioContext();
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'square';
      osc.frequency.value = 2800;
      gain.gain.value = 0.25;
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start();
      const interval = window.setInterval(() => {
        osc.frequency.setValueAtTime(osc.frequency.value > 2500 ? 1900 : 2900, ctx.currentTime);
      }, 320);

      whistleCtxRef.current = {
        stop: () => {
          window.clearInterval(interval);
          osc.stop();
          void ctx.close();
        },
      };
      setWhistleOn(true);
    } catch {
      setWhistleOn(false);
    }
  };

  const toggleTorch = async () => {
    if (torchOn && torchStreamRef.current) {
      torchStreamRef.current.getTracks().forEach((tr) => tr.stop());
      torchStreamRef.current = null;
      setTorchOn(false);
      return;
    }

    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'environment' },
      });
      const track = stream.getVideoTracks()[0];
      const caps = track.getCapabilities?.() as { torch?: boolean } | undefined;
      if (!caps?.torch) {
        stream.getTracks().forEach((tr) => tr.stop());
        setTorchSupported(false);
        return;
      }
      await track.applyConstraints({
        advanced: [{ torch: true } as MediaTrackConstraintSet],
      });
      torchStreamRef.current = stream;
      setTorchOn(true);
    } catch {
      setTorchSupported(false);
    }
  };

  if (sosFlowMode !== 'none') {
    return (
      <CitizenSosFlow
        networkQuality={net.effectiveQuality}
        isProxyInitial={sosFlowMode === 'proxy'}
        existingActiveSos={activeCloudSos}
        onCancel={() => setSosFlowMode('none')}
        onSubmitted={(res) => {
          setSosFlowMode('none');
          if (res.queued) setSelectedQueueId(res.id);
          else setSelectedCloudId(res.id);
        }}
      />
    );
  }

  const selectedQueue = queuedList.find((q) => q.id === selectedQueueId);
  if (selectedQueue) {
    return <QueuedSosStatusView item={selectedQueue} onBack={() => setSelectedQueueId(null)} />;
  }

  const selectedCloud = cloudSosList.find((s) => s.id === selectedCloudId);
  if (selectedCloud) {
    return (
      <CloudSosStatusView
        sos={selectedCloud}
        liveGpsActive={liveGpsActive}
        wakeLockActive={wakeLockActive}
        onBack={() => setSelectedCloudId(null)}
      />
    );
  }

  const areaNumbers: HelplineEntry[] = areaTeams.flatMap((tm) =>
    tm.contactNumbers.slice(0, 1).map((num, idx) => ({
      id: `team-${tm.id}-${idx}`,
      label: `${tm.teamName} (${tm.area.name})`,
      number: num,
      category: 'district' as const,
    }))
  );
  const helplines = [...areaNumbers, ...DEFAULT_VERIFIED_HELPLINES];

  const isLite = net.effectiveQuality !== 'GOOD';
  const defaultSmsNumber =
    (import.meta.env.VITE_DEFAULT_HELPLINE_NUMBER as string | undefined)?.trim() || '112';
  const quickSafeSmsHref = `sms:${encodeURIComponent(
    citizenProfile?.emergencyContactPhone || defaultSmsNumber
  )}?body=${encodeURIComponent(
    `ASTRA CHECK-IN: ${citizenProfile?.name || 'I'} am SAFE right now.`
  )}`;

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-4 max-w-xl mx-auto flex flex-col gap-4 pb-10">
      <header className="flex items-center justify-between gap-2">
        <div>
          <h1 className="text-xl font-black text-slate-900">{t('app_name')}</h1>
          <p className="text-xs text-emerald-700 flex items-center gap-1 font-semibold">
            <ShieldCheck className="h-3.5 w-3.5" />
            <span>{citizenProfile?.name || t('anonymous_active')}</span>
          </p>
        </div>
        <div className="flex items-center gap-2">
          <ReadAloudButton text={`${t('sos_big_button')}. ${t('sos_sub')}`} />
          <button
            type="button"
            onClick={onOpenSettings}
            aria-label={t('settings')}
            className="rounded-xl border border-slate-300 bg-white p-2.5 text-slate-700 hover:bg-slate-100 shadow-xs"
          >
            <Settings className="h-5 w-5" />
          </button>
        </div>
      </header>

      {cloudPermWarning && (
        <div className="rounded-2xl border border-amber-300 bg-amber-50 px-4 py-3 text-xs text-amber-900 flex items-start justify-between gap-2">
          <div>
            <strong>Cloud sync needs Firestore Rules deployed:</strong>{' '}
            Your profile was saved locally so you can still use offline SOS, SMS, Whistle, Torch &amp; First-Aid. Deploy{' '}
            <code>firestore.rules</code> to Firebase project <code>astra-2245a</code> for live cloud sync.
          </div>
          <button
            type="button"
            onClick={() => {
              setCloudPermWarning(null);
              try {
                sessionStorage.removeItem('astra_cloud_perm_warning');
              } catch {
                // Ignore
              }
            }}
            className="rounded-lg border border-amber-300 bg-white px-2 py-1 text-[11px] font-bold text-amber-900 shrink-0"
          >
            Dismiss
          </button>
        </div>
      )}

      <NetworkBadge
        quality={net.effectiveQuality}
        latencyMs={net.latencyMs}
        effectiveType={net.effectiveType}
        manualWeakOverride={settings.dataSaverOverride}
        onToggleManualWeak={() =>
          updateSettings({ dataSaverOverride: !settings.dataSaverOverride })
        }
      />

      {isLite && (
        <div className="rounded-2xl border border-amber-300 bg-amber-50 px-4 py-2.5 text-xs font-semibold text-amber-900">
          {t('lite_mode_notice')}
        </div>
      )}

      {/* BIG SOS BUTTON */}
      <button
        type="button"
        onClick={() => setSosFlowMode('self')}
        className="hc-card rounded-3xl border-3 border-red-500 bg-gradient-to-br from-red-600 to-red-700 p-6 text-center shadow-xl active:scale-[0.98] transition animate-sos-pulse"
      >
        <AlertOctagon className="h-14 w-14 text-white mx-auto mb-2" />
        <div className="text-2xl font-black text-white tracking-wide">{t('sos_big_button')}</div>
        <div className="text-sm text-red-50 mt-1">{t('sos_sub')}</div>
      </button>

      <div className="grid grid-cols-2 gap-2.5">
        <button
          type="button"
          onClick={() => setSosFlowMode('proxy')}
          className="flex items-center justify-center gap-2 rounded-2xl border border-amber-300 bg-amber-50 px-3 py-3 text-xs font-extrabold text-amber-900 hover:bg-amber-100 shadow-xs"
        >
          <UserPlus className="h-4 w-4 shrink-0 text-amber-600" />
          <span>{t('proxy_sos_button')}</span>
        </button>

        <a
          href={quickSafeSmsHref}
          className="flex items-center justify-center gap-2 rounded-2xl border border-emerald-300 bg-emerald-50 px-3 py-3 text-xs font-extrabold text-emerald-900 hover:bg-emerald-100 shadow-xs"
        >
          <MessageSquare className="h-4 w-4 shrink-0 text-emerald-600" />
          <span>I AM SAFE (SMS)</span>
        </a>
      </div>

      {/* SECTION 1: QUEUED OFFLINE SOS (clearly distinct from submitted) */}
      {queuedList.length > 0 && (
        <section className="space-y-2">
          <h2 className="text-xs font-black uppercase tracking-wider text-amber-700 flex items-center gap-1.5">
            <CloudOff className="h-4 w-4" />
            <span>Queued Offline — Waiting for Signal ({queuedList.length})</span>
          </h2>
          {queuedList.map((q) => (
            <button
              key={q.id}
              type="button"
              onClick={() => setSelectedQueueId(q.id)}
              className="w-full text-left rounded-2xl border-2 border-amber-400 bg-amber-50 p-3.5 flex items-center justify-between gap-3 shadow-xs"
            >
              <div>
                <div className="text-xs font-black uppercase text-amber-800">
                  NOT SENT YET • QUEUED (Attempts: {q.attempts})
                </div>
                <div className="text-sm font-extrabold text-slate-900 mt-0.5 capitalize">
                  {q.payload.disasterType} • {q.payload.peopleCounts.total} people
                </div>
              </div>
              <span className="rounded-xl bg-amber-500 px-3 py-1.5 text-xs font-black text-white">
                Open / SMS
              </span>
            </button>
          ))}
        </section>
      )}

      {/* SECTION 2: SUBMITTED & ACKNOWLEDGED SOS IN FIRESTORE */}
      <section className="space-y-2">
        <h2 className="text-xs font-black uppercase tracking-wider text-slate-500">
          Your Submitted SOS Reports
        </h2>
        {cloudSosList.length === 0 ? (
          <div className="rounded-2xl border border-slate-200 bg-white p-4 text-center text-sm text-slate-500 shadow-xs">
            {t('no_active_sos')}
          </div>
        ) : (
          cloudSosList.map((s) => {
            const pending = s.hasPendingWrites;
            const acknowledged =
              !pending && s.status !== 'NEW' && s.status !== 'CANCELLED' && s.status !== 'ESCALATED';
            return (
              <button
                key={s.id}
                type="button"
                onClick={() => setSelectedCloudId(s.id)}
                className={`w-full text-left rounded-2xl border p-3.5 flex items-center justify-between gap-3 shadow-xs ${
                  pending
                    ? 'border-amber-300 bg-amber-50'
                    : acknowledged
                      ? 'border-emerald-300 bg-emerald-50'
                      : 'border-sky-300 bg-sky-50'
                }`}
              >
                <div>
                  <div className="flex items-center gap-1.5 text-xs font-black uppercase">
                    {pending ? (
                      <>
                        <CloudOff className="h-3.5 w-3.5 text-amber-600" />
                        <span className="text-amber-800">Pending Cloud Sync</span>
                      </>
                    ) : acknowledged ? (
                      <>
                        <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600" />
                        <span className="text-emerald-800">
                          {s.status.replace(/_/g, ' ')}
                          {s.assignedTeamName ? ` • ${s.assignedTeamName}` : ''}
                        </span>
                      </>
                    ) : (
                      <>
                        <Clock className="h-3.5 w-3.5 text-sky-600" />
                        <span className="text-sky-800">Submitted • Awaiting Team</span>
                      </>
                    )}
                  </div>
                  <div className="text-sm font-extrabold text-slate-900 mt-0.5 capitalize">
                    {s.disasterType} • {s.peopleCounts.total} people
                  </div>
                </div>
                <span className="text-xs font-bold text-slate-600">
                  {new Date(s.createdAt).toLocaleTimeString([], {
                    hour: '2-digit',
                    minute: '2-digit',
                  })}
                </span>
              </button>
            );
          })
        )}
      </section>

      {/* Emergency Tools (offline-ready) */}
      <div className="grid grid-cols-2 gap-2.5">
        <button
          type="button"
          onClick={toggleWhistle}
          className={`flex items-center justify-center gap-2 rounded-2xl border py-3 text-xs font-extrabold shadow-xs ${
            whistleOn
              ? 'border-red-500 bg-red-600 text-white animate-pulse'
              : 'border-slate-300 bg-white text-slate-800 hover:bg-slate-100'
          }`}
        >
          <Volume2 className="h-4 w-4" />
          <span>{whistleOn ? 'Stop Whistle' : 'Loud Whistle'}</span>
        </button>

        <button
          type="button"
          disabled={!torchSupported}
          onClick={() => void toggleTorch()}
          className={`flex items-center justify-center gap-2 rounded-2xl border py-3 text-xs font-extrabold disabled:opacity-50 shadow-xs ${
            torchOn
              ? 'border-amber-500 bg-amber-500 text-white'
              : 'border-slate-300 bg-white text-slate-800 hover:bg-slate-100'
          }`}
        >
          <Flashlight className="h-4 w-4" />
          <span>
            {!torchSupported ? 'No Torch' : torchOn ? 'Torch ON' : 'Flashlight'}
          </span>
        </button>
      </div>

      {/* Community & Safety Features */}
      <div className="grid grid-cols-2 gap-2.5">
        {!isLite && (
          <button
            type="button"
            onClick={() => setCommunityModal('safe_places')}
            className="flex items-center justify-center gap-2 rounded-2xl border border-emerald-300 bg-white py-3 px-3 text-xs font-extrabold text-emerald-800 hover:bg-emerald-50 shadow-xs"
          >
            <MapPin className="h-4 w-4 shrink-0 text-emerald-600" />
            <span>Safe Places & Map</span>
          </button>
        )}
        <button
          type="button"
          onClick={() => setCommunityModal('alerts')}
          className="flex items-center justify-center gap-2 rounded-2xl border border-amber-300 bg-white py-3 px-3 text-xs font-extrabold text-amber-800 hover:bg-amber-50 shadow-xs"
        >
          <Bell className="h-4 w-4 shrink-0 text-amber-600" />
          <span>Alerts ({latestAlerts.length}) & Contacts</span>
        </button>
        {!isLite && (
          <button
            type="button"
            onClick={() => setCommunityModal('missing')}
            className="flex items-center justify-center gap-2 rounded-2xl border border-sky-300 bg-white py-3 px-3 text-xs font-extrabold text-sky-800 hover:bg-sky-50 shadow-xs"
          >
            <Search className="h-4 w-4 shrink-0 text-sky-600" />
            <span>Missing Person</span>
          </button>
        )}
        <button
          type="button"
          onClick={() => setCommunityModal('first_aid')}
          className="flex items-center justify-center gap-2 rounded-2xl border border-slate-300 bg-white py-3 px-3 text-xs font-extrabold text-slate-800 hover:bg-slate-100 shadow-xs"
        >
          <BookOpen className="h-4 w-4 shrink-0 text-emerald-600" />
          <span>First-Aid Guide (Offline)</span>
        </button>
      </div>

      {/* Direct Call Grid (shown in FULL mode on GOOD network) */}
      {!isLite && (
        <section className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
          <h2 className="text-xs font-extrabold uppercase tracking-wide text-slate-700 mb-3 flex items-center gap-2">
            <PhoneCall className="h-4 w-4 text-emerald-600" />
            <span>Direct Emergency & Rescue Calls</span>
          </h2>
          <div className="grid grid-cols-2 gap-2">
            {helplines.slice(0, 8).map((h) => (
              <a
                key={h.id}
                href={`tel:${h.number}`}
                className="flex flex-col rounded-xl border border-slate-200 bg-slate-50 p-2.5 hover:border-emerald-500 hover:bg-emerald-50"
              >
                <span className="text-base font-black text-emerald-700">{h.number}</span>
                <span className="text-xs font-semibold text-slate-700 truncate">{h.label}</span>
              </a>
            ))}
          </div>
        </section>
      )}

      <MissingPersonModal
        open={communityModal === 'missing'}
        networkQuality={net.effectiveQuality}
        onClose={() => setCommunityModal('none')}
      />
      <SafePlacesModal
        open={communityModal === 'safe_places'}
        networkQuality={net.effectiveQuality}
        onClose={() => setCommunityModal('none')}
      />
      <AlertsAndContactsModal
        open={communityModal === 'alerts'}
        onClose={() => setCommunityModal('none')}
      />
      <FirstAidGuideModal
        open={communityModal === 'first_aid'}
        onClose={() => setCommunityModal('none')}
      />
    </div>
  );
};
