import React, { useEffect, useState } from 'react';
import { MapContainer, Marker, Polyline, Popup, TileLayer } from 'react-leaflet';
import { defaultPinIcon, sosPinIcon } from '../lib/leafletHelpers';
import {
  ArrowLeft,
  CheckCircle2,
  ExternalLink,
  Navigation,
  PhoneCall,
  Printer,
  Send,
  AlertTriangle,
  ShieldCheck,
} from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import { computeSosPriority, acceptSosTransaction, performSosWorkflowAction } from '../services/rescue';
import { fetchOsrmRoute, googleMapsDirectionsUrl, type OsrmRouteResult } from '../services/routing';
import {
  sendSosMessage,
  subscribeSosAudit,
  subscribeSosMessages,
  type AuditEntry,
  type SosMessage,
} from '../services/sos';
import type { SafePlace, SosDocument } from '../types/astra';
import { ReadAloudButton } from './SpeechControls';

const QUICK_REPLIES = [
  'We have received your SOS. Stay on higher ground.',
  'Rescue boat/vehicle is on the way to your GPS pin.',
  'Medical team is dispatched with us. Conserve phone battery.',
  'Please move toward the nearest safe shelter if safe to walk.',
];

export const RescueSosDetail: React.FC<{
  sos: SosDocument;
  safePlaces: SafePlace[];
  satelliteRisk?: number;
  onBack: () => void;
}> = ({ sos, safePlaces, satelliteRisk, onBack }) => {
  const { rescueTeam, rescueUser } = useAstra();
  const [audit, setAudit] = useState<AuditEntry[]>([]);
  const [messages, setMessages] = useState<SosMessage[]>([]);
  const [msgText, setMsgText] = useState('');
  const [route, setRoute] = useState<OsrmRouteResult | null>(null);
  const [showSteps, setShowSteps] = useState(false);

  // Dispatch action inputs
  const [vehicle, setVehicle] = useState('Rescue Boat / 4x4');
  const [personnel, setPersonnel] = useState(3);
  const [etaMinutes, setEtaMinutes] = useState(15);
  const [foodQty, setFoodQty] = useState(10);
  const [selectedSafePlaceId, setSelectedSafePlaceId] = useState('');
  const [rescuedCount, setRescuedCount] = useState(sos.peopleCounts.total);
  const [outcomeNote, setOutcomeNote] = useState('');
  const [escalationReason, setEscalationReason] = useState('');

  const [busy, setBusy] = useState(false);
  const [banner, setBanner] = useState<string | null>(null);

  useEffect(() => {
    const u1 = subscribeSosAudit(sos.id, setAudit);
    const u2 = subscribeSosMessages(sos.id, setMessages);
    return () => {
      u1();
      u2();
    };
  }, [sos.id]);

  useEffect(() => {
    const from = rescueTeam?.liveLocation || rescueTeam?.area.center;
    if (!from || sos.location.lat === null || sos.location.lng === null) return;
    void fetchOsrmRoute(from, { lat: sos.location.lat, lng: sos.location.lng }, 'driving').then(
      setRoute
    );
  }, [
    rescueTeam?.liveLocation?.lat,
    rescueTeam?.liveLocation?.lng,
    rescueTeam?.area.center.lat,
    rescueTeam?.area.center.lng,
    sos.location.lat,
    sos.location.lng,
  ]);

  if (!rescueTeam || !rescueUser) return null;

  const priority = computeSosPriority(sos, satelliteRisk);
  const teamPos = rescueTeam.liveLocation || rescueTeam.area.center;
  const hasCitizenCoords = sos.location.lat !== null && sos.location.lng !== null;

  const handleAccept = async () => {
    setBusy(true);
    setBanner(null);
    try {
      await acceptSosTransaction(sos.id, rescueTeam, rescueUser);
      setBanner('Accepted via atomic transaction — you are the assigned owner.');
    } catch (err) {
      setBanner(err instanceof Error ? err.message : 'Could not accept SOS.');
    } finally {
      setBusy(false);
    }
  };

  const runAction = async (
    actionType: Parameters<typeof performSosWorkflowAction>[0]['actionType']
  ) => {
    setBusy(true);
    setBanner(null);
    try {
      const sp = safePlaces.find((p) => p.id === selectedSafePlaceId);
      const res = await performSosWorkflowAction({
        sos,
        team: rescueTeam,
        user: rescueUser,
        actionType,
        vehicle,
        personnel,
        etaMinutes,
        foodQuantity: foodQty,
        safePlaceId: sp?.id,
        safePlaceName: sp?.name,
        outcomeNote,
        rescuedCount,
        escalationReason,
      });
      setBanner(
        res.queuedOffline
          ? 'Offline: Action queued locally and will sync when signal returns.'
          : 'Action updated & synced to citizen.'
      );
    } catch (err) {
      setBanner(err instanceof Error ? err.message : 'Update failed.');
    } finally {
      setBusy(false);
    }
  };

  const handleSendMessage = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!msgText.trim()) return;
    await sendSosMessage(sos.id, {
      senderId: rescueUser.uid,
      senderName: `${rescueUser.displayName} (${rescueTeam.teamName})`,
      senderRole: 'rescue',
      text: msgText,
    });
    setMsgText('');
  };

  const needsMedical = sos.needs.includes('medical');
  const needsFood = sos.needs.includes('food');

  return (
    <div className="space-y-4 pb-12">
      <div className="no-print flex flex-wrap items-center justify-between gap-2">
        <button
          type="button"
          onClick={onBack}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm font-bold text-slate-700 hover:bg-slate-100"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to SOS List</span>
        </button>

        <div className="flex items-center gap-2">
          <ReadAloudButton
            text={`SOS ${sos.disasterType}. Priority ${priority.score}. ${sos.peopleCounts.total} people. ${sos.location.addressText}`}
          />
          <button
            type="button"
            onClick={() => window.print()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-bold text-slate-700 hover:bg-slate-100"
          >
            <Printer className="h-4 w-4" />
            <span>Print Incident Report</span>
          </button>
        </div>
      </div>

      {banner && (
        <div className="no-print rounded-xl border border-sky-300 bg-sky-50 px-4 py-2.5 text-xs font-bold text-sky-900">
          {banner}
        </div>
      )}

      {/* Header & Priority Explanation */}
      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2 shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <span className="text-xl font-black uppercase text-slate-900">{sos.disasterType}</span>
            <span className="rounded-full bg-red-100 border border-red-300 px-3 py-0.5 text-xs font-black text-red-800">
              Priority {priority.score}/100 ({priority.level})
            </span>
            <span className="rounded-full bg-slate-100 border border-slate-200 px-2.5 py-0.5 text-xs font-bold text-sky-700">
              {sos.status.replace(/_/g, ' ')}
            </span>
          </div>
          {sos.citizenPhone && (
            <a
              href={`tel:${sos.citizenPhone}`}
              className="no-print inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-3.5 py-2 text-xs font-extrabold text-white"
            >
              <PhoneCall className="h-4 w-4" />
              <span>Call {sos.citizenPhone}</span>
            </a>
          )}
        </div>

        <div className="text-xs text-amber-800">
          <strong>Why this priority:</strong> {priority.reasons.join(' • ') || 'Standard active request'}
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-xs pt-2 border-t border-slate-200">
          <div>
            <span className="text-slate-500">Citizen:</span>{' '}
            <strong className="text-slate-900">{sos.citizenName || 'Anonymous'}</strong>
            {sos.isProxy && <span className="text-amber-700"> (Proxy SOS)</span>}
          </div>
          <div>
            <span className="text-slate-500">People:</span>{' '}
            <strong className="text-slate-900">{sos.peopleCounts.total}</strong>
          </div>
          <div>
            <span className="text-slate-500">Network:</span>{' '}
            <strong className="text-slate-900">{sos.networkQualityAtSend}</strong>
          </div>
          <div>
            <span className="text-slate-500">Updated:</span>{' '}
            <strong className="text-slate-900">
              {Math.round((Date.now() - sos.location.updatedAt) / 1000)}s ago
            </strong>
          </div>
        </div>
        {sos.note && (
          <div className="text-xs text-slate-800 bg-slate-50 rounded-xl p-2.5 border border-slate-200">
            Note: {sos.note}
          </div>
        )}
      </div>

      {/* Live Map + OSRM Route */}
      {hasCitizenCoords && (
        <div className="rounded-2xl border border-slate-200 bg-white p-3 space-y-2 shadow-xs">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <div className="flex items-center gap-2 font-bold text-sky-700">
              <Navigation className="h-4 w-4" />
              {route ? (
                <span>
                  OSRM Route: {route.distanceKm} km (~{route.durationMinutes} min drive)
                </span>
              ) : (
                <span>Live Citizen Marker: {sos.location.addressText}</span>
              )}
            </div>
            <div className="no-print flex items-center gap-2">
              {route && route.steps.length > 0 && (
                <button
                  type="button"
                  onClick={() => setShowSteps((s) => !s)}
                  className="text-sky-700 underline font-bold"
                >
                  {showSteps ? 'Hide turns' : `Turns (${route.steps.length})`}
                </button>
              )}
              <a
                href={googleMapsDirectionsUrl(sos.location.lat!, sos.location.lng!)}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1 rounded-lg bg-emerald-50 border border-emerald-200 px-2.5 py-1 text-emerald-700 font-bold"
              >
                <ExternalLink className="h-3.5 w-3.5" />
                <span>Google Maps</span>
              </a>
            </div>
          </div>

          <div className="h-64 rounded-xl overflow-hidden border border-slate-300">
            <MapContainer
              center={[sos.location.lat!, sos.location.lng!]}
              zoom={13}
              className="h-full w-full"
            >
              <TileLayer
                attribution="&copy; OpenStreetMap"
                url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
              />
              <Marker position={[sos.location.lat!, sos.location.lng!]} icon={sosPinIcon}>
                <Popup>Citizen SOS ({sos.peopleCounts.total} people)</Popup>
              </Marker>
              <Marker position={[teamPos.lat, teamPos.lng]} icon={defaultPinIcon}>
                <Popup>{rescueTeam.teamName} (Team GPS)</Popup>
              </Marker>
              {route && route.coordinates.length > 1 && (
                <Polyline positions={route.coordinates} pathOptions={{ color: '#0284c7', weight: 5 }} />
              )}
            </MapContainer>
          </div>

          {showSteps && route && (
            <ol className="max-h-36 overflow-y-auto text-xs text-slate-700 space-y-1 list-decimal list-inside bg-slate-50 border border-slate-200 p-2.5 rounded-xl">
              {route.steps.map((st, idx) => (
                <li key={idx}>
                  {st.instruction} ({st.distanceMeters} m)
                </li>
              ))}
            </ol>
          )}
        </div>
      )}

      {/* Action Checkboxes & Needs-Based Dispatch */}
      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 shadow-xs">
        <h3 className="text-sm font-black text-slate-900 uppercase tracking-wide">
          Response Workflow Checkboxes
        </h3>

        {needsMedical && (
          <div className="rounded-xl border border-rose-300 bg-rose-50 p-2.5 text-xs font-bold text-rose-800">
            Medical need flagged — send medical team along with rescue team.
          </div>
        )}
        {needsFood && (
          <div className="rounded-xl border border-amber-300 bg-amber-50 p-2.5 text-xs font-bold text-amber-900">
            Food / Water requested — log packet quantity when dispatching.
          </div>
        )}

        <div className="space-y-2.5 text-xs">
          {/* 1. Accepted */}
          <div className="flex items-center justify-between rounded-xl border border-slate-200 bg-slate-50 p-3">
            <div>
              <div className="font-bold text-slate-900 flex items-center gap-2">
                <CheckCircle2
                  className={`h-4 w-4 ${sos.checkboxes.accepted ? 'text-emerald-600' : 'text-slate-400'}`}
                />
                <span>[1] Accepted / Acknowledged</span>
              </div>
              {sos.checkboxes.accepted && (
                <div className="text-slate-600 mt-0.5">
                  By {sos.checkboxes.accepted.by} at{' '}
                  {new Date(sos.checkboxes.accepted.at).toLocaleTimeString()}
                </div>
              )}
            </div>
            {!sos.checkboxes.accepted && (
              <button
                type="button"
                disabled={busy}
                onClick={() => void handleAccept()}
                className="no-print rounded-xl bg-emerald-600 hover:bg-emerald-700 px-3 py-2 font-extrabold text-white"
              >
                Accept SOS
              </button>
            )}
          </div>

          {/* 2. Rescue Team Sent */}
          <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 space-y-2">
            <div className="flex items-center justify-between">
              <div className="font-bold text-slate-900 flex items-center gap-2">
                <CheckCircle2
                  className={`h-4 w-4 ${sos.checkboxes.rescueSent ? 'text-emerald-600' : 'text-slate-400'}`}
                />
                <span>[2] Rescue team sent</span>
              </div>
              <button
                type="button"
                disabled={busy}
                onClick={() => void runAction('rescueSent')}
                className="no-print rounded-xl bg-sky-600 hover:bg-sky-700 px-3 py-1.5 font-extrabold text-white"
              >
                Dispatch Team
              </button>
            </div>
            <div className="no-print grid grid-cols-3 gap-2">
              <input
                type="text"
                value={vehicle}
                onChange={(e) => setVehicle(e.target.value)}
                placeholder="Vehicle"
                className="rounded-lg bg-white border border-slate-300 px-2 py-1.5 text-slate-900"
              />
              <input
                type="number"
                min={1}
                value={personnel}
                onChange={(e) => setPersonnel(Number(e.target.value))}
                placeholder="Personnel"
                className="rounded-lg bg-white border border-slate-300 px-2 py-1.5 text-slate-900"
              />
              <input
                type="number"
                min={1}
                value={etaMinutes}
                onChange={(e) => setEtaMinutes(Number(e.target.value))}
                placeholder="ETA min"
                className="rounded-lg bg-white border border-slate-300 px-2 py-1.5 text-slate-900"
              />
            </div>
            {sos.checkboxes.rescueSent && (
              <div className="text-slate-600">
                Dispatched {sos.checkboxes.rescueSent.personnel} personnel ({sos.checkboxes.rescueSent.vehicle}) by{' '}
                {sos.checkboxes.rescueSent.by}
              </div>
            )}
          </div>

          {/* 3. Medical Team Sent */}
          <div className="flex items-center justify-between rounded-xl border border-slate-200 bg-slate-50 p-3">
            <div>
              <div className="font-bold text-slate-900 flex items-center gap-2">
                <CheckCircle2
                  className={`h-4 w-4 ${sos.checkboxes.medicalSent ? 'text-emerald-600' : 'text-slate-400'}`}
                />
                <span>[3] Medical team sent</span>
              </div>
              {sos.checkboxes.medicalSent && (
                <div className="text-slate-600 mt-0.5">By {sos.checkboxes.medicalSent.by}</div>
              )}
            </div>
            <button
              type="button"
              disabled={busy}
              onClick={() => void runAction('medicalSent')}
              className="no-print rounded-xl bg-rose-600 hover:bg-rose-700 px-3 py-1.5 font-extrabold text-white"
            >
              Send Medical
            </button>
          </div>

          {/* 4. Food/Water Sent */}
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-200 bg-slate-50 p-3">
            <div className="font-bold text-slate-900 flex items-center gap-2">
              <CheckCircle2
                className={`h-4 w-4 ${sos.checkboxes.foodSent ? 'text-emerald-600' : 'text-slate-400'}`}
              />
              <span>[4] Food/water supplies sent</span>
            </div>
            <div className="no-print flex items-center gap-2">
              <input
                type="number"
                min={1}
                value={foodQty}
                onChange={(e) => setFoodQty(Number(e.target.value))}
                className="w-20 rounded-lg bg-white border border-slate-300 px-2 py-1.5 text-slate-900"
              />
              <button
                type="button"
                disabled={busy}
                onClick={() => void runAction('foodSent')}
                className="rounded-xl bg-amber-600 hover:bg-amber-700 px-3 py-1.5 font-extrabold text-white"
              >
                Send Supplies
              </button>
            </div>
          </div>

          {/* 5. Shelter Arranged */}
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-200 bg-slate-50 p-3">
            <div className="font-bold text-slate-900 flex items-center gap-2">
              <CheckCircle2
                className={`h-4 w-4 ${sos.checkboxes.shelterArranged ? 'text-emerald-600' : 'text-slate-400'}`}
              />
              <span>
                [5] Shelter arranged{' '}
                {sos.checkboxes.shelterArranged?.safePlaceName
                  ? `(${sos.checkboxes.shelterArranged.safePlaceName})`
                  : ''}
              </span>
            </div>
            <div className="no-print flex items-center gap-2">
              <select
                value={selectedSafePlaceId}
                onChange={(e) => setSelectedSafePlaceId(e.target.value)}
                className="rounded-lg bg-white border border-slate-300 px-2 py-1.5 text-slate-900 max-w-[160px]"
              >
                <option value="">Select Safe Place</option>
                {safePlaces.map((sp) => (
                  <option key={sp.id} value={sp.id}>
                    {sp.name} ({sp.status})
                  </option>
                ))}
              </select>
              <button
                type="button"
                disabled={busy}
                onClick={() => void runAction('shelterArranged')}
                className="rounded-xl bg-sky-600 px-3 py-1.5 font-extrabold text-white"
              >
                Assign
              </button>
            </div>
          </div>

          {/* 6. Reached Location */}
          <div className="flex items-center justify-between rounded-xl border border-slate-200 bg-slate-50 p-3">
            <div className="font-bold text-slate-900 flex items-center gap-2">
              <CheckCircle2
                className={`h-4 w-4 ${sos.checkboxes.reached ? 'text-emerald-600' : 'text-slate-400'}`}
              />
              <span>[6] Reached location</span>
            </div>
            <button
              type="button"
              disabled={busy}
              onClick={() => void runAction('reached')}
              className="no-print rounded-xl bg-indigo-600 px-3 py-1.5 font-extrabold text-white"
            >
              Mark Reached
            </button>
          </div>

          {/* 7. Resolved */}
          <div className="rounded-xl border border-emerald-300 bg-emerald-50 p-3 space-y-2">
            <div className="flex items-center justify-between">
              <div className="font-bold text-emerald-900 flex items-center gap-2">
                <ShieldCheck className="h-4 w-4 text-emerald-600" />
                <span>[7] Work done / Resolved</span>
              </div>
              <button
                type="button"
                disabled={busy}
                onClick={() => void runAction('resolved')}
                className="no-print rounded-xl bg-emerald-600 hover:bg-emerald-700 px-3 py-1.5 font-extrabold text-white"
              >
                Resolve SOS
              </button>
            </div>
            <div className="no-print grid grid-cols-3 gap-2">
              <input
                type="number"
                min={0}
                value={rescuedCount}
                onChange={(e) => setRescuedCount(Number(e.target.value))}
                placeholder="Rescued count"
                className="rounded-lg bg-white border border-slate-300 px-2 py-1.5 text-slate-900"
              />
              <input
                type="text"
                value={outcomeNote}
                onChange={(e) => setOutcomeNote(e.target.value)}
                placeholder="Outcome note"
                className="col-span-2 rounded-lg bg-white border border-slate-300 px-2 py-1.5 text-slate-900"
              />
            </div>
          </div>

          {/* 8. Cannot reach / Escalate */}
          <div className="rounded-xl border border-red-300 bg-red-50 p-3 space-y-2">
            <div className="flex items-center justify-between">
              <div className="font-bold text-red-900 flex items-center gap-2">
                <AlertTriangle className="h-4 w-4 text-red-600" />
                <span>[8] Cannot reach / Escalate</span>
              </div>
              <button
                type="button"
                disabled={busy}
                onClick={() => void runAction('cannotReach')}
                className="no-print rounded-xl bg-red-600 hover:bg-red-700 px-3 py-1.5 font-extrabold text-white"
              >
                Escalate
              </button>
            </div>
            <input
              type="text"
              value={escalationReason}
              onChange={(e) => setEscalationReason(e.target.value)}
              placeholder="Reason (flooded bridge, needs boat/helicopter)..."
              className="no-print w-full rounded-lg bg-white border border-slate-300 px-2.5 py-1.5 text-slate-900"
            />
          </div>
        </div>
      </div>

      {/* Messaging + Quick Replies */}
      <div className="no-print rounded-2xl border border-slate-200 bg-white p-4 space-y-3 shadow-xs">
        <h3 className="text-xs font-black uppercase text-slate-500">
          Direct Message Citizen
        </h3>
        <div className="flex flex-wrap gap-1.5">
          {QUICK_REPLIES.map((qr) => (
            <button
              key={qr}
              type="button"
              onClick={() => setMsgText(qr)}
              className="rounded-lg bg-sky-50 border border-sky-200 px-2.5 py-1 text-[11px] text-sky-800 hover:border-sky-400"
            >
              {qr}
            </button>
          ))}
        </div>
        <div className="space-y-1.5 max-h-40 overflow-y-auto">
          {messages.map((m) => (
            <div
              key={m.id}
              className={`rounded-xl px-3 py-2 text-xs ${
                m.senderRole === 'rescue'
                  ? 'bg-emerald-50 border border-emerald-200 text-emerald-950 ml-6'
                  : 'bg-sky-50 border border-sky-200 text-sky-950 mr-6'
              }`}
            >
              <div className="font-bold opacity-75">
                {m.senderName} • {new Date(m.createdAt).toLocaleTimeString()}
              </div>
              <div className="text-sm">{m.text}</div>
            </div>
          ))}
        </div>
        <form onSubmit={handleSendMessage} className="flex gap-2">
          <input
            type="text"
            maxLength={280}
            value={msgText}
            onChange={(e) => setMsgText(e.target.value)}
            placeholder="Short message to citizen..."
            className="flex-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
          />
          <button
            type="submit"
            className="rounded-xl bg-sky-600 px-4 py-2 text-white font-bold"
          >
            <Send className="h-4 w-4" />
          </button>
        </form>
      </div>

      {/* Append-only Audit Log */}
      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2 shadow-xs">
        <h3 className="text-xs font-black uppercase text-slate-500">
          Immutable Audit Log ({audit.length})
        </h3>
        {audit.map((a) => (
          <div key={a.id} className="text-xs text-slate-700 flex justify-between gap-2 border-b border-slate-100 pb-1">
            <span>
              <strong>{a.actorName}</strong> ({a.actorRole}): {a.action}
              {a.detail ? ` — ${a.detail}` : ''}
            </span>
            <span className="text-slate-500 shrink-0">
              {new Date(a.createdAt).toLocaleString()}
            </span>
          </div>
        ))}
      </div>
    </div>
  );
};
