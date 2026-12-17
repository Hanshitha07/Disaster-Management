import React, { useEffect, useState } from 'react';
import { MapContainer, Marker, TileLayer, useMapEvents } from 'react-leaflet';
import { safePinIcon } from '../lib/leafletHelpers';
import {
  Search,
  MapPin,
  Bell,
  Users,
  PhoneCall,
  Plus,
  Send,
  AlertTriangle,
  Download,
  Check,
  Loader2,
} from 'lucide-react';
import { DEFAULT_VERIFIED_HELPLINES, type HelplineEntry } from '../data/helplines';
import {
  broadcastAreaAlert,
  fetchOsmSafePlacesOverpass,
  mergeMissingPersonDuplicate,
  saveDangerZone,
  saveSafePlace,
  toggleDangerZoneActive,
  updateMissingPersonStatus,
  updateSafePlaceStatus,
} from '../services/community';
import {
  addShiftHandoverNote,
  loadHelplinesOrDefault,
  saveEditableHelplines,
  subscribeShiftNotes,
  subscribeTeamMembers,
  updateTeamMemberRole,
} from '../services/rescue';
import type {
  AlertSeverity,
  DangerZone,
  DangerZoneType,
  MissingPersonReport,
  MissingPersonStatus,
  RescueMemberRole,
  RescueTeamProfile,
  RescueUserProfile,
  SafePlace,
  SafePlaceStatus,
  SafePlaceType,
  ShiftHandoverNote,
} from '../types/astra';

const MapPinSetter: React.FC<{ onPick: (lat: number, lng: number) => void }> = ({ onPick }) => {
  useMapEvents({
    click(e) {
      onPick(Number(e.latlng.lat.toFixed(5)), Number(e.latlng.lng.toFixed(5)));
    },
  });
  return null;
};

export const MissingPersonsTab: React.FC<{
  reports: MissingPersonReport[];
  team: RescueTeamProfile;
}> = ({ reports, team }) => {
  const [searchTerm, setSearchTerm] = useState('');
  const [mergeSourceId, setMergeSourceId] = useState<string | null>(null);

  const filtered = reports.filter(
    (r) =>
      !r.mergedIntoId &&
      (r.personName.toLowerCase().includes(searchTerm.toLowerCase()) ||
        r.lastSeenPlace.toLowerCase().includes(searchTerm.toLowerCase()))
  );

  return (
    <div className="space-y-4">
      <div className="flex items-center gap-2">
        <Search className="h-4 w-4 text-slate-500" />
        <input
          type="text"
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
          placeholder="Search missing person name or place..."
          className="flex-1 rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-slate-900"
        />
      </div>

      {filtered.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
          No missing person reports in your area.
        </div>
      ) : (
        <div className="space-y-3">
          {filtered.map((r) => (
            <div
              key={r.id}
              className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2 shadow-xs"
            >
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div className="flex gap-3">
                  {r.photoUrl && (
                    <img
                      src={r.photoUrl}
                      alt={r.personName}
                      className="h-16 w-16 rounded-xl object-cover border border-slate-200"
                    />
                  )}
                  <div>
                    <div className="text-base font-black text-slate-900">
                      {r.personName}{' '}
                      {r.age !== null ? <span className="text-xs text-slate-500">({r.age}y, {r.gender})</span> : null}
                    </div>
                    <div className="text-xs text-slate-700">Last seen: {r.lastSeenPlace} {r.lastSeenTime ? `(${r.lastSeenTime})` : ''}</div>
                    <div className="text-xs text-slate-500 mt-0.5">{r.description}</div>
                  </div>
                </div>
                <select
                  value={r.status}
                  onChange={(e) =>
                    void updateMissingPersonStatus(
                      r.id,
                      e.target.value as MissingPersonStatus,
                      team.id,
                      team.teamName
                    )
                  }
                  className="rounded-xl border border-slate-300 bg-slate-50 px-3 py-1.5 text-xs font-bold text-sky-700"
                >
                  <option value="NEW">NEW</option>
                  <option value="SEARCHING">SEARCHING</option>
                  <option value="FOUND_ALIVE">FOUND ALIVE</option>
                  <option value="FOUND_INJURED">FOUND INJURED</option>
                  <option value="NOT_FOUND">NOT FOUND</option>
                </select>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-200 text-xs">
                <div className="text-slate-600">
                  Reporter: {r.reporterName || 'Citizen'} {r.reporterPhone ? `• ${r.reporterPhone}` : ''}
                </div>
                <div className="flex items-center gap-2">
                  {r.reporterPhone && (
                    <a
                      href={`tel:${r.reporterPhone}`}
                      className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 px-2.5 py-1 font-bold text-white"
                    >
                      <PhoneCall className="h-3.5 w-3.5" />
                      <span>Call Reporter</span>
                    </a>
                  )}
                  {mergeSourceId && mergeSourceId !== r.id ? (
                    <button
                      type="button"
                      onClick={() => {
                        void mergeMissingPersonDuplicate(r.id, mergeSourceId);
                        setMergeSourceId(null);
                      }}
                      className="rounded-lg bg-amber-500 px-2.5 py-1 font-bold text-white"
                    >
                      Merge into this
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => setMergeSourceId(mergeSourceId === r.id ? null : r.id)}
                      className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-slate-700"
                    >
                      {mergeSourceId === r.id ? 'Cancel Merge' : 'Mark Duplicate'}
                    </button>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};

export const SafePlacesAndHazardsTab: React.FC<{
  safePlaces: SafePlace[];
  dangerZones: DangerZone[];
  team: RescueTeamProfile;
}> = ({ safePlaces, dangerZones, team }) => {
  const [spName, setSpName] = useState('');
  const [spType, setSpType] = useState<SafePlaceType>('shelter');
  const [spCap, setSpCap] = useState(100);
  const [spOcc, setSpOcc] = useState(0);
  const [spContact, setSpContact] = useState(team.contactNumbers[0] || '');
  const [spCoords, setSpCoords] = useState(team.area.center);

  const [dzTitle, setDzTitle] = useState('');
  const [dzType, setDzType] = useState<DangerZoneType>('flooded_road');
  const [dzDesc, setDzDesc] = useState('');
  const [dzRadius, setDzRadius] = useState(300);

  const [importingOsm, setImportingOsm] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  const handleAddSafePlace = async (publishNow: boolean) => {
    if (!spName.trim()) return;
    await saveSafePlace({
      name: spName.trim(),
      type: spType,
      lat: spCoords.lat,
      lng: spCoords.lng,
      address: team.area.name,
      capacity: spCap,
      occupancy: spOcc,
      contact: spContact,
      facilities: ['water', 'shelter'],
      status: 'OPEN',
      teamId: team.id,
      teamName: team.teamName,
      source: 'rescue',
      publishedToCitizens: publishNow,
    });
    if (publishNow) {
      await broadcastAreaAlert({
        title: `New Safe Place Open: ${spName.trim()}`,
        message: `${spName.trim()} (${spType}) is open with capacity ${spCap}. Contact: ${spContact || 'rescue desk'}.`,
        severity: 'info',
        alertType: 'safe_place',
        safePlaceName: spName.trim(),
        areaIds: [team.id],
        teamId: team.id,
        teamName: team.teamName,
      });
    }
    setSpName('');
    setStatusMsg(publishNow ? 'Safe place saved & published to citizens!' : 'Safe place saved.');
  };

  const handleImportOsm = async () => {
    setImportingOsm(true);
    try {
      const osm = await fetchOsmSafePlacesOverpass(
        team.area.center.lat,
        team.area.center.lng,
        Math.min(10000, team.area.radiusKm * 1000)
      );
      let count = 0;
      for (const pl of osm.slice(0, 8)) {
        await saveSafePlace({
          ...pl,
          id: pl.id,
          teamId: team.id,
          teamName: team.teamName,
          source: 'osm',
          publishedToCitizens: true,
        });
        count += 1;
      }
      setStatusMsg(`Imported ${count} nearby OpenStreetMap facilities.`);
    } finally {
      setImportingOsm(false);
    }
  };

  const handleAddDangerZone = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!dzTitle.trim()) return;
    await saveDangerZone({
      title: dzTitle.trim(),
      type: dzType,
      lat: spCoords.lat,
      lng: spCoords.lng,
      radiusMeters: dzRadius,
      description: dzDesc.trim(),
      active: true,
      teamId: team.id,
      teamName: team.teamName,
    });
    setDzTitle('');
    setDzDesc('');
    setStatusMsg('Danger zone published on citizen and rescue maps.');
  };

  return (
    <div className="space-y-5">
      {statusMsg && (
        <div className="rounded-xl border border-emerald-300 bg-emerald-50 px-3 py-2 text-xs font-bold text-emerald-800">
          {statusMsg}
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-sm font-black text-slate-900 flex items-center gap-2">
            <MapPin className="h-4 w-4 text-emerald-600" />
            <span>Add Safe Place / Danger Zone (Tap map to pick point)</span>
          </h3>
          <button
            type="button"
            disabled={importingOsm}
            onClick={() => void handleImportOsm()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-sky-300 bg-sky-50 px-3 py-1.5 text-xs font-bold text-sky-800"
          >
            {importingOsm ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Download className="h-3.5 w-3.5" />}
            <span>Import Nearby OSM Places</span>
          </button>
        </div>

        <div className="h-48 rounded-xl overflow-hidden border border-slate-300">
          <MapContainer
            center={[spCoords.lat, spCoords.lng]}
            zoom={12}
            className="h-full w-full"
          >
            <TileLayer
              attribution="&copy; OpenStreetMap"
              url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
            />
            <MapPinSetter onPick={(lat, lng) => setSpCoords({ lat, lng })} />
            <Marker position={[spCoords.lat, spCoords.lng]} icon={safePinIcon} />
          </MapContainer>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 text-xs">
          <input
            type="text"
            value={spName}
            onChange={(e) => setSpName(e.target.value)}
            placeholder="Safe place name"
            className="sm:col-span-2 rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
          />
          <select
            value={spType}
            onChange={(e) => setSpType(e.target.value as SafePlaceType)}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
          >
            <option value="shelter">Shelter</option>
            <option value="hospital">Hospital</option>
            <option value="school">School</option>
            <option value="community_hall">Community Hall</option>
          </select>
          <input
            type="number"
            value={spCap}
            onChange={(e) => setSpCap(Number(e.target.value))}
            placeholder="Capacity"
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
          />
          <input
            type="number"
            value={spOcc}
            onChange={(e) => setSpOcc(Number(e.target.value))}
            placeholder="Occupancy"
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
          />
          <input
            type="tel"
            value={spContact}
            onChange={(e) => setSpContact(e.target.value)}
            placeholder="Contact phone"
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
          />
          <button
            type="button"
            onClick={() => void handleAddSafePlace(true)}
            className="sm:col-span-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 py-2 px-3 font-extrabold text-white"
          >
            PUBLISH Safe Place to Citizens
          </button>
        </div>
      </div>

      <div className="space-y-2">
        <h4 className="text-xs font-black uppercase text-slate-500">
          Managed Safe Places ({safePlaces.length})
        </h4>
        {safePlaces.map((pl) => (
          <div
            key={pl.id}
            className="rounded-xl border border-slate-200 bg-white p-3 flex flex-wrap items-center justify-between gap-2 text-xs shadow-xs"
          >
            <div>
              <div className="font-bold text-slate-900 text-sm">{pl.name}</div>
              <div className="text-slate-600">
                {pl.type} • Occ {pl.occupancy}/{pl.capacity || '—'} • {pl.source}
              </div>
            </div>
            <select
              value={pl.status}
              onChange={(e) =>
                void updateSafePlaceStatus(pl.id, e.target.value as SafePlaceStatus)
              }
              className="rounded-lg bg-slate-50 border border-slate-300 px-2.5 py-1.5 font-bold text-slate-900"
            >
              <option value="OPEN">OPEN</option>
              <option value="FULL">FULL</option>
              <option value="UNSAFE">UNSAFE</option>
              <option value="CLOSED">CLOSED</option>
            </select>
          </div>
        ))}
      </div>

      <form
        onSubmit={handleAddDangerZone}
        className="rounded-2xl border border-red-300 bg-white p-4 space-y-2.5 text-xs shadow-xs"
      >
        <h3 className="text-sm font-black text-red-700 flex items-center gap-2">
          <AlertTriangle className="h-4 w-4 text-red-600" />
          <span>Mark Danger Zone (at picked map pin)</span>
        </h3>
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
          <input
            type="text"
            required
            value={dzTitle}
            onChange={(e) => setDzTitle(e.target.value)}
            placeholder="e.g. Bridge washed out on NH-65"
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
          />
          <select
            value={dzType}
            onChange={(e) => setDzType(e.target.value as DangerZoneType)}
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
          >
            <option value="flooded_road">Flooded Road</option>
            <option value="landslide">Landslide</option>
            <option value="collapsed_bridge">Collapsed Bridge</option>
            <option value="live_wire">Live Power Wire</option>
            <option value="fire_hazard">Fire Hazard</option>
            <option value="other">Other</option>
          </select>
          <input
            type="number"
            value={dzRadius}
            onChange={(e) => setDzRadius(Number(e.target.value))}
            placeholder="Radius (m)"
            className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
          />
        </div>
        <div className="flex gap-2">
          <input
            type="text"
            value={dzDesc}
            onChange={(e) => setDzDesc(e.target.value)}
            placeholder="Short hazard warning..."
            className="flex-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
          />
          <button
            type="submit"
            className="rounded-xl bg-red-600 px-4 py-2 font-extrabold text-white"
          >
            Add Hazard
          </button>
        </div>

        {dangerZones.map((dz) => (
          <div
            key={dz.id}
            className="flex items-center justify-between rounded-xl bg-slate-50 border border-slate-200 px-3 py-2"
          >
            <span>
              <strong>{dz.title}</strong> ({dz.type.replace(/_/g, ' ')})
            </span>
            <button
              type="button"
              onClick={() => void toggleDangerZoneActive(dz.id, !dz.active)}
              className={`rounded-lg px-2.5 py-1 font-bold ${
                dz.active ? 'bg-red-100 text-red-800' : 'bg-slate-200 text-slate-600'
              }`}
            >
              {dz.active ? 'Active' : 'Cleared'}
            </button>
          </div>
        ))}
      </form>
    </div>
  );
};

export const BroadcastAlertsTab: React.FC<{
  team: RescueTeamProfile;
  safePlaces: SafePlace[];
}> = ({ team, safePlaces }) => {
  const [title, setTitle] = useState('');
  const [message, setMessage] = useState('');
  const [severity, setSeverity] = useState<AlertSeverity>('warning');
  const [alertType, setAlertType] = useState('flood_warning');
  const [evacNote, setEvacNote] = useState('');
  const [safePlaceId, setSafePlaceId] = useState('');
  const [allAreas, setAllAreas] = useState(false);
  const [sending, setSending] = useState(false);
  const [sentOk, setSentOk] = useState(false);

  const handleSend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim() || !message.trim()) return;
    setSending(true);
    setSentOk(false);
    try {
      const sp = safePlaces.find((p) => p.id === safePlaceId);
      await broadcastAreaAlert({
        title: title.trim(),
        message: message.trim(),
        severity,
        alertType,
        evacuationNote: evacNote.trim(),
        safePlaceId: sp?.id,
        safePlaceName: sp?.name,
        areaIds: allAreas ? ['all'] : [team.id],
        teamId: team.id,
        teamName: team.teamName,
      });
      setTitle('');
      setMessage('');
      setEvacNote('');
      setSentOk(true);
    } finally {
      setSending(false);
    }
  };

  return (
    <form
      onSubmit={handleSend}
      className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 shadow-xs"
    >
      <h3 className="text-base font-black text-slate-900 flex items-center gap-2">
        <Bell className="h-5 w-5 text-amber-600" />
        <span>Broadcast Multilingual Area Alert (Auto-translated via Gemini)</span>
      </h3>

      {sentOk && (
        <div className="rounded-xl border border-emerald-300 bg-emerald-50 p-2.5 text-xs font-bold text-emerald-800 flex items-center gap-2">
          <Check className="h-4 w-4" />
          <span>Alert translated & broadcast live to citizens!</span>
        </div>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-sm">
        <input
          type="text"
          required
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder="Alert headline"
          className="rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-slate-900"
        />
        <select
          value={severity}
          onChange={(e) => setSeverity(e.target.value as AlertSeverity)}
          className="rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-slate-900"
        >
          <option value="info">Info</option>
          <option value="warning">Warning</option>
          <option value="critical">CRITICAL (triggers citizen siren/vibrate)</option>
        </select>
      </div>

      <textarea
        rows={3}
        required
        value={message}
        onChange={(e) => setMessage(e.target.value)}
        placeholder="Clear instructions for citizens..."
        className="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-slate-900"
      />

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 text-xs">
        <input
          type="text"
          value={alertType}
          onChange={(e) => setAlertType(e.target.value)}
          placeholder="Alert type"
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
        />
        <input
          type="text"
          value={evacNote}
          onChange={(e) => setEvacNote(e.target.value)}
          placeholder="Evacuation route note"
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
        />
        <select
          value={safePlaceId}
          onChange={(e) => setSafePlaceId(e.target.value)}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
        >
          <option value="">Attach Safe Place (optional)</option>
          {safePlaces.map((sp) => (
            <option key={sp.id} value={sp.id}>
              {sp.name}
            </option>
          ))}
        </select>
      </div>

      <label className="flex items-center gap-2 text-xs text-slate-700 cursor-pointer">
        <input
          type="checkbox"
          checked={allAreas}
          onChange={(e) => setAllAreas(e.target.checked)}
        />
        <span>Send to ALL areas (district-wide)</span>
      </label>

      <button
        type="submit"
        disabled={sending}
        className="w-full flex items-center justify-center gap-2 rounded-xl bg-amber-500 hover:bg-amber-600 py-3 font-black text-white"
      >
        {sending ? <Loader2 className="h-4 w-4 animate-spin" /> : <Send className="h-4 w-4" />}
        <span>Translate & Broadcast Alert</span>
      </button>
    </form>
  );
};

export const TeamAndHelplinesTab: React.FC<{
  team: RescueTeamProfile;
  currentUser: RescueUserProfile;
}> = ({ team, currentUser }) => {
  const [members, setMembers] = useState<RescueUserProfile[]>([]);
  const [notes, setNotes] = useState<ShiftHandoverNote[]>([]);
  const [noteInput, setNoteInput] = useState('');
  const [helplines, setHelplines] = useState<HelplineEntry[]>(DEFAULT_VERIFIED_HELPLINES);
  const [newHLabel, setNewHLabel] = useState('');
  const [newHNum, setNewHNum] = useState('');
  const [savedNotice, setSavedNotice] = useState<string | null>(null);

  useEffect(() => {
    const u1 = subscribeTeamMembers(team.id, setMembers);
    const u2 = subscribeShiftNotes(team.id, setNotes);
    void loadHelplinesOrDefault(DEFAULT_VERIFIED_HELPLINES).then(setHelplines);
    return () => {
      u1();
      u2();
    };
  }, [team.id]);

  const handleAddNote = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!noteInput.trim()) return;
    await addShiftHandoverNote(team.id, currentUser, noteInput);
    setNoteInput('');
  };

  const handleAddHelpline = async () => {
    if (!newHLabel.trim() || !newHNum.trim()) return;
    const next: HelplineEntry[] = [
      ...helplines,
      {
        id: `custom_${Date.now()}`,
        label: newHLabel.trim(),
        number: newHNum.trim(),
        category: 'district',
      },
    ];
    setHelplines(next);
    await saveEditableHelplines(next);
    setNewHLabel('');
    setNewHNum('');
    setSavedNotice('Helplines saved to Firestore.');
  };

  return (
    <div className="space-y-5">
      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2 shadow-xs">
        <h3 className="text-sm font-black text-slate-900 flex items-center gap-2">
          <Users className="h-4 w-4 text-sky-600" />
          <span>Team Members ({members.length}) • Team ID: {team.id}</span>
        </h3>
        <p className="text-xs text-slate-600">
          Share Team ID <code>{team.id}</code> so responders can join this team on signup.
        </p>
        <div className="space-y-2">
          {members.map((m) => (
            <div
              key={m.uid}
              className="flex items-center justify-between rounded-xl bg-slate-50 border border-slate-200 px-3 py-2 text-xs"
            >
              <div>
                <div className="font-bold text-slate-900">{m.displayName}</div>
                <div className="text-slate-600">{m.email}</div>
              </div>
              {currentUser.role === 'admin' ? (
                <select
                  value={m.role}
                  onChange={(e) =>
                    void updateTeamMemberRole(m.uid, e.target.value as RescueMemberRole)
                  }
                  className="rounded-lg bg-white border border-slate-300 px-2 py-1 text-slate-900"
                >
                  <option value="admin">Admin</option>
                  <option value="dispatcher">Dispatcher</option>
                  <option value="field_responder">Field Responder</option>
                </select>
              ) : (
                <span className="uppercase font-bold text-sky-700">{m.role}</span>
              )}
            </div>
          ))}
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 shadow-xs">
        <h3 className="text-sm font-black text-slate-900">Shift Handover Notes</h3>
        <form onSubmit={handleAddNote} className="flex gap-2">
          <input
            type="text"
            value={noteInput}
            onChange={(e) => setNoteInput(e.target.value)}
            placeholder="Shift status, pending rescues, fuel/boat notes..."
            className="flex-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900"
          />
          <button
            type="submit"
            className="rounded-xl bg-sky-600 px-4 py-2 text-xs font-extrabold text-white"
          >
            Post
          </button>
        </form>
        <div className="space-y-2 max-h-48 overflow-y-auto">
          {notes.map((n) => (
            <div key={n.id} className="rounded-xl bg-slate-50 border border-slate-200 p-2.5 text-xs">
              <div className="text-slate-500 font-bold">
                {n.authorName} • {new Date(n.createdAt).toLocaleString()}
              </div>
              <div className="text-slate-900 mt-0.5">{n.note}</div>
            </div>
          ))}
        </div>
      </div>

      {currentUser.role === 'admin' && (
        <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 text-xs shadow-xs">
          <h3 className="text-sm font-black text-slate-900">Editable Emergency Helplines</h3>
          {savedNotice && <div className="text-emerald-700 font-bold">{savedNotice}</div>}
          <div className="grid grid-cols-5 gap-2">
            <input
              type="text"
              value={newHLabel}
              onChange={(e) => setNewHLabel(e.target.value)}
              placeholder="Helpline label"
              className="col-span-2 rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
            />
            <input
              type="tel"
              value={newHNum}
              onChange={(e) => setNewHNum(e.target.value)}
              placeholder="Phone number"
              className="col-span-2 rounded-xl border border-slate-300 bg-white px-3 py-2 text-slate-900"
            />
            <button
              type="button"
              onClick={() => void handleAddHelpline()}
              className="rounded-xl bg-emerald-600 flex items-center justify-center text-white"
            >
              <Plus className="h-4 w-4" />
            </button>
          </div>
          <div className="grid grid-cols-2 gap-1.5">
            {helplines.map((h) => (
              <div key={h.id} className="rounded-lg bg-slate-50 border border-slate-200 px-2.5 py-1.5">
                <strong className="text-emerald-700">{h.number}</strong> — {h.label}
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
