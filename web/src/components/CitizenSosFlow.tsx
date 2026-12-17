import React, { useEffect, useState } from 'react';
import {
  Waves,
  Wind,
  Activity,
  Mountain,
  Flame,
  Building2,
  AlertCircle,
  LifeBuoy,
  HeartPulse,
  Utensils,
  Home,
  ShieldCheck,
  MapPin,
  ArrowLeft,
  ArrowRight,
  Send,
  MessageSquare,
  Plus,
  Minus,
  Check,
  Users,
  AlertTriangle,
} from 'lucide-react';
import { MapContainer, Marker, TileLayer, useMapEvents } from 'react-leaflet';
import { useAstra } from '../context/AstraContext';
import { MapRecenter, sosPinIcon } from '../lib/leafletHelpers';
import { reverseGeocodeNominatim } from '../services/geo';
import {
  buildCompactSmsHref,
  submitSos,
  updateCitizenSosInfo,
  type CloudSosRecord,
} from '../services/sos';
import type {
  DisasterType,
  GeoLocationData,
  NeedType,
  NetworkQuality,
  PeopleCounts,
} from '../types/astra';
import { ReadAloudButton, VoiceInputButton } from './SpeechControls';

const MapClickPicker: React.FC<{ onPick: (lat: number, lng: number) => void }> = ({ onPick }) => {
  useMapEvents({
    click(e) {
      onPick(Number(e.latlng.lat.toFixed(5)), Number(e.latlng.lng.toFixed(5)));
    },
  });
  return null;
};

const DISASTERS: Array<{
  id: DisasterType;
  labelKey: 'disaster_flood' | 'disaster_cyclone' | 'disaster_earthquake' | 'disaster_landslide' | 'disaster_fire' | 'disaster_collapse' | 'disaster_other';
  icon: React.ComponentType<{ className?: string }>;
  color: string;
}> = [
  { id: 'flood', labelKey: 'disaster_flood', icon: Waves, color: 'from-sky-700 to-blue-900 border-sky-400' },
  { id: 'cyclone', labelKey: 'disaster_cyclone', icon: Wind, color: 'from-cyan-700 to-slate-900 border-cyan-400' },
  { id: 'earthquake', labelKey: 'disaster_earthquake', icon: Activity, color: 'from-amber-700 to-orange-950 border-amber-400' },
  { id: 'landslide', labelKey: 'disaster_landslide', icon: Mountain, color: 'from-stone-700 to-stone-900 border-stone-400' },
  { id: 'fire', labelKey: 'disaster_fire', icon: Flame, color: 'from-red-700 to-rose-950 border-red-400' },
  { id: 'collapse', labelKey: 'disaster_collapse', icon: Building2, color: 'from-purple-800 to-slate-900 border-purple-400' },
  { id: 'other', labelKey: 'disaster_other', icon: AlertCircle, color: 'from-slate-700 to-slate-900 border-slate-400' },
];

const NEEDS: Array<{
  id: NeedType;
  labelKey: 'need_rescue' | 'need_medical' | 'need_food' | 'need_shelter' | 'need_other' | 'need_safe_report';
  icon: React.ComponentType<{ className?: string }>;
  activeCls: string;
}> = [
  { id: 'rescue', labelKey: 'need_rescue', icon: LifeBuoy, activeCls: 'border-red-500 bg-red-600 text-white' },
  { id: 'medical', labelKey: 'need_medical', icon: HeartPulse, activeCls: 'border-rose-500 bg-rose-600 text-white' },
  { id: 'food', labelKey: 'need_food', icon: Utensils, activeCls: 'border-amber-500 bg-amber-500 text-white' },
  { id: 'shelter', labelKey: 'need_shelter', icon: Home, activeCls: 'border-sky-500 bg-sky-600 text-white' },
  { id: 'other', labelKey: 'need_other', icon: AlertCircle, activeCls: 'border-slate-600 bg-slate-700 text-white' },
  { id: 'safe_report', labelKey: 'need_safe_report', icon: ShieldCheck, activeCls: 'border-emerald-500 bg-emerald-600 text-white' },
];

export const CitizenSosFlow: React.FC<{
  networkQuality: NetworkQuality;
  isProxyInitial?: boolean;
  existingActiveSos?: CloudSosRecord | null;
  onCancel: () => void;
  onSubmitted: (result: { queued: boolean; id: string }) => void;
}> = ({ networkQuality, isProxyInitial = false, existingActiveSos, onCancel, onSubmitted }) => {
  const { authUser, citizenProfile, language, settings, speakScreen, t } = useAstra();
  const isLite = networkQuality !== 'GOOD';

  const [step, setStep] = useState<1 | 2 | 3 | 4>(1);
  const [disasterType, setDisasterType] = useState<DisasterType>('flood');
  const [needs, setNeeds] = useState<NeedType[]>(['rescue']);
  const [people, setPeople] = useState<PeopleCounts>({
    total: 1,
    children: 0,
    elderly: 0,
    injured: 0,
    pregnant: 0,
    disabled: 0,
  });
  const [isProxy, setIsProxy] = useState(isProxyInitial);
  const [proxyNote, setProxyNote] = useState('');
  const [note, setNote] = useState('');

  const [location, setLocation] = useState<GeoLocationData>({
    lat: null,
    lng: null,
    accuracy: null,
    addressText: '',
    isApproximate: false,
    updatedAt: Date.now(),
  });
  const [gpsStatus, setGpsStatus] = useState<'searching' | 'ready' | 'unavailable'>('searching');
  const [showMapPicker, setShowMapPicker] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [duplicateConfirmed, setDuplicateConfirmed] = useState(false);

  useEffect(() => {
    if (!navigator.geolocation) {
      setGpsStatus('unavailable');
      return;
    }

    const watchId = navigator.geolocation.watchPosition(
      async (pos) => {
        const lat = Number(pos.coords.latitude.toFixed(6));
        const lng = Number(pos.coords.longitude.toFixed(6));
        const accuracy = Math.round(pos.coords.accuracy);
        setGpsStatus('ready');
        setLocation((prev) => ({
          ...prev,
          lat,
          lng,
          accuracy,
          isApproximate: false,
          updatedAt: Date.now(),
        }));

        if (networkQuality === 'GOOD') {
          const addr = await reverseGeocodeNominatim(lat, lng, language || 'en');
          if (addr) {
            setLocation((prev) => (prev.addressText ? prev : { ...prev, addressText: addr }));
          }
        }
      },
      () => {
        setGpsStatus('unavailable');
      },
      { enableHighAccuracy: true, maximumAge: 10000, timeout: 12000 }
    );

    return () => navigator.geolocation.clearWatch(watchId);
  }, [networkQuality, language]);

  const toggleNeed = (need: NeedType) => {
    if (need === 'safe_report') {
      setNeeds(['safe_report']);
      return;
    }
    setNeeds((prev) => {
      const cleaned = prev.filter((n) => n !== 'safe_report');
      if (cleaned.includes(need)) {
        const next = cleaned.filter((n) => n !== need);
        return next.length > 0 ? next : [need];
      }
      return [...cleaned, need];
    });
  };

  const handleVoiceDisaster = (transcript: string) => {
    const low = transcript.toLowerCase();
    if (low.includes('flood') || low.includes('water') || low.includes('వరద') || low.includes('बाढ़')) {
      setDisasterType('flood');
    } else if (low.includes('cyclone') || low.includes('storm') || low.includes('wind')) {
      setDisasterType('cyclone');
    } else if (low.includes('earth') || low.includes('quake') || low.includes('భూకంప')) {
      setDisasterType('earthquake');
    } else if (low.includes('landslide') || low.includes('mud')) {
      setDisasterType('landslide');
    } else if (low.includes('fire') || low.includes('burn') || low.includes('आग') || low.includes('అగ్ని')) {
      setDisasterType('fire');
    } else if (low.includes('collapse') || low.includes('building')) {
      setDisasterType('collapse');
    } else {
      setDisasterType('other');
      setNote((prev) => (prev ? `${prev}; ${transcript}` : transcript));
    }
    setStep(2);
  };

  const adjustCount = (field: keyof PeopleCounts, delta: number) => {
    setPeople((prev) => {
      const min = field === 'total' ? 1 : 0;
      const nextVal = Math.max(min, prev[field] + delta);
      const next = { ...prev, [field]: nextVal };
      const sumVuln =
        next.children + next.elderly + next.injured + next.pregnant + next.disabled;
      if (field !== 'total' && sumVuln > next.total) {
        next.total = sumVuln;
      }
      return next;
    });
  };

  const handleSend = async () => {
    setError(null);
    if (!authUser) {
      setError('Authentication not ready yet.');
      return;
    }
    if (location.lat === null && !location.addressText.trim()) {
      setError('Please wait for GPS or type/speak a nearby landmark or address.');
      return;
    }

    if (existingActiveSos && !isProxy && !duplicateConfirmed) {
      setDuplicateConfirmed(true);
      return;
    }

    setSubmitting(true);
    try {
      const finalLocation: GeoLocationData = {
        ...location,
        isApproximate: location.lat === null,
        addressText:
          location.addressText.trim() ||
          (location.lat !== null
            ? `${location.lat.toFixed(5)}, ${location.lng?.toFixed(5)}`
            : 'Approximate location'),
        updatedAt: Date.now(),
      };

      const res = await submitSos(
        {
          citizenId: authUser.uid,
          citizenName: citizenProfile?.name || '',
          citizenPhone: citizenProfile?.phone || '',
          isProxy,
          proxyNote: isProxy ? proxyNote : '',
          disasterType,
          needs,
          peopleCounts: people,
          location: finalLocation,
          networkQualityAtSend: networkQuality,
          note: note.trim(),
        },
        networkQuality
      );
      onSubmitted(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to send SOS.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleMergeExisting = async () => {
    if (!existingActiveSos || !authUser) return;
    setSubmitting(true);
    try {
      await updateCitizenSosInfo(
        existingActiveSos.id,
        authUser.uid,
        citizenProfile?.name || 'Citizen',
        {
          needs,
          peopleCounts: people,
          note: note.trim() || existingActiveSos.note,
        }
      );
      onSubmitted({ queued: false, id: existingActiveSos.id });
    } finally {
      setSubmitting(false);
    }
  };

  const smsFallback = buildCompactSmsHref({
    disasterType,
    needs,
    peopleTotal: people.total,
    location,
    note,
  });

  const stepTitles: Record<1 | 2 | 3 | 4, string> = {
    1: t('sos_step_1'),
    2: t('sos_step_2'),
    3: t('sos_step_3'),
    4: t('sos_step_4'),
  };

  useEffect(() => {
    if (settings.voiceOnlyMode) {
      speakScreen(stepTitles[step]);
    }
  }, [step, settings.voiceOnlyMode]);

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-5 max-w-xl mx-auto flex flex-col">
      <div className="flex items-center justify-between gap-2 mb-4">
        <button
          type="button"
          onClick={step === 1 ? onCancel : () => setStep((s) => (s - 1) as 1 | 2 | 3 | 4)}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm font-bold text-slate-700 hover:bg-slate-100"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>{step === 1 ? t('cancel') : t('back')}</span>
        </button>

        <div className="flex items-center gap-1.5">
          {[1, 2, 3, 4].map((n) => (
            <span
              key={n}
              className={`h-2.5 w-7 rounded-full ${
                n <= step ? 'bg-red-600' : 'bg-slate-200'
              }`}
            />
          ))}
        </div>

        <ReadAloudButton text={stepTitles[step]} />
      </div>

      {isLite && (
        <div className="mb-3 rounded-xl border border-amber-300 bg-amber-50 px-3 py-2 text-xs font-semibold text-amber-900">
          {t('lite_mode_notice')}
        </div>
      )}

      <h1 className="text-2xl font-black text-slate-900 mb-4">{stepTitles[step]}</h1>

      {step === 1 && (
        <div className="space-y-4 flex-1">
          <div className="flex justify-end">
            <VoiceInputButton onResult={handleVoiceDisaster} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            {DISASTERS.map((d) => {
              const Icon = d.icon;
              const selected = disasterType === d.id;
              return (
                <button
                  key={d.id}
                  type="button"
                  onClick={() => {
                    setDisasterType(d.id);
                    setStep(2);
                  }}
                  className={`hc-card flex flex-col items-center justify-center gap-2 rounded-2xl border-2 bg-gradient-to-br p-5 text-center transition active:scale-95 min-h-[115px] shadow-sm ${
                    d.color
                  } ${selected ? 'ring-3 ring-slate-900' : 'opacity-95'}`}
                >
                  <Icon className="h-9 w-9 text-white" />
                  <span className="text-base font-extrabold text-white">{t(d.labelKey)}</span>
                </button>
              );
            })}
          </div>
        </div>
      )}

      {step === 2 && (
        <div className="space-y-4 flex-1 flex flex-col">
          <div className="grid grid-cols-2 gap-3 flex-1">
            {NEEDS.map((nd) => {
              const Icon = nd.icon;
              const active = needs.includes(nd.id);
              return (
                <button
                  key={nd.id}
                  type="button"
                  onClick={() => toggleNeed(nd.id)}
                  className={`hc-card flex flex-col items-center justify-center gap-2 rounded-2xl border-2 p-4 text-center transition active:scale-95 min-h-[110px] shadow-xs ${
                    active
                      ? nd.activeCls
                      : 'border-slate-200 bg-white text-slate-700 hover:border-slate-400'
                  }`}
                >
                  <Icon className="h-8 w-8" />
                  <span className="text-sm font-extrabold">{t(nd.labelKey)}</span>
                  {active && <Check className="h-4 w-4 text-white" />}
                </button>
              );
            })}
          </div>
          <button
            type="button"
            onClick={() => setStep(3)}
            className="w-full flex items-center justify-center gap-2 rounded-2xl bg-red-600 hover:bg-red-700 py-4 text-lg font-extrabold text-white shadow-md"
          >
            <span>{t('continue')}</span>
            <ArrowRight className="h-5 w-5" />
          </button>
        </div>
      )}

      {step === 3 && (
        <div className="space-y-4 flex-1 flex flex-col">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
            <div className="flex items-center justify-between mb-3">
              <span className="flex items-center gap-2 text-base font-extrabold text-slate-900">
                <Users className="h-5 w-5 text-sky-600" />
                {t('total_people')}
              </span>
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={() => adjustCount('total', -1)}
                  className="h-11 w-11 rounded-xl bg-slate-100 flex items-center justify-center text-slate-900 border border-slate-300"
                >
                  <Minus className="h-5 w-5" />
                </button>
                <span className="text-3xl font-black text-slate-900 w-10 text-center">
                  {people.total}
                </span>
                <button
                  type="button"
                  onClick={() => adjustCount('total', 1)}
                  className="h-11 w-11 rounded-xl bg-red-600 flex items-center justify-center text-white"
                >
                  <Plus className="h-5 w-5" />
                </button>
              </div>
            </div>
            <div className="grid grid-cols-5 gap-2">
              {[1, 2, 4, 6, 10].map((val) => (
                <button
                  key={val}
                  type="button"
                  onClick={() =>
                    setPeople((p) => {
                      const sumVuln = p.children + p.elderly + p.injured + p.pregnant + p.disabled;
                      return { ...p, total: Math.max(val, sumVuln) };
                    })
                  }
                  className={`rounded-xl py-2 text-sm font-extrabold border ${
                    people.total === val
                      ? 'border-sky-600 bg-sky-600 text-white'
                      : 'border-slate-300 bg-slate-50 text-slate-700'
                  }`}
                >
                  {val === 10 ? '10+' : val}
                </button>
              ))}
            </div>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2.5 flex-1 shadow-xs">
            {(
              [
                ['children', 'vulnerable_children'],
                ['elderly', 'vulnerable_elderly'],
                ['injured', 'vulnerable_injured'],
                ['pregnant', 'vulnerable_pregnant'],
                ['disabled', 'vulnerable_disabled'],
              ] as const
            ).map(([key, labelKey]) => (
              <div key={key} className="flex items-center justify-between">
                <span className="text-sm font-bold text-slate-800">{t(labelKey)}</span>
                <div className="flex items-center gap-2.5">
                  <button
                    type="button"
                    onClick={() => adjustCount(key, -1)}
                    className="h-9 w-9 rounded-lg bg-slate-100 border border-slate-300 text-slate-900 flex items-center justify-center"
                  >
                    <Minus className="h-4 w-4" />
                  </button>
                  <span className="w-6 text-center font-extrabold text-slate-900">{people[key]}</span>
                  <button
                    type="button"
                    onClick={() => adjustCount(key, 1)}
                    className="h-9 w-9 rounded-lg bg-slate-100 border border-slate-300 text-slate-900 flex items-center justify-center"
                  >
                    <Plus className="h-4 w-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>

          <button
            type="button"
            onClick={() => setStep(4)}
            className="w-full flex items-center justify-center gap-2 rounded-2xl bg-red-600 hover:bg-red-700 py-4 text-lg font-extrabold text-white shadow-md"
          >
            <span>{t('continue')}</span>
            <ArrowRight className="h-5 w-5" />
          </button>
        </div>
      )}

      {step === 4 && (
        <div className="space-y-4 flex-1 pb-8">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2 shadow-xs">
            <div className="flex items-center justify-between">
              <span className="flex items-center gap-2 text-sm font-bold text-sky-700">
                <MapPin className="h-4 w-4" />
                {gpsStatus === 'searching'
                  ? t('getting_gps')
                  : gpsStatus === 'ready' && location.lat !== null
                    ? `${location.lat.toFixed(5)}, ${location.lng?.toFixed(5)}`
                    : 'GPS unavailable — enter landmark below'}
              </span>
              {location.accuracy !== null && (
                <span className="rounded-lg bg-emerald-50 border border-emerald-200 px-2 py-0.5 text-xs font-bold text-emerald-700">
                  {t('gps_accuracy')}: ±{location.accuracy}m
                </span>
              )}
            </div>

            {!isLite && (
              <button
                type="button"
                onClick={() => setShowMapPicker((v) => !v)}
                className="text-xs font-bold text-sky-600 underline"
              >
                {showMapPicker ? 'Hide map picker' : 'Adjust pin on map'}
              </button>
            )}

            {!isLite && showMapPicker && (
              <div className="h-44 rounded-xl overflow-hidden border border-slate-300">
                <MapContainer
                  center={[location.lat ?? 17.385, location.lng ?? 78.4867]}
                  zoom={14}
                  className="h-full w-full"
                >
                  <TileLayer
                    attribution="&copy; OpenStreetMap"
                    url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
                  />
                  <MapClickPicker
                    onPick={(lat, lng) =>
                      setLocation((prev) => ({
                        ...prev,
                        lat,
                        lng,
                        accuracy: 25,
                        isApproximate: false,
                        updatedAt: Date.now(),
                      }))
                    }
                  />
                  {location.lat !== null && location.lng !== null && (
                    <>
                      <MapRecenter lat={location.lat} lng={location.lng} />
                      <Marker position={[location.lat, location.lng]} icon={sosPinIcon} />
                    </>
                  )}
                </MapContainer>
              </div>
            )}
          </div>

          <div>
            <label className="block text-sm font-semibold text-slate-700 mb-1.5">
              {t('address_or_landmark')}
            </label>
            <div className="flex gap-2">
              <input
                type="text"
                value={location.addressText}
                onChange={(e) =>
                  setLocation((prev) => ({ ...prev, addressText: e.target.value }))
                }
                placeholder="Near temple, school, street..."
                className="flex-1 rounded-xl border border-slate-300 bg-white px-3.5 py-3 text-sm text-slate-900"
              />
              <VoiceInputButton
                compact
                onResult={(txt) =>
                  setLocation((prev) => ({ ...prev, addressText: txt }))
                }
              />
            </div>
          </div>

          <div>
            <label className="block text-sm font-semibold text-slate-700 mb-1.5">
              {t('short_note')}
            </label>
            <div className="flex gap-2">
              <input
                type="text"
                value={note}
                onChange={(e) => setNote(e.target.value)}
                placeholder="Water rising on ground floor..."
                className="flex-1 rounded-xl border border-slate-300 bg-white px-3.5 py-3 text-sm text-slate-900"
              />
              <VoiceInputButton compact onResult={(txt) => setNote(txt)} />
            </div>
          </div>

          <label className="flex items-center justify-between rounded-xl border border-slate-200 bg-white px-4 py-3 cursor-pointer">
            <span className="text-sm font-semibold text-slate-800">
              {t('proxy_sos_button')}
            </span>
            <input
              type="checkbox"
              checked={isProxy}
              onChange={(e) => setIsProxy(e.target.checked)}
              className="h-5 w-5 accent-amber-500"
            />
          </label>
          {isProxy && (
            <input
              type="text"
              value={proxyNote}
              onChange={(e) => setProxyNote(e.target.value)}
              placeholder="Neighbour name / house details"
              className="w-full rounded-xl border border-amber-300 bg-white px-3.5 py-2.5 text-sm text-slate-900"
            />
          )}

          {duplicateConfirmed && existingActiveSos && (
            <div className="rounded-2xl border border-amber-400 bg-amber-50 p-4 space-y-2">
              <div className="flex items-center gap-2 font-bold text-amber-900 text-sm">
                <AlertTriangle className="h-5 w-5 shrink-0 text-amber-600" />
                <span>You already have an active SOS ({existingActiveSos.disasterType}).</span>
              </div>
              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={handleMergeExisting}
                  className="rounded-xl bg-amber-500 text-white font-extrabold py-2.5 text-xs"
                >
                  Update Existing SOS
                </button>
                <button
                  type="button"
                  onClick={handleSend}
                  className="rounded-xl bg-red-600 text-white font-extrabold py-2.5 text-xs"
                >
                  Send Separate SOS
                </button>
              </div>
            </div>
          )}

          {error && (
            <div className="rounded-xl border border-red-300 bg-red-50 p-3 text-sm text-red-800">
              {error}
            </div>
          )}

          <button
            type="button"
            disabled={submitting}
            onClick={handleSend}
            className={`w-full flex items-center justify-center gap-2 rounded-2xl py-4 text-lg font-black text-white shadow-xl disabled:opacity-60 ${
              networkQuality === 'OFFLINE'
                ? 'bg-amber-600 hover:bg-amber-700'
                : 'bg-red-600 hover:bg-red-700'
            }`}
          >
            <Send className="h-5 w-5" />
            <span>
              {networkQuality === 'OFFLINE' ? t('save_offline_sos') : t('send_sos_now')}
            </span>
          </button>

          {networkQuality === 'OFFLINE' && (
            <a
              href={smsFallback.href}
              className="w-full flex items-center justify-center gap-2 rounded-2xl border border-sky-300 bg-sky-50 py-3.5 text-base font-bold text-sky-800 hover:bg-sky-100"
            >
              <MessageSquare className="h-5 w-5" />
              <span>
                {t('send_as_sms')} ({smsFallback.helpline})
              </span>
            </a>
          )}
        </div>
      )}
    </div>
  );
};
