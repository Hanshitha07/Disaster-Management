import React, { useEffect, useState } from 'react';
import { MapContainer, Marker, Polyline, Popup, TileLayer, Circle } from 'react-leaflet';
import { MapRecenter, safePinIcon } from '../lib/leafletHelpers';
import {
  X,
  Search,
  MapPin,
  Bell,
  BookOpen,
  Users,
  Plus,
  Trash2,
  Share2,
  Navigation,
  Volume2,
  AlertTriangle,
  Camera,
  Loader2,
  PhoneCall,
} from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import { FIRST_AID_TOPICS } from '../data/firstAid';
import { saveCitizenProfile } from '../services/auth';
import {
  createMissingPersonReport,
  fetchOsmSafePlacesOverpass,
  registerWebPushToken,
  subscribeAlerts,
  subscribeCitizenMissingPersons,
  subscribeDangerZones,
  subscribeSafePlaces,
} from '../services/community';
import { haversineDistanceKm } from '../services/geo';
import { createOrUpdateLiveShare, fetchOsrmRoute } from '../services/routing';
import type {
  AlertBroadcast,
  DangerZone,
  EmergencyContact,
  MissingPersonReport,
  NetworkQuality,
  SafePlace,
} from '../types/astra';
import { ReadAloudButton, VoiceInputButton } from './SpeechControls';

export const MissingPersonModal: React.FC<{
  open: boolean;
  networkQuality: NetworkQuality;
  onClose: () => void;
}> = ({ open, networkQuality, onClose }) => {
  const { authUser, citizenProfile } = useAstra();
  const [reports, setReports] = useState<MissingPersonReport[]>([]);
  const [personName, setPersonName] = useState('');
  const [age, setAge] = useState('');
  const [gender, setGender] = useState<MissingPersonReport['gender']>('unknown');
  const [description, setDescription] = useState('');
  const [lastSeenPlace, setLastSeenPlace] = useState('');
  const [lastSeenTime, setLastSeenTime] = useState('');
  const [photoFile, setPhotoFile] = useState<File | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open || !authUser) return;
    return subscribeCitizenMissingPersons(authUser.uid, setReports);
  }, [open, authUser]);

  if (!open) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!authUser) return;
    setError(null);
    setSubmitting(true);

    let lat: number | null = null;
    let lng: number | null = null;
    try {
      const pos = await new Promise<GeolocationPosition>((resolve, reject) =>
        navigator.geolocation.getCurrentPosition(resolve, reject, { timeout: 5000 })
      );
      lat = Number(pos.coords.latitude.toFixed(5));
      lng = Number(pos.coords.longitude.toFixed(5));
    } catch {
      // Optional GPS
    }

    try {
      await createMissingPersonReport({
        reporterId: authUser.uid,
        reporterName: citizenProfile?.name || 'Citizen Reporter',
        reporterPhone: citizenProfile?.phone || '',
        personName,
        age: age ? Number(age) : null,
        gender,
        description,
        lastSeenPlace,
        lastSeenTime,
        location: {
          lat,
          lng,
          accuracy: lat !== null ? 50 : null,
          addressText: lastSeenPlace,
          isApproximate: lat === null,
          updatedAt: Date.now(),
        },
        photoFile: networkQuality === 'GOOD' ? photoFile : null,
      });
      setPersonName('');
      setAge('');
      setDescription('');
      setLastSeenPlace('');
      setLastSeenTime('');
      setPhotoFile(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to submit report.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/85 flex items-end sm:items-center justify-center p-0 sm:p-4">
      <div className="w-full max-w-xl max-h-[92vh] overflow-y-auto rounded-t-3xl sm:rounded-3xl bg-slate-900 border border-slate-700 p-5 space-y-4">
        <div className="flex items-center justify-between border-b border-slate-800 pb-3">
          <h2 className="text-lg font-black text-white flex items-center gap-2">
            <Search className="h-5 w-5 text-amber-400" />
            <span>Someone is Missing</span>
          </h2>
          <button type="button" onClick={onClose} className="rounded-xl bg-slate-800 p-2">
            <X className="h-5 w-5" />
          </button>
        </div>

        {error && (
          <div className="rounded-xl border border-red-500/40 bg-red-500/15 p-3 text-xs text-red-200">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-3">
          <div className="flex gap-2">
            <input
              type="text"
              required
              value={personName}
              onChange={(e) => setPersonName(e.target.value)}
              placeholder="Missing person's full name"
              className="flex-1 rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white"
            />
            <VoiceInputButton compact onResult={setPersonName} />
          </div>

          <div className="grid grid-cols-2 gap-2">
            <input
              type="number"
              min={0}
              max={120}
              value={age}
              onChange={(e) => setAge(e.target.value)}
              placeholder="Age"
              className="rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white"
            />
            <select
              value={gender}
              onChange={(e) => setGender(e.target.value as MissingPersonReport['gender'])}
              className="rounded-xl border border-slate-700 bg-slate-950 px-3 py-2.5 text-sm text-white"
            >
              <option value="unknown">Gender (optional)</option>
              <option value="female">Female</option>
              <option value="male">Male</option>
              <option value="other">Other</option>
            </select>
          </div>

          <div className="flex gap-2">
            <input
              type="text"
              required
              value={lastSeenPlace}
              onChange={(e) => setLastSeenPlace(e.target.value)}
              placeholder="Last seen place / landmark"
              className="flex-1 rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white"
            />
            <VoiceInputButton compact onResult={setLastSeenPlace} />
          </div>

          <input
            type="text"
            value={lastSeenTime}
            onChange={(e) => setLastSeenTime(e.target.value)}
            placeholder="Last seen time (e.g. Today 10:30 AM)"
            className="w-full rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-sm text-white"
          />

          <div className="flex gap-2">
            <textarea
              rows={2}
              required
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Clothes, health conditions, mobility..."
              className="flex-1 rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2 text-sm text-white"
            />
            <VoiceInputButton compact onResult={setDescription} />
          </div>

          {networkQuality === 'GOOD' ? (
            <label className="flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-950 px-3.5 py-2.5 text-xs font-semibold text-slate-200 cursor-pointer">
              <Camera className="h-4 w-4 text-sky-400" />
              <span>{photoFile ? photoFile.name : 'Optional photo (compressed <150 KB)'}</span>
              <input
                type="file"
                accept="image/*"
                className="hidden"
                onChange={(e) => setPhotoFile(e.target.files?.[0] || null)}
              />
            </label>
          ) : (
            <p className="text-xs text-amber-300">
              Photo upload disabled in Weak/Offline Lite mode.
            </p>
          )}

          <button
            type="submit"
            disabled={submitting}
            className="w-full flex items-center justify-center gap-2 rounded-xl bg-amber-500 hover:bg-amber-400 py-3 font-black text-slate-950"
          >
            {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
            <span>Submit Missing Person Report</span>
          </button>
        </form>

        <div className="pt-3 border-t border-slate-800 space-y-2">
          <h3 className="text-xs font-extrabold uppercase text-slate-400">Your Reports</h3>
          {reports.length === 0 ? (
            <p className="text-xs text-slate-500">No missing person reports submitted.</p>
          ) : (
            reports.map((r) => (
              <div
                key={r.id}
                className="rounded-xl border border-slate-800 bg-slate-950 p-3 flex items-center justify-between gap-2"
              >
                <div>
                  <div className="text-sm font-bold text-white">{r.personName}</div>
                  <div className="text-xs text-slate-400">{r.lastSeenPlace}</div>
                </div>
                <span className="rounded-full bg-sky-500/20 px-2.5 py-1 text-xs font-black text-sky-300">
                  {r.status.replace(/_/g, ' ')}
                </span>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
};

export const SafePlacesModal: React.FC<{
  open: boolean;
  networkQuality: NetworkQuality;
  onClose: () => void;
}> = ({ open, networkQuality, onClose }) => {
  const [rescuePlaces, setRescuePlaces] = useState<SafePlace[]>([]);
  const [osmPlaces, setOsmPlaces] = useState<SafePlace[]>([]);
  const [dangerZones, setDangerZones] = useState<DangerZone[]>([]);
  const [myLoc, setMyLoc] = useState<{ lat: number; lng: number } | null>(null);
  const [routeCoords, setRouteCoords] = useState<Array<[number, number]>>([]);
  const [routeSummary, setRouteSummary] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    const u1 = subscribeSafePlaces(setRescuePlaces);
    const u2 = subscribeDangerZones(setDangerZones);

    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (pos) => {
          const pt = { lat: pos.coords.latitude, lng: pos.coords.longitude };
          setMyLoc(pt);
          void fetchOsmSafePlacesOverpass(pt.lat, pt.lng, 5000).then(setOsmPlaces);
        },
        () => {
          void fetchOsmSafePlacesOverpass(17.385, 78.4867, 5000).then(setOsmPlaces);
        },
        { timeout: 6000 }
      );
    }
    return () => {
      u1();
      u2();
    };
  }, [open]);

  if (!open) return null;

  const allPlaces = [
    ...rescuePlaces.filter((p) => p.publishedToCitizens),
    ...osmPlaces,
  ].sort((a, b) => {
    if (!myLoc) return 0;
    return haversineDistanceKm(myLoc, a) - haversineDistanceKm(myLoc, b);
  });

  const handleRouteTo = async (place: SafePlace) => {
    if (!myLoc) return;
    const route = await fetchOsrmRoute(myLoc, { lat: place.lat, lng: place.lng }, 'foot');
    if (route) {
      setRouteCoords(route.coordinates);
      setRouteSummary(`${place.name}: ${route.distanceKm} km (~${route.durationMinutes} min walk)`);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/85 flex items-end sm:items-center justify-center p-0 sm:p-4">
      <div className="w-full max-w-2xl max-h-[92vh] overflow-y-auto rounded-t-3xl sm:rounded-3xl bg-slate-900 border border-slate-700 p-5 space-y-4">
        <div className="flex items-center justify-between border-b border-slate-800 pb-3">
          <h2 className="text-lg font-black text-white flex items-center gap-2">
            <MapPin className="h-5 w-5 text-emerald-400" />
            <span>Safe Places & Danger Zones</span>
          </h2>
          <button type="button" onClick={onClose} className="rounded-xl bg-slate-800 p-2">
            <X className="h-5 w-5" />
          </button>
        </div>

        {dangerZones.filter((d) => d.active).length > 0 && (
          <div className="rounded-2xl border border-red-500/40 bg-red-500/10 p-3 space-y-1.5">
            <div className="text-xs font-black uppercase text-red-300 flex items-center gap-1.5">
              <AlertTriangle className="h-4 w-4" />
              <span>Active Danger Zones</span>
            </div>
            {dangerZones
              .filter((d) => d.active)
              .map((dz) => (
                <div key={dz.id} className="text-xs text-red-100">
                  • <strong>{dz.title}</strong> ({dz.type.replace(/_/g, ' ')}) — {dz.description}
                </div>
              ))}
          </div>
        )}

        {networkQuality === 'GOOD' && (
          <div className="h-60 rounded-2xl overflow-hidden border border-slate-700">
            <MapContainer
              center={[myLoc?.lat ?? allPlaces[0]?.lat ?? 17.385, myLoc?.lng ?? allPlaces[0]?.lng ?? 78.4867]}
              zoom={13}
              className="h-full w-full"
            >
              <TileLayer
                attribution="&copy; OpenStreetMap"
                url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
              />
              {myLoc && <MapRecenter lat={myLoc.lat} lng={myLoc.lng} />}
              {allPlaces.slice(0, 25).map((pl) => (
                <Marker key={pl.id} position={[pl.lat, pl.lng]} icon={safePinIcon}>
                  <Popup>
                    <strong>{pl.name}</strong> ({pl.status})
                  </Popup>
                </Marker>
              ))}
              {dangerZones
                .filter((z) => z.active)
                .map((dz) => (
                  <Circle
                    key={dz.id}
                    center={[dz.lat, dz.lng]}
                    radius={dz.radiusMeters}
                    pathOptions={{ color: '#ef4444', fillOpacity: 0.25 }}
                  />
                ))}
              {routeCoords.length > 1 && (
                <Polyline positions={routeCoords} pathOptions={{ color: '#22c55e', weight: 5 }} />
              )}
            </MapContainer>
          </div>
        )}

        {routeSummary && (
          <div className="rounded-xl border border-emerald-500/40 bg-emerald-500/15 px-3 py-2 text-xs font-bold text-emerald-200">
            {routeSummary}
          </div>
        )}

        <div className="space-y-2">
          {allPlaces.length === 0 ? (
            <p className="text-sm text-slate-400 text-center py-4">
              No safe places loaded yet for this location.
            </p>
          ) : (
            allPlaces.slice(0, 20).map((pl) => {
              const distKm = myLoc ? haversineDistanceKm(myLoc, pl).toFixed(1) : null;
              return (
                <div
                  key={pl.id}
                  className="rounded-2xl border border-slate-800 bg-slate-950 p-3 flex items-center justify-between gap-3"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="text-sm font-extrabold text-white">{pl.name}</span>
                      <span
                        className={`rounded-full px-2 py-0.5 text-[10px] font-black ${
                          pl.status === 'OPEN'
                            ? 'bg-emerald-500/20 text-emerald-300'
                            : 'bg-red-500/20 text-red-300'
                        }`}
                      >
                        {pl.status}
                      </span>
                    </div>
                    <div className="text-xs text-slate-400 mt-0.5">
                      {pl.type.replace(/_/g, ' ')} • {pl.source === 'rescue' ? 'Official Rescue Shelter' : 'OpenStreetMap'}
                      {distKm ? ` • ${distKm} km` : ''}
                      {pl.capacity > 0 ? ` • Occ ${pl.occupancy}/${pl.capacity}` : ''}
                    </div>
                  </div>
                  <div className="flex items-center gap-1.5">
                    {pl.contact && (
                      <a
                        href={`tel:${pl.contact}`}
                        className="rounded-xl bg-emerald-700 p-2 text-white"
                      >
                        <PhoneCall className="h-4 w-4" />
                      </a>
                    )}
                    {myLoc && networkQuality === 'GOOD' && (
                      <button
                        type="button"
                        onClick={() => void handleRouteTo(pl)}
                        className="rounded-xl bg-sky-600 px-2.5 py-2 text-xs font-bold text-white flex items-center gap-1"
                      >
                        <Navigation className="h-3.5 w-3.5" />
                        <span>Route</span>
                      </button>
                    )}
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
};

export const AlertsAndContactsModal: React.FC<{
  open: boolean;
  onClose: () => void;
}> = ({ open, onClose }) => {
  const { authUser, citizenProfile, language, speakScreen } = useAstra();
  const [alerts, setAlerts] = useState<AlertBroadcast[]>([]);
  const [cName, setCName] = useState('');
  const [cPhone, setCPhone] = useState('');
  const [shareUrl, setShareUrl] = useState<string | null>(null);
  const [pushStatus, setPushStatus] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    return subscribeAlerts(setAlerts);
  }, [open]);

  if (!open) return null;

  const contacts: EmergencyContact[] = citizenProfile?.contacts || [];

  const handleAddContact = async () => {
    if (!authUser || !cName.trim() || !cPhone.trim() || contacts.length >= 5) return;
    await saveCitizenProfile(authUser.uid, {
      language: language || 'en',
      contacts: [...contacts, { name: cName.trim(), phone: cPhone.trim() }],
    });
    setCName('');
    setCPhone('');
  };

  const handleRemoveContact = async (idx: number) => {
    if (!authUser) return;
    await saveCitizenProfile(authUser.uid, {
      language: language || 'en',
      contacts: contacts.filter((_, i) => i !== idx),
    });
  };

  const handleCreateLiveShare = async () => {
    if (!authUser) return;
    let lat: number | null = null;
    let lng: number | null = null;
    let accuracy: number | null = null;
    try {
      const pos = await new Promise<GeolocationPosition>((resolve, reject) =>
        navigator.geolocation.getCurrentPosition(resolve, reject, { timeout: 5000 })
      );
      lat = pos.coords.latitude;
      lng = pos.coords.longitude;
      accuracy = Math.round(pos.coords.accuracy);
    } catch {
      // Allow creating share even without fresh fix
    }
    const id = await createOrUpdateLiveShare({
      citizenId: authUser.uid,
      citizenName: citizenProfile?.name || 'ASTRA Citizen',
      lat,
      lng,
      accuracy,
      addressText: lat !== null ? `${lat.toFixed(5)}, ${lng?.toFixed(5)}` : 'Location pending',
    });
    setShareUrl(`${window.location.origin}/?share=${id}`);
  };

  const handleEnablePush = async () => {
    if (!authUser) return;
    const res = await registerWebPushToken(authUser.uid);
    setPushStatus(res.ok ? 'Web Push enabled!' : res.reason || 'Push unavailable');
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/85 flex items-end sm:items-center justify-center p-0 sm:p-4">
      <div className="w-full max-w-xl max-h-[92vh] overflow-y-auto rounded-t-3xl sm:rounded-3xl bg-slate-900 border border-slate-700 p-5 space-y-5">
        <div className="flex items-center justify-between border-b border-slate-800 pb-3">
          <h2 className="text-lg font-black text-white flex items-center gap-2">
            <Bell className="h-5 w-5 text-amber-400" />
            <span>Alerts Inbox & Family Share</span>
          </h2>
          <button type="button" onClick={onClose} className="rounded-xl bg-slate-800 p-2">
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="flex items-center justify-between gap-2 rounded-xl border border-slate-800 bg-slate-950 p-3">
          <span className="text-xs text-slate-300">
            {pushStatus || 'Enable push alerts for critical broadcasts'}
          </span>
          <button
            type="button"
            onClick={() => void handleEnablePush()}
            className="rounded-xl bg-sky-600 px-3 py-1.5 text-xs font-bold text-white"
          >
            Enable Push
          </button>
        </div>

        <section className="space-y-2">
          <h3 className="text-xs font-extrabold uppercase text-slate-400">Rescue Broadcasts</h3>
          {alerts.length === 0 ? (
            <p className="text-xs text-slate-500">No area alerts broadcast yet.</p>
          ) : (
            alerts.map((a) => {
              const loc = (language && a.translations?.[language]) || {
                title: a.title,
                message: a.message,
              };
              return (
                <div
                  key={a.id}
                  className={`rounded-2xl border p-3.5 space-y-1 ${
                    a.severity === 'critical'
                      ? 'border-red-500 bg-red-600/20'
                      : a.severity === 'warning'
                        ? 'border-amber-400 bg-amber-500/15'
                        : 'border-sky-400/40 bg-sky-500/10'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-sm font-black text-white">{loc.title}</span>
                    <button
                      type="button"
                      onClick={() => speakScreen(`${loc.title}. ${loc.message}`)}
                      className="rounded-lg bg-black/30 p-1.5 text-sky-300"
                    >
                      <Volume2 className="h-4 w-4" />
                    </button>
                  </div>
                  <p className="text-xs text-slate-200">{loc.message}</p>
                  {a.evacuationNote && (
                    <p className="text-xs font-bold text-amber-200">Evacuation: {a.evacuationNote}</p>
                  )}
                  <div className="text-[11px] text-slate-400">
                    {a.teamName} • {new Date(a.createdAt).toLocaleString()}
                  </div>
                </div>
              );
            })
          )}
        </section>

        <section className="border-t border-slate-800 pt-4 space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="text-xs font-extrabold uppercase text-slate-400 flex items-center gap-1.5">
              <Users className="h-4 w-4" />
              <span>Emergency Contacts ({contacts.length}/5)</span>
            </h3>
            <button
              type="button"
              onClick={() => void handleCreateLiveShare()}
              className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-3 py-1.5 text-xs font-extrabold text-white"
            >
              <Share2 className="h-3.5 w-3.5" />
              <span>Share Live Link</span>
            </button>
          </div>

          {shareUrl && (
            <div className="rounded-xl border border-emerald-500/40 bg-emerald-950/50 p-3 space-y-1.5">
              <div className="text-xs font-bold text-emerald-200">
                4-hour read-only live location link created:
              </div>
              <input
                type="text"
                readOnly
                value={shareUrl}
                onFocus={(e) => e.target.select()}
                className="w-full rounded-lg bg-slate-950 px-2.5 py-1.5 text-xs text-sky-300 border border-slate-700"
              />
              {contacts[0] && (
                <a
                  href={`sms:${encodeURIComponent(contacts[0].phone)}?body=${encodeURIComponent(
                    `Track my live location on ASTRA: ${shareUrl}`
                  )}`}
                  className="inline-block text-xs font-bold text-emerald-300 underline"
                >
                  Send link via SMS to {contacts[0].name}
                </a>
              )}
            </div>
          )}

          {contacts.length < 5 && (
            <div className="grid grid-cols-5 gap-2">
              <input
                type="text"
                value={cName}
                onChange={(e) => setCName(e.target.value)}
                placeholder="Name"
                className="col-span-2 rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              />
              <input
                type="tel"
                value={cPhone}
                onChange={(e) => setCPhone(e.target.value)}
                placeholder="Phone"
                className="col-span-2 rounded-xl border border-slate-700 bg-slate-950 px-3 py-2 text-xs text-white"
              />
              <button
                type="button"
                onClick={() => void handleAddContact()}
                className="rounded-xl bg-sky-600 flex items-center justify-center text-white"
              >
                <Plus className="h-4 w-4" />
              </button>
            </div>
          )}

          <div className="space-y-1.5">
            {contacts.map((c, idx) => (
              <div
                key={`${c.phone}-${idx}`}
                className="flex items-center justify-between rounded-xl bg-slate-950 border border-slate-800 px-3 py-2 text-xs"
              >
                <span>
                  <strong>{c.name}</strong> ({c.phone})
                </span>
                <div className="flex items-center gap-2">
                  {shareUrl && (
                    <a
                      href={`sms:${encodeURIComponent(c.phone)}?body=${encodeURIComponent(
                        `ASTRA live location: ${shareUrl}`
                      )}`}
                      className="text-emerald-300 font-bold"
                    >
                      SMS
                    </a>
                  )}
                  <button
                    type="button"
                    onClick={() => void handleRemoveContact(idx)}
                    className="text-red-400"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
};

export const FirstAidGuideModal: React.FC<{ open: boolean; onClose: () => void }> = ({
  open,
  onClose,
}) => {
  const [selectedId, setSelectedId] = useState(FIRST_AID_TOPICS[0].id);
  if (!open) return null;

  const topic = FIRST_AID_TOPICS.find((x) => x.id === selectedId) || FIRST_AID_TOPICS[0];

  return (
    <div className="fixed inset-0 z-50 bg-black/85 flex items-end sm:items-center justify-center p-0 sm:p-4">
      <div className="w-full max-w-2xl max-h-[92vh] overflow-y-auto rounded-t-3xl sm:rounded-3xl bg-slate-900 border border-slate-700 p-5 space-y-4">
        <div className="flex items-center justify-between border-b border-slate-800 pb-3">
          <h2 className="text-lg font-black text-white flex items-center gap-2">
            <BookOpen className="h-5 w-5 text-emerald-400" />
            <span>Offline First-Aid & Survival Guide</span>
          </h2>
          <div className="flex items-center gap-2">
            <ReadAloudButton text={`${topic.title}. ${topic.steps.join(' ')}`} />
            <button type="button" onClick={onClose} className="rounded-xl bg-slate-800 p-2">
              <X className="h-5 w-5" />
            </button>
          </div>
        </div>

        <div className="flex flex-wrap gap-1.5">
          {FIRST_AID_TOPICS.map((tp) => (
            <button
              key={tp.id}
              type="button"
              onClick={() => setSelectedId(tp.id)}
              className={`rounded-xl px-3 py-1.5 text-xs font-bold border ${
                tp.id === topic.id
                  ? 'border-emerald-400 bg-emerald-500/20 text-white'
                  : 'border-slate-700 bg-slate-950 text-slate-300'
              }`}
            >
              {tp.title.split(' (')[0]}
            </button>
          ))}
        </div>

        <div className="rounded-2xl border border-slate-800 bg-slate-950 p-4 space-y-3">
          <div className="flex items-center justify-between gap-2">
            <h3 className="text-base font-black text-white">{topic.title}</h3>
            <span className="rounded-full bg-red-500/20 px-2.5 py-0.5 text-[11px] font-bold text-red-200">
              {topic.urgency}
            </span>
          </div>

          <ol className="list-decimal list-inside space-y-1.5 text-sm text-slate-200">
            {topic.steps.map((st, idx) => (
              <li key={idx}>{st}</li>
            ))}
          </ol>

          <div className="rounded-xl border border-amber-500/30 bg-amber-500/10 p-3 space-y-1">
            <div className="text-xs font-black uppercase text-amber-300">Do NOT:</div>
            {topic.doNot.map((d, idx) => (
              <div key={idx} className="text-xs text-amber-100">
                • {d}
              </div>
            ))}
          </div>

          <div className="text-[11px] text-slate-400">Source: {topic.source}</div>
        </div>
      </div>
    </div>
  );
};
