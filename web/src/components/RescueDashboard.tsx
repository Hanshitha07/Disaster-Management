import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Circle, CircleMarker, MapContainer, Marker, Popup, TileLayer } from 'react-leaflet';
import { sosPinIcon } from '../lib/leafletHelpers';
import {
  Bell,
  FileText,
  Layers,
  LogOut,
  MapPin,
  Radio,
  Satellite,
  Search,
  Settings,
  Siren,
  Users,
  AlertTriangle,
  WifiOff,
  CheckCircle2,
} from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import { useNetworkStatus } from '../hooks/useNetworkStatus';
import { signOutCurrentUser } from '../services/auth';
import {
  subscribeDangerZones,
  subscribeRescueMissingPersons,
  subscribeSafePlaces,
} from '../services/community';
import { haversineDistanceKm, haversineDistanceMeters } from '../services/geo';
import {
  computeSosPriority,
  findDuplicateSosPairs,
  flushOfflineRescueUpdates,
  mergeDuplicateSos,
  subscribeRescueSosList,
} from '../services/rescue';
import { updateTeamLiveLocation } from '../services/routing';
import type {
  DangerZone,
  DisasterType,
  MissingPersonReport,
  NeedType,
  SafePlace,
  SatelliteSummarySnapshot,
  SosDocument,
} from '../types/astra';
import {
  BroadcastAlertsTab,
  MissingPersonsTab,
  SafePlacesAndHazardsTab,
  TeamAndHelplinesTab,
} from './RescueOperationsTabs';
import { RescueReports } from './RescueReports';
import { RescueSatellitePanel } from './RescueSatellitePanel';
import { RescueSosDetail } from './RescueSosDetail';
import { ReadAloudButton } from './SpeechControls';

type DashboardTab = 'sos' | 'missing' | 'places' | 'alerts' | 'satellite' | 'reports' | 'team';

export const RescueDashboard: React.FC<{ onOpenSettings: () => void }> = ({
  onOpenSettings,
}) => {
  const { rescueUser, rescueTeam, t } = useAstra();
  const net = useNetworkStatus(false);
  const [tab, setTab] = useState<DashboardTab>('sos');
  const [showAllAreas, setShowAllAreas] = useState(false);

  const [sosList, setSosList] = useState<SosDocument[]>([]);
  const [missingList, setMissingList] = useState<MissingPersonReport[]>([]);
  const [safePlaces, setSafePlaces] = useState<SafePlace[]>([]);
  const [dangerZones, setDangerZones] = useState<DangerZone[]>([]);

  const [selectedSosId, setSelectedSosId] = useState<string | null>(null);
  const [newSosBanner, setNewSosBanner] = useState<string | null>(null);
  const knownSosIdsRef = useRef<Set<string> | null>(null);

  // Filters
  const [filterStatus, setFilterStatus] = useState<string>('ACTIVE');
  const [filterDisaster, setFilterDisaster] = useState<DisasterType | 'ALL'>('ALL');
  const [filterNeed, setFilterNeed] = useState<NeedType | 'ALL'>('ALL');
  const [sortBy, setSortBy] = useState<'priority' | 'newest' | 'nearest' | 'oldest'>('priority');
  const [showHeatmap, setShowHeatmap] = useState(false);

  // Satellite risk map feeding into SOS priority score
  const [satRiskMap, setSatRiskMap] = useState<Record<string, number>>({});
  const [satSummary, setSatSummary] = useState<SatelliteSummarySnapshot | null>(null);
  const lastTeamGpsRef = useRef<{ lat: number; lng: number; at: number } | null>(null);

  const playNewSosAlert = () => {
    try {
      const ctx = new AudioContext();
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'triangle';
      osc.frequency.value = 880;
      gain.gain.value = 0.2;
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start();
      window.setTimeout(() => {
        osc.stop();
        void ctx.close();
      }, 450);
    } catch {
      // AudioContext blocked before user gesture
    }
    if (navigator.vibrate) {
      navigator.vibrate([300, 150, 300]);
    }
  };

  useEffect(() => {
    if (!rescueTeam) return;
    const u1 = subscribeRescueSosList(rescueTeam.id, showAllAreas, (items) => {
      setSosList(items);
      if (knownSosIdsRef.current === null) {
        knownSosIdsRef.current = new Set(items.map((i) => i.id));
      } else {
        const brandNew = items.find(
          (i) => i.status === 'NEW' && !knownSosIdsRef.current!.has(i.id)
        );
        if (brandNew) {
          setNewSosBanner(
            `NEW SOS: ${brandNew.disasterType.toUpperCase()} • ${brandNew.peopleCounts.total} people (${brandNew.location.addressText})`
          );
          playNewSosAlert();
        }
        items.forEach((i) => knownSosIdsRef.current!.add(i.id));
      }
    });
    const u2 = subscribeRescueMissingPersons(rescueTeam.id, showAllAreas, setMissingList);
    const u3 = subscribeSafePlaces(setSafePlaces);
    const u4 = subscribeDangerZones(setDangerZones);
    return () => {
      u1();
      u2();
      u3();
      u4();
    };
  }, [rescueTeam?.id, showAllAreas]);

  // Team live GPS sharing + offline update flush
  useEffect(() => {
    if (!rescueTeam || !navigator.geolocation) return;
    const onOnline = () => void flushOfflineRescueUpdates();
    window.addEventListener('online', onOnline);
    void flushOfflineRescueUpdates();

    const watchId = navigator.geolocation.watchPosition(
      (pos) => {
        const now = Date.now();
        const pt = {
          lat: Number(pos.coords.latitude.toFixed(6)),
          lng: Number(pos.coords.longitude.toFixed(6)),
        };
        const prev = lastTeamGpsRef.current;
        if (prev && now - prev.at < 12000) return;
        if (prev && haversineDistanceMeters(prev, pt) < 20) return;
        lastTeamGpsRef.current = { ...pt, at: now };
        void updateTeamLiveLocation(rescueTeam.id, pt);
      },
      () => {},
      { enableHighAccuracy: true, maximumAge: 10000, timeout: 15000 }
    );

    return () => {
      window.removeEventListener('online', onOnline);
      navigator.geolocation.clearWatch(watchId);
    };
  }, [rescueTeam?.id]);

  const duplicateMap = useMemo(() => findDuplicateSosPairs(sosList), [sosList]);

  const filteredSos = useMemo(() => {
    if (!rescueTeam) return [];
    const teamOrigin = rescueTeam.liveLocation || rescueTeam.area.center;

    return sosList
      .filter((s) => !s.mergedIntoId)
      .filter((s) => {
        if (filterStatus === 'ACTIVE') {
          return s.status !== 'RESOLVED' && s.status !== 'CANCELLED';
        }
        if (filterStatus === 'ALL') return true;
        return s.status === filterStatus;
      })
      .filter((s) => (filterDisaster === 'ALL' ? true : s.disasterType === filterDisaster))
      .filter((s) => (filterNeed === 'ALL' ? true : s.needs.includes(filterNeed)))
      .sort((a, b) => {
        if (sortBy === 'priority') {
          return (
            computeSosPriority(b, satRiskMap[b.id]).score -
            computeSosPriority(a, satRiskMap[a.id]).score
          );
        }
        if (sortBy === 'newest') return b.createdAt - a.createdAt;
        if (sortBy === 'oldest') return a.createdAt - b.createdAt;
        const da =
          a.location.lat !== null && a.location.lng !== null
            ? haversineDistanceKm(teamOrigin, { lat: a.location.lat, lng: a.location.lng })
            : 9999;
        const dbDist =
          b.location.lat !== null && b.location.lng !== null
            ? haversineDistanceKm(teamOrigin, { lat: b.location.lat, lng: b.location.lng })
            : 9999;
        return da - dbDist;
      });
  }, [sosList, rescueTeam, filterStatus, filterDisaster, filterNeed, sortBy, satRiskMap]);

  if (!rescueTeam || !rescueUser) return null;

  const selectedSos = sosList.find((s) => s.id === selectedSosId);
  if (selectedSos) {
    return (
      <div className="min-h-screen bg-slate-50 px-4 py-4 max-w-5xl mx-auto">
        <RescueSosDetail
          sos={selectedSos}
          safePlaces={safePlaces}
          satelliteRisk={satRiskMap[selectedSos.id]}
          onBack={() => setSelectedSosId(null)}
        />
      </div>
    );
  }

  const activeSosCount = sosList.filter(
    (s) => s.status !== 'RESOLVED' && s.status !== 'CANCELLED' && !s.mergedIntoId
  ).length;
  const outstandingNeeds = sosList
    .filter((s) => s.status !== 'RESOLVED' && s.status !== 'CANCELLED' && !s.mergedIntoId)
    .reduce(
      (acc, s) => {
        if (s.needs.includes('rescue')) acc.rescue += 1;
        if (s.needs.includes('medical')) acc.medical += 1;
        if (s.needs.includes('food')) acc.food += 1;
        return acc;
      },
      { rescue: 0, medical: 0, food: 0 }
    );

  return (
    <div className="min-h-screen bg-slate-50 px-3 sm:px-6 py-4 max-w-6xl mx-auto space-y-4 pb-12">
      {/* Top Bar */}
      <header className="no-print flex flex-wrap items-center justify-between gap-3 border-b border-slate-200 pb-3">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-sky-100 border border-sky-300">
            <Siren className="h-6 w-6 text-sky-600" />
          </div>
          <div>
            <h1 className="text-lg sm:text-xl font-black text-slate-900">
              {rescueTeam.teamName} ({rescueTeam.teamType})
            </h1>
            <p className="text-xs text-slate-600">
              {rescueUser.displayName} • {rescueUser.role.toUpperCase()} • Area:{' '}
              {rescueTeam.area.name}
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {net.effectiveQuality === 'OFFLINE' && (
            <span className="inline-flex items-center gap-1 rounded-xl bg-amber-50 border border-amber-300 px-2.5 py-1.5 text-xs font-bold text-amber-800">
              <WifiOff className="h-3.5 w-3.5" />
              <span>Offline Queue Mode</span>
            </span>
          )}
          {rescueUser.role === 'admin' && (
            <button
              type="button"
              onClick={() => setShowAllAreas((v) => !v)}
              className={`rounded-xl border px-3 py-2 text-xs font-extrabold ${
                showAllAreas
                  ? 'border-amber-400 bg-amber-100 text-amber-900'
                  : 'border-slate-300 bg-white text-slate-700'
              }`}
            >
              {showAllAreas ? 'All Areas (Admin)' : 'My Area Only'}
            </button>
          )}
          <ReadAloudButton
            text={`${rescueTeam.teamName}. ${activeSosCount} active SOS requests.`}
          />
          <button
            type="button"
            onClick={onOpenSettings}
            aria-label={t('settings')}
            className="rounded-xl border border-slate-300 bg-white p-2.5 text-slate-700"
          >
            <Settings className="h-5 w-5" />
          </button>
          <button
            type="button"
            onClick={() => void signOutCurrentUser()}
            className="rounded-xl border border-slate-300 bg-white p-2.5 text-red-600"
            aria-label={t('sign_out')}
          >
            <LogOut className="h-5 w-5" />
          </button>
        </div>
      </header>

      {newSosBanner && (
        <div className="no-print rounded-2xl border-2 border-red-500 bg-red-50 p-3 flex items-center justify-between gap-2 animate-pulse">
          <span className="text-sm font-black text-red-900">{newSosBanner}</span>
          <button
            type="button"
            onClick={() => setNewSosBanner(null)}
            className="rounded-lg bg-red-600 px-2.5 py-1 text-xs font-bold text-white"
          >
            Dismiss
          </button>
        </div>
      )}

      {/* Needs & Inventory Summary Widgets */}
      <div className="no-print grid grid-cols-2 sm:grid-cols-4 gap-2.5 text-xs">
        <div className="rounded-2xl border border-slate-200 bg-white p-3 shadow-xs">
          <div className="text-slate-500 font-bold">Active SOS</div>
          <div className="text-xl font-black text-red-600">{activeSosCount}</div>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-3 shadow-xs">
          <div className="text-slate-500 font-bold">Outstanding Needs</div>
          <div className="font-black text-slate-900 mt-0.5">
            Rescue {outstandingNeeds.rescue} • Med {outstandingNeeds.medical} • Food{' '}
            {outstandingNeeds.food}
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-3 shadow-xs">
          <div className="text-slate-500 font-bold">Team Inventory</div>
          <div className="font-black text-emerald-700 mt-0.5">
            {rescueTeam.inventory.personnelAvailable} staff • {rescueTeam.inventory.vehiclesAvailable} veh •{' '}
            {rescueTeam.inventory.foodPackets} food
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-3 shadow-xs">
          <div className="text-slate-500 font-bold">Missing / Safe Places</div>
          <div className="font-black text-sky-700 mt-0.5">
            {missingList.filter((m) => m.status === 'NEW' || m.status === 'SEARCHING').length} missing •{' '}
            {safePlaces.length} shelters
          </div>
        </div>
      </div>

      {/* Navigation Tabs */}
      <nav className="no-print flex gap-1.5 overflow-x-auto pb-1">
        {(
          [
            ['sos', 'SOS Queue', Radio],
            ['missing', 'Missing Persons', Search],
            ['places', 'Safe Places & Hazards', MapPin],
            ['alerts', 'Broadcast Alert', Bell],
            ['satellite', 'Satellite Fusion', Satellite],
            ['reports', 'Reports', FileText],
            ['team', 'Team & Helplines', Users],
          ] as const
        ).map(([id, label, Icon]) => (
          <button
            key={id}
            type="button"
            onClick={() => setTab(id)}
            className={`inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-extrabold whitespace-nowrap border transition ${
              tab === id
                ? 'border-sky-600 bg-sky-600 text-white'
                : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-100'
            }`}
          >
            <Icon className="h-4 w-4" />
            <span>{label}</span>
          </button>
        ))}
      </nav>

      {tab === 'sos' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
          <div className="lg:col-span-7 space-y-3">
            {/* Filters */}
            <div className="flex flex-wrap gap-2 text-xs">
              <select
                value={filterStatus}
                onChange={(e) => setFilterStatus(e.target.value)}
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900 font-bold"
              >
                <option value="ACTIVE">Active SOS</option>
                <option value="ALL">All Statuses</option>
                <option value="NEW">NEW</option>
                <option value="ACCEPTED">ACCEPTED</option>
                <option value="DISPATCHED">DISPATCHED</option>
                <option value="ESCALATED">ESCALATED</option>
                <option value="RESOLVED">RESOLVED</option>
              </select>
              <select
                value={filterDisaster}
                onChange={(e) => setFilterDisaster(e.target.value as DisasterType | 'ALL')}
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
              >
                <option value="ALL">All Disasters</option>
                <option value="flood">Flood</option>
                <option value="cyclone">Cyclone</option>
                <option value="earthquake">Earthquake</option>
                <option value="landslide">Landslide</option>
                <option value="fire">Fire</option>
                <option value="collapse">Collapse</option>
              </select>
              <select
                value={filterNeed}
                onChange={(e) => setFilterNeed(e.target.value as NeedType | 'ALL')}
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
              >
                <option value="ALL">All Needs</option>
                <option value="rescue">Rescue</option>
                <option value="medical">Medical</option>
                <option value="food">Food/Water</option>
                <option value="shelter">Shelter</option>
              </select>
              <select
                value={sortBy}
                onChange={(e) => setSortBy(e.target.value as typeof sortBy)}
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sky-700 font-bold"
              >
                <option value="priority">Sort: Priority</option>
                <option value="newest">Sort: Newest</option>
                <option value="nearest">Sort: Nearest</option>
                <option value="oldest">Sort: Longest Waiting</option>
              </select>
            </div>

            {filteredSos.length === 0 ? (
              <div className="rounded-3xl border border-dashed border-slate-300 bg-white p-10 text-center">
                <p className="text-lg font-bold text-slate-600">{t('no_active_sos')}</p>
              </div>
            ) : (
              filteredSos.map((s) => {
                const pri = computeSosPriority(s, satRiskMap[s.id]);
                const teamPos = rescueTeam.liveLocation || rescueTeam.area.center;
                const distKm =
                  s.location.lat !== null && s.location.lng !== null
                    ? haversineDistanceKm(teamPos, {
                        lat: s.location.lat,
                        lng: s.location.lng,
                      }).toFixed(1)
                    : null;
                const ageMin = Math.max(0, Math.round((Date.now() - s.createdAt) / 60000));
                const locSecAgo = Math.max(0, Math.round((Date.now() - s.location.updatedAt) / 1000));
                const dupPrimary = duplicateMap.get(s.id);
                const needsEscalation =
                  s.status === 'NEW' && ageMin >= (rescueTeam.escalationMinutes || 10);

                return (
                  <div
                    key={s.id}
                    className={`rounded-2xl border p-4 space-y-2 transition shadow-xs ${
                      pri.level === 'CRITICAL'
                        ? 'border-red-400 bg-red-50'
                        : pri.level === 'HIGH'
                          ? 'border-amber-400 bg-amber-50'
                          : 'border-slate-200 bg-white'
                    }`}
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <span className="text-base font-black uppercase text-slate-900">
                          {s.disasterType}
                        </span>
                        <span
                          className={`rounded-full px-2.5 py-0.5 text-xs font-black ${
                            pri.level === 'CRITICAL'
                              ? 'bg-red-600 text-white'
                              : pri.level === 'HIGH'
                                ? 'bg-amber-500 text-white'
                                : 'bg-sky-100 text-sky-800'
                          }`}
                        >
                          {pri.score} {pri.level}
                        </span>
                        <span className="rounded-full bg-slate-100 border border-slate-200 px-2.5 py-0.5 text-xs font-bold text-slate-700">
                          {s.status}
                        </span>
                      </div>

                      <button
                        type="button"
                        onClick={() => setSelectedSosId(s.id)}
                        className="rounded-xl bg-sky-600 hover:bg-sky-700 px-3.5 py-1.5 text-xs font-extrabold text-white"
                      >
                        Open / Dispatch
                      </button>
                    </div>

                    <div className="flex flex-wrap gap-1.5">
                      {s.needs.map((n) => (
                        <span
                          key={n}
                          className="rounded-lg bg-slate-100 border border-slate-200 px-2 py-0.5 text-[11px] font-bold text-slate-800 uppercase"
                        >
                          {n}
                        </span>
                      ))}
                      {s.outsideCoverageArea && (
                        <span className="rounded-lg bg-amber-100 px-2 py-0.5 text-[11px] font-bold text-amber-800">
                          Outside coverage area
                        </span>
                      )}
                      {needsEscalation && (
                        <span className="rounded-lg bg-red-100 px-2 py-0.5 text-[11px] font-bold text-red-800">
                          Unaccepted &gt;{rescueTeam.escalationMinutes}m — Escalate
                        </span>
                      )}
                    </div>

                    <div className="text-xs text-slate-700">
                      <strong>{s.peopleCounts.total} people</strong> (Inj:{' '}
                      {s.peopleCounts.injured}, Eld: {s.peopleCounts.elderly}, Child:{' '}
                      {s.peopleCounts.children}) • {s.location.addressText}
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-500">
                      <span>
                        {distKm ? `${distKm} km away • ` : ''}
                        Sent {ageMin}m ago • Signal: {s.networkQualityAtSend} • GPS:{' '}
                        {locSecAgo < 60 ? `updating ${locSecAgo}s ago` : `${Math.round(locSecAgo / 60)}m ago`}
                      </span>
                      {s.assignedTeamName && (
                        <span className="text-emerald-700 font-bold flex items-center gap-1">
                          <CheckCircle2 className="h-3.5 w-3.5" />
                          {s.assignedTeamName}
                        </span>
                      )}
                    </div>

                    {dupPrimary && (
                      <div className="flex items-center justify-between rounded-xl border border-amber-300 bg-amber-50 px-3 py-1.5 text-xs text-amber-900">
                        <span className="flex items-center gap-1.5">
                          <AlertTriangle className="h-3.5 w-3.5" />
                          Possible duplicate of {dupPrimary.disasterType} ({dupPrimary.id.slice(0, 5)})
                        </span>
                        <button
                          type="button"
                          onClick={() => void mergeDuplicateSos(dupPrimary, s, rescueUser)}
                          className="rounded-lg bg-amber-500 px-2 py-1 text-[11px] font-black text-white"
                        >
                          Merge
                        </button>
                      </div>
                    )}
                  </div>
                );
              })
            )}
          </div>

          {/* Live Map */}
          <div className="lg:col-span-5 space-y-2">
            <div className="flex items-center justify-between text-xs">
              <span className="font-bold text-slate-700">Live Area Map</span>
              <button
                type="button"
                onClick={() => setShowHeatmap((v) => !v)}
                className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1 font-bold ${
                  showHeatmap
                    ? 'border-amber-400 bg-amber-100 text-amber-900'
                    : 'border-slate-300 bg-white text-slate-700'
                }`}
              >
                <Layers className="h-3.5 w-3.5" />
                <span>SOS Density Circles</span>
              </button>
            </div>

            <div className="h-[460px] rounded-2xl overflow-hidden border border-slate-300 sticky top-4">
              <MapContainer
                center={[rescueTeam.area.center.lat, rescueTeam.area.center.lng]}
                zoom={11}
                className="h-full w-full"
              >
                <TileLayer
                  attribution="&copy; OpenStreetMap"
                  url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
                />
                <Circle
                  center={[rescueTeam.area.center.lat, rescueTeam.area.center.lng]}
                  radius={rescueTeam.area.radiusKm * 1000}
                  pathOptions={{ color: '#38bdf8', fillOpacity: 0.05 }}
                />
                {rescueTeam.liveLocation && (
                  <CircleMarker
                    center={[rescueTeam.liveLocation.lat, rescueTeam.liveLocation.lng]}
                    radius={9}
                    pathOptions={{ color: '#22c55e', fillColor: '#22c55e', fillOpacity: 0.9 }}
                  >
                    <Popup>{rescueTeam.teamName} (Live Vehicle GPS)</Popup>
                  </CircleMarker>
                )}
                {filteredSos
                  .filter((s) => s.location.lat !== null && s.location.lng !== null)
                  .map((s) => (
                    <React.Fragment key={s.id}>
                      {showHeatmap && (
                        <Circle
                          center={[s.location.lat!, s.location.lng!]}
                          radius={450}
                          pathOptions={{ color: '#ef4444', fillColor: '#ef4444', fillOpacity: 0.25 }}
                        />
                      )}
                      <Marker
                        position={[s.location.lat!, s.location.lng!]}
                        icon={sosPinIcon}
                      >
                        <Popup>
                          <strong>{s.disasterType.toUpperCase()}</strong> ({s.peopleCounts.total} ppl)
                          <br />
                          <button
                            type="button"
                            onClick={() => setSelectedSosId(s.id)}
                            className="text-sky-600 underline font-bold mt-1"
                          >
                            Open SOS
                          </button>
                        </Popup>
                      </Marker>
                    </React.Fragment>
                  ))}
              </MapContainer>
            </div>
          </div>
        </div>
      )}

      {tab === 'missing' && <MissingPersonsTab reports={missingList} team={rescueTeam} />}
      {tab === 'places' && (
        <SafePlacesAndHazardsTab
          safePlaces={safePlaces}
          dangerZones={dangerZones}
          team={rescueTeam}
        />
      )}
      {tab === 'alerts' && <BroadcastAlertsTab team={rescueTeam} safePlaces={safePlaces} />}
      {tab === 'satellite' && (
        <RescueSatellitePanel
          team={rescueTeam}
          sosList={sosList}
          onRiskScored={(riskMap, summary) => {
            setSatRiskMap(riskMap);
            setSatSummary(summary);
          }}
        />
      )}
      {tab === 'reports' && (
        <RescueReports
          team={rescueTeam}
          sosList={sosList}
          missingList={missingList}
          safePlaces={safePlaces}
          satelliteSummary={satSummary}
        />
      )}
      {tab === 'team' && <TeamAndHelplinesTab team={rescueTeam} currentUser={rescueUser} />}
    </div>
  );
};
