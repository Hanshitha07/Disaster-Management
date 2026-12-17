import React, { useEffect, useState } from 'react';
import {
  ArrowLeft,
  CheckCircle2,
  Clock,
  CloudOff,
  MessageSquare,
  PhoneCall,
  RefreshCw,
  Send,
  ShieldCheck,
  Trash2,
  XCircle,
  Navigation,
} from 'lucide-react';
import { useAstra } from '../context/AstraContext';
import {
  buildCompactSmsHref,
  flushOfflineSosQueue,
  removeQueuedSos,
  resolveOrCancelCitizenSos,
  sendSosMessage,
  subscribeSosAudit,
  subscribeSosMessages,
  updateCitizenSosInfo,
  type AuditEntry,
  type CloudSosRecord,
  type QueuedSosEntry,
  type SosMessage,
} from '../services/sos';
import { haversineDistanceKm } from '../services/geo';
import { subscribeTeamById } from '../services/routing';
import type { RescueTeamProfile } from '../types/astra';
import { ReadAloudButton, VoiceInputButton } from './SpeechControls';

const STATUS_STEPS = [
  { key: 'NEW', label: 'Sent to Rescue Server' },
  { key: 'ACCEPTED', label: 'Accepted by Team' },
  { key: 'DISPATCHED', label: 'Team Dispatched' },
  { key: 'ON_THE_WAY', label: 'Help on the Way' },
  { key: 'REACHED', label: 'Reached Location' },
  { key: 'RESOLVED', label: 'Resolved' },
] as const;

function stepIndexForStatus(status: CloudSosRecord['status']): number {
  switch (status) {
    case 'NEW':
    case 'ESCALATED':
      return 0;
    case 'ACCEPTED':
      return 1;
    case 'DISPATCHED':
      return 2;
    case 'ON_THE_WAY':
      return 3;
    case 'REACHED':
      return 4;
    case 'RESOLVED':
      return 5;
    default:
      return 0;
  }
}

export const QueuedSosStatusView: React.FC<{
  item: QueuedSosEntry;
  onBack: () => void;
}> = ({ item, onBack }) => {
  const { t } = useAstra();
  const [retrying, setRetrying] = useState(false);

  const sms = buildCompactSmsHref({
    disasterType: item.payload.disasterType,
    needs: item.payload.needs,
    peopleTotal: item.payload.peopleCounts.total,
    location: item.payload.location,
    note: item.payload.note,
  });

  const handleRetry = async () => {
    setRetrying(true);
    try {
      await flushOfflineSosQueue();
    } finally {
      setRetrying(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-5 max-w-xl mx-auto space-y-5">
      <div className="flex items-center justify-between">
        <button
          type="button"
          onClick={onBack}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm font-bold text-slate-700 hover:bg-slate-100"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>{t('back')}</span>
        </button>
        <ReadAloudButton text={t('queued_offline_banner')} />
      </div>

      <div className="rounded-3xl border-2 border-amber-400 bg-amber-50 p-5 space-y-3">
        <div className="flex items-center gap-2.5 text-amber-900">
          <CloudOff className="h-7 w-7 shrink-0 text-amber-600" />
          <div>
            <span className="inline-block rounded-full bg-amber-200 border border-amber-400 px-2.5 py-0.5 text-xs font-black uppercase text-amber-900 mb-1">
              QUEUED OFFLINE — NOT YET SUBMITTED
            </span>
            <h1 className="text-lg font-black text-slate-900">{t('queued_offline_banner')}</h1>
          </div>
        </div>
        <div className="text-xs text-amber-900/90 space-y-1">
          <div>Saved: {new Date(item.createdAt).toLocaleTimeString()}</div>
          <div>Retry attempts: {item.attempts}</div>
          {item.lastError && <div>Last attempt: {item.lastError}</div>}
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2 text-sm shadow-xs">
        <div className="font-extrabold text-slate-900 uppercase">
          {item.payload.disasterType} • {item.payload.peopleCounts.total} people
        </div>
        <div className="text-slate-700">Needs: {item.payload.needs.join(', ')}</div>
        <div className="text-slate-500 text-xs">{item.payload.location.addressText}</div>
      </div>

      <div className="grid grid-cols-1 gap-3">
        <button
          type="button"
          disabled={retrying}
          onClick={handleRetry}
          className="flex items-center justify-center gap-2 rounded-2xl bg-sky-600 hover:bg-sky-700 py-4 font-extrabold text-white"
        >
          <RefreshCw className={`h-5 w-5 ${retrying ? 'animate-spin' : ''}`} />
          <span>Retry Cloud Sync Now</span>
        </button>

        <a
          href={sms.href}
          className="flex items-center justify-center gap-2 rounded-2xl border border-amber-400 bg-amber-50 py-4 font-extrabold text-amber-900 hover:bg-amber-100"
        >
          <MessageSquare className="h-5 w-5" />
          <span>
            {t('send_as_sms')} ({sms.helpline})
          </span>
        </a>

        <button
          type="button"
          onClick={() => {
            void removeQueuedSos(item.id).then(onBack);
          }}
          className="flex items-center justify-center gap-2 rounded-2xl border border-red-200 bg-white py-3 text-sm font-bold text-red-700 hover:bg-red-50"
        >
          <Trash2 className="h-4 w-4" />
          <span>Delete Queued Draft</span>
        </button>
      </div>
    </div>
  );
};

export const CloudSosStatusView: React.FC<{
  sos: CloudSosRecord;
  liveGpsActive: boolean;
  wakeLockActive: boolean;
  onBack: () => void;
}> = ({ sos, liveGpsActive, wakeLockActive, onBack }) => {
  const { authUser, citizenProfile, t } = useAstra();
  const [audit, setAudit] = useState<AuditEntry[]>([]);
  const [messages, setMessages] = useState<SosMessage[]>([]);
  const [msgText, setMsgText] = useState('');
  const [updateNote, setUpdateNote] = useState('');
  const [showUpdateBox, setShowUpdateBox] = useState(false);
  const [assignedTeam, setAssignedTeam] = useState<RescueTeamProfile | null>(null);

  useEffect(() => {
    const u1 = subscribeSosAudit(sos.id, setAudit);
    const u2 = subscribeSosMessages(sos.id, setMessages);
    const u3 = sos.assignedTeamId
      ? subscribeTeamById(sos.assignedTeamId, setAssignedTeam)
      : () => {};
    return () => {
      u1();
      u2();
      u3();
    };
  }, [sos.id, sos.assignedTeamId]);

  const teamDistanceKm =
    assignedTeam?.liveLocation &&
    sos.location.lat !== null &&
    sos.location.lng !== null
      ? haversineDistanceKm(
          { lat: assignedTeam.liveLocation.lat, lng: assignedTeam.liveLocation.lng },
          { lat: sos.location.lat, lng: sos.location.lng }
        ).toFixed(1)
      : null;

  const currentIdx = stepIndexForStatus(sos.status);
  const isAcknowledged =
    sos.status !== 'NEW' && sos.status !== 'CANCELLED' && sos.status !== 'ESCALATED';

  const statusHeadline = sos.hasPendingWrites
    ? t('queued_offline_banner')
    : sos.status === 'NEW'
      ? t('submitted_waiting_banner')
      : sos.status === 'CANCELLED'
        ? 'SOS Cancelled'
        : `${t('acknowledged_banner')}${sos.assignedTeamName ? `: ${sos.assignedTeamName}` : ''}`;

  const handleSendMsg = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!authUser || !msgText.trim()) return;
    await sendSosMessage(sos.id, {
      senderId: authUser.uid,
      senderName: citizenProfile?.name || 'Citizen',
      senderRole: 'citizen',
      text: msgText,
    });
    setMsgText('');
  };

  const handleUpdateNote = async () => {
    if (!authUser || !updateNote.trim()) return;
    await updateCitizenSosInfo(sos.id, authUser.uid, citizenProfile?.name || 'Citizen', {
      note: sos.note ? `${sos.note} | Update: ${updateNote}` : updateNote,
    });
    setUpdateNote('');
    setShowUpdateBox(false);
  };

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-5 max-w-xl mx-auto space-y-5 pb-12">
      <div className="flex items-center justify-between gap-2">
        <button
          type="button"
          onClick={onBack}
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm font-bold text-slate-700 hover:bg-slate-100"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>{t('back')}</span>
        </button>
        <ReadAloudButton text={statusHeadline} />
      </div>

      <div
        className={`rounded-3xl border-2 p-5 space-y-2 ${
          sos.hasPendingWrites
            ? 'border-amber-400 bg-amber-50'
            : sos.status === 'RESOLVED'
              ? 'border-emerald-400 bg-emerald-50'
              : sos.status === 'CANCELLED'
                ? 'border-slate-300 bg-white'
                : isAcknowledged
                  ? 'border-emerald-400 bg-emerald-50'
                  : 'border-sky-400 bg-sky-50'
        }`}
      >
        <div className="flex flex-wrap items-center gap-2">
          {sos.hasPendingWrites ? (
            <span className="rounded-full bg-amber-200 px-3 py-1 text-xs font-black text-amber-900">
              PENDING SYNC (OFFLINE CACHE)
            </span>
          ) : sos.status === 'NEW' ? (
            <span className="rounded-full bg-sky-200 px-3 py-1 text-xs font-black text-sky-900">
              SUBMITTED TO CLOUD • AWAITING TEAM
            </span>
          ) : (
            <span className="rounded-full bg-emerald-200 px-3 py-1 text-xs font-black text-emerald-900">
              {sos.status.replace(/_/g, ' ')}
            </span>
          )}
          {sos.etaMinutes ? (
            <span className="rounded-full bg-white border border-slate-300 px-3 py-1 text-xs font-black text-slate-900">
              ETA: ~{sos.etaMinutes} min
            </span>
          ) : null}
        </div>
        <h1 className="text-lg font-black text-slate-900">{statusHeadline}</h1>
        {sos.outsideCoverageArea && (
          <p className="text-xs text-amber-800">
            Outside primary team boundary — routed to nearest rescue team.
          </p>
        )}
      </div>

      {sos.assignedTeamName && (
        <div className="rounded-2xl border border-emerald-300 bg-white p-4 flex items-center justify-between gap-3 shadow-xs">
          <div>
            <div className="text-xs text-slate-500 uppercase font-bold">Assigned Rescue Team</div>
            <div className="text-base font-black text-slate-900">{sos.assignedTeamName}</div>
            {teamDistanceKm && (
              <div className="text-xs font-bold text-sky-700 mt-0.5">
                Team is {teamDistanceKm} km away (live GPS)
              </div>
            )}
          </div>
          {sos.assignedTeamPhone && (
            <a
              href={`tel:${sos.assignedTeamPhone}`}
              className="inline-flex items-center gap-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 px-4 py-2.5 text-sm font-extrabold text-white"
            >
              <PhoneCall className="h-4 w-4" />
              <span>{t('call_team')}</span>
            </a>
          )}
        </div>
      )}

      {liveGpsActive && sos.status !== 'RESOLVED' && sos.status !== 'CANCELLED' && (
        <div className="rounded-2xl border border-sky-300 bg-sky-50 p-3 flex items-start gap-2.5 text-xs text-sky-900">
          <Navigation className="h-4 w-4 shrink-0 text-sky-600 mt-0.5 animate-pulse" />
          <div>
            <div className="font-bold">{t('live_gps_keep_on')}</div>
            <div className="opacity-85 mt-0.5">
              Wake Lock: {wakeLockActive ? 'Active' : 'Browser fallback'} • Last fix:{' '}
              {sos.location.lat !== null
                ? `${sos.location.lat.toFixed(5)}, ${sos.location.lng?.toFixed(5)} (±${sos.location.accuracy ?? '?'}m)`
                : sos.location.addressText}
            </div>
          </div>
        </div>
      )}

      {sos.status !== 'CANCELLED' && (
        <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 shadow-xs">
          <h2 className="text-xs font-extrabold uppercase tracking-wider text-slate-500">
            Live Response Timeline
          </h2>
          <div className="space-y-2.5">
            {STATUS_STEPS.map((st, idx) => {
              const reached = !sos.hasPendingWrites && idx <= currentIdx;
              return (
                <div key={st.key} className="flex items-center gap-3">
                  {reached ? (
                    <CheckCircle2 className="h-5 w-5 text-emerald-600 shrink-0" />
                  ) : (
                    <Clock className="h-5 w-5 text-slate-300 shrink-0" />
                  )}
                  <span
                    className={`text-sm font-bold ${
                      reached ? 'text-slate-900' : 'text-slate-400'
                    }`}
                  >
                    {st.label}
                  </span>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {sos.status !== 'RESOLVED' && sos.status !== 'CANCELLED' && authUser && (
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
          <button
            type="button"
            onClick={() => setShowUpdateBox((v) => !v)}
            className="rounded-xl border border-slate-300 bg-white py-3 px-3 text-xs font-extrabold text-sky-700 hover:bg-slate-50"
          >
            {t('update_my_sos')}
          </button>
          <button
            type="button"
            onClick={() =>
              void resolveOrCancelCitizenSos(
                sos.id,
                authUser.uid,
                citizenProfile?.name || 'Citizen',
                'RESOLVED'
              )
            }
            className="flex items-center justify-center gap-1.5 rounded-xl bg-emerald-600 hover:bg-emerald-700 py-3 px-3 text-xs font-extrabold text-white"
          >
            <ShieldCheck className="h-4 w-4" />
            <span>{t('i_am_safe_now')}</span>
          </button>
          <button
            type="button"
            onClick={() =>
              void resolveOrCancelCitizenSos(
                sos.id,
                authUser.uid,
                citizenProfile?.name || 'Citizen',
                'CANCELLED'
              )
            }
            className="flex items-center justify-center gap-1.5 rounded-xl border border-red-300 bg-red-50 py-3 px-3 text-xs font-extrabold text-red-700 hover:bg-red-100"
          >
            <XCircle className="h-4 w-4" />
            <span>{t('cancel_false_alarm')}</span>
          </button>
        </div>
      )}

      {showUpdateBox && (
        <div className="rounded-2xl border border-sky-300 bg-white p-4 space-y-2 shadow-xs">
          <div className="flex gap-2">
            <input
              type="text"
              value={updateNote}
              onChange={(e) => setUpdateNote(e.target.value)}
              placeholder="Add situation update..."
              className="flex-1 rounded-xl border border-slate-300 bg-white px-3 py-2.5 text-sm text-slate-900"
            />
            <VoiceInputButton compact onResult={(txt) => setUpdateNote(txt)} />
          </div>
          <button
            type="button"
            onClick={handleUpdateNote}
            className="w-full rounded-xl bg-sky-600 py-2.5 text-sm font-bold text-white"
          >
            Save Update
          </button>
        </div>
      )}

      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 shadow-xs">
        <h2 className="text-xs font-extrabold uppercase tracking-wider text-slate-500">
          Short Messages with Rescue Team
        </h2>
        <div className="space-y-2 max-h-48 overflow-y-auto">
          {messages.length === 0 ? (
            <p className="text-xs text-slate-500">No messages yet.</p>
          ) : (
            messages.map((m) => (
              <div
                key={m.id}
                className={`rounded-xl px-3 py-2 text-xs ${
                  m.senderRole === 'citizen'
                    ? 'bg-sky-50 border border-sky-200 text-sky-950 ml-6'
                    : 'bg-emerald-50 border border-emerald-200 text-emerald-950 mr-6'
                }`}
              >
                <div className="font-bold opacity-75">
                  {m.senderName} • {new Date(m.createdAt).toLocaleTimeString()}
                </div>
                <div className="mt-0.5 text-sm">{m.text}</div>
              </div>
            ))
          )}
        </div>
        <form onSubmit={handleSendMsg} className="flex gap-2">
          <input
            type="text"
            maxLength={280}
            value={msgText}
            onChange={(e) => setMsgText(e.target.value)}
            placeholder="Short message..."
            className="flex-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
          />
          <button
            type="submit"
            className="rounded-xl bg-sky-600 px-3.5 py-2 text-white font-bold"
          >
            <Send className="h-4 w-4" />
          </button>
        </form>
      </div>

      {audit.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-2 shadow-xs">
          <h2 className="text-xs font-extrabold uppercase tracking-wider text-slate-500">
            Activity Log
          </h2>
          {audit.map((a) => (
            <div key={a.id} className="text-xs text-slate-700 flex justify-between gap-2">
              <span>
                <strong>{a.actorName}</strong>: {a.action}
                {a.detail ? ` (${a.detail})` : ''}
              </span>
              <span className="text-slate-500 shrink-0">
                {new Date(a.createdAt).toLocaleTimeString()}
              </span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
