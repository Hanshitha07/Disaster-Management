import {
  addDoc,
  collection,
  doc,
  onSnapshot,
  orderBy,
  query,
  setDoc,
  updateDoc,
  where,
  type Unsubscribe,
} from 'firebase/firestore';
import { getLocalDB } from '../lib/db';
import { db } from '../lib/firebase';
import type {
  DisasterType,
  GeoLocationData,
  NeedType,
  NetworkQuality,
  PeopleCounts,
  SosDocument,
} from '../types/astra';
import { findNearestHelplineNumber, routePointToTeams } from './geo';

export interface CreateSosInput {
  citizenId: string;
  citizenName: string;
  citizenPhone: string;
  isProxy: boolean;
  proxyNote?: string;
  disasterType: DisasterType;
  needs: NeedType[];
  peopleCounts: PeopleCounts;
  location: GeoLocationData;
  networkQualityAtSend: NetworkQuality;
  note: string;
}

export interface QueuedSosEntry {
  id: string;
  payload: CreateSosInput;
  createdAt: number;
  attempts: number;
  lastAttemptAt?: number;
  lastError?: string;
}

export interface CloudSosRecord extends SosDocument {
  /** True when Firestore has cached this write locally and not yet confirmed server commit */
  hasPendingWrites: boolean;
}

export interface AuditEntry {
  id: string;
  action: string;
  actorId: string;
  actorName: string;
  actorRole: 'citizen' | 'rescue';
  detail?: string;
  createdAt: number;
}

export interface SosMessage {
  id: string;
  senderId: string;
  senderName: string;
  senderRole: 'citizen' | 'rescue';
  text: string;
  createdAt: number;
}

const QUEUE_CHANGE_EVENT = 'astra-sos-queue-changed';

function emitQueueChange(): void {
  window.dispatchEvent(new CustomEvent(QUEUE_CHANGE_EVENT));
}

export async function getQueuedSosItems(): Promise<QueuedSosEntry[]> {
  try {
    const local = await getLocalDB();
    const items = await local.getAll('offlineSosQueue');
    return items.map((i) => ({
      id: i.id,
      payload: i.payload as unknown as CreateSosInput,
      createdAt: i.createdAt,
      attempts: i.attempts,
      lastAttemptAt: i.lastAttemptAt,
      lastError: i.lastError,
    }));
  } catch {
    return [];
  }
}

export function subscribeOfflineSosQueue(cb: (items: QueuedSosEntry[]) => void): () => void {
  const refresh = () => {
    void getQueuedSosItems().then(cb);
  };
  refresh();
  window.addEventListener(QUEUE_CHANGE_EVENT, refresh);
  return () => window.removeEventListener(QUEUE_CHANGE_EVENT, refresh);
}

async function writeSosToFirestore(input: CreateSosInput, createdAtOverride?: number): Promise<string> {
  if (!db) throw new Error('Firestore not initialized');
  const sosRef = doc(collection(db, 'sos'));
  const now = createdAtOverride || Date.now();
  const point =
    input.location.lat !== null && input.location.lng !== null
      ? { lat: input.location.lat, lng: input.location.lng }
      : null;

  const routing = await routePointToTeams(point);

  const docData: SosDocument = {
    id: sosRef.id,
    citizenId: input.citizenId,
    citizenName: input.citizenName,
    citizenPhone: input.citizenPhone,
    isProxy: input.isProxy,
    proxyNote: input.proxyNote || '',
    disasterType: input.disasterType,
    needs: input.needs,
    peopleCounts: input.peopleCounts,
    location: input.location,
    networkQualityAtSend: input.networkQualityAtSend,
    note: input.note,
    status: 'NEW',
    areaIds: routing.areaIds,
    outsideCoverageArea: routing.outsideCoverageArea,
    checkboxes: {},
    createdAt: now,
    updatedAt: Date.now(),
  };

  await setDoc(sosRef, docData);
  await addDoc(collection(db, 'sos', sosRef.id, 'audit'), {
    action: 'SOS_CREATED',
    actorId: input.citizenId,
    actorName: input.citizenName || 'Citizen',
    actorRole: 'citizen',
    detail: `Routed to ${routing.areaIds.length} area(s)${
      routing.outsideCoverageArea ? ' (outside primary coverage)' : ''
    }`,
    createdAt: Date.now(),
  });

  return sosRef.id;
}

export async function enqueueOfflineSos(input: CreateSosInput): Promise<string> {
  const local = await getLocalDB();
  const id = `q_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`;
  await local.put('offlineSosQueue', {
    id,
    payload: input as unknown as Record<string, unknown>,
    createdAt: Date.now(),
    attempts: 0,
  });
  emitQueueChange();
  return id;
}

export async function removeQueuedSos(queueId: string): Promise<void> {
  const local = await getLocalDB();
  await local.delete('offlineSosQueue', queueId);
  emitQueueChange();
}

export async function submitSos(
  input: CreateSosInput,
  networkQuality: NetworkQuality
): Promise<{ queued: boolean; id: string }> {
  if (networkQuality === 'OFFLINE' || !navigator.onLine || !db) {
    const qId = await enqueueOfflineSos(input);
    return { queued: true, id: qId };
  }

  try {
    const sosId = await Promise.race<string>([
      writeSosToFirestore(input),
      new Promise<string>((_, reject) =>
        window.setTimeout(() => reject(new Error('Network write timeout')), 7000)
      ),
    ]);
    return { queued: false, id: sosId };
  } catch {
    const qId = await enqueueOfflineSos(input);
    return { queued: true, id: qId };
  }
}

export async function flushOfflineSosQueue(): Promise<{
  sentCount: number;
  remainingCount: number;
}> {
  if (!navigator.onLine || !db) {
    const items = await getQueuedSosItems();
    return { sentCount: 0, remainingCount: items.length };
  }

  const local = await getLocalDB();
  const items = await getQueuedSosItems();
  let sentCount = 0;

  for (const item of items) {
    try {
      await writeSosToFirestore(item.payload, item.createdAt);
      await local.delete('offlineSosQueue', item.id);
      sentCount += 1;
    } catch (err) {
      await local.put('offlineSosQueue', {
        id: item.id,
        payload: item.payload as unknown as Record<string, unknown>,
        createdAt: item.createdAt,
        attempts: item.attempts + 1,
        lastAttemptAt: Date.now(),
        lastError: err instanceof Error ? err.message : 'Sync failed',
      });
    }
  }

  emitQueueChange();
  const remaining = await getQueuedSosItems();
  return { sentCount, remainingCount: remaining.length };
}

export function subscribeCitizenSosList(
  citizenId: string,
  cb: (list: CloudSosRecord[]) => void
): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }

  const q = query(
    collection(db, 'sos'),
    where('citizenId', '==', citizenId),
    orderBy('createdAt', 'desc')
  );

  let fallbackUnsub: Unsubscribe | null = null;
  const primaryUnsub = onSnapshot(
    q,
    { includeMetadataChanges: true },
    (snap) => {
      const records: CloudSosRecord[] = snap.docs.map((d) => ({
        ...(d.data() as SosDocument),
        id: d.id,
        hasPendingWrites: d.metadata.hasPendingWrites,
      }));
      cb(records);
    },
    () => {
      if (!db || fallbackUnsub) return;
      const simpleQ = query(collection(db, 'sos'), where('citizenId', '==', citizenId));
      fallbackUnsub = onSnapshot(
        simpleQ,
        { includeMetadataChanges: true },
        (snap) => {
          const records: CloudSosRecord[] = snap.docs
            .map((d) => ({
              ...(d.data() as SosDocument),
              id: d.id,
              hasPendingWrites: d.metadata.hasPendingWrites,
            }))
            .sort((a, b) => b.createdAt - a.createdAt);
          cb(records);
        },
        () => cb([])
      );
    }
  );

  return () => {
    primaryUnsub();
    if (fallbackUnsub) fallbackUnsub();
  };
}

export function subscribeSosAudit(sosId: string, cb: (entries: AuditEntry[]) => void): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }
  const q = query(collection(db, 'sos', sosId, 'audit'), orderBy('createdAt', 'asc'));
  return onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<AuditEntry, 'id'>) })));
    },
    () => cb([])
  );
}

export function subscribeSosMessages(sosId: string, cb: (msgs: SosMessage[]) => void): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }
  const q = query(collection(db, 'sos', sosId, 'messages'), orderBy('createdAt', 'asc'));
  return onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<SosMessage, 'id'>) })));
    },
    () => cb([])
  );
}

export async function sendSosMessage(
  sosId: string,
  msg: Omit<SosMessage, 'id' | 'createdAt'>
): Promise<void> {
  if (!db || !msg.text.trim()) return;
  await addDoc(collection(db, 'sos', sosId, 'messages'), {
    ...msg,
    text: msg.text.trim().slice(0, 280),
    createdAt: Date.now(),
  });
}

export async function updateCitizenSosInfo(
  sosId: string,
  citizenId: string,
  citizenName: string,
  patch: { note?: string; needs?: NeedType[]; peopleCounts?: PeopleCounts }
): Promise<void> {
  if (!db) return;
  await updateDoc(doc(db, 'sos', sosId), {
    ...patch,
    updatedAt: Date.now(),
  });
  await addDoc(collection(db, 'sos', sosId, 'audit'), {
    action: 'CITIZEN_UPDATED_SOS',
    actorId: citizenId,
    actorName: citizenName || 'Citizen',
    actorRole: 'citizen',
    detail: patch.note || 'Updated SOS info',
    createdAt: Date.now(),
  });
}

export async function updateCitizenSosLocation(
  sosId: string,
  location: GeoLocationData
): Promise<void> {
  if (!db) return;
  await updateDoc(doc(db, 'sos', sosId), {
    location,
    updatedAt: Date.now(),
  });
}

export async function resolveOrCancelCitizenSos(
  sosId: string,
  citizenId: string,
  citizenName: string,
  status: 'RESOLVED' | 'CANCELLED'
): Promise<void> {
  if (!db) return;
  await updateDoc(doc(db, 'sos', sosId), {
    status,
    updatedAt: Date.now(),
  });
  await addDoc(collection(db, 'sos', sosId, 'audit'), {
    action: status === 'RESOLVED' ? 'CITIZEN_MARKED_SAFE' : 'CITIZEN_CANCELLED_SOS',
    actorId: citizenId,
    actorName: citizenName || 'Citizen',
    actorRole: 'citizen',
    createdAt: Date.now(),
  });
}

export function buildCompactSmsHref(input: {
  disasterType: DisasterType;
  needs: NeedType[];
  peopleTotal: number;
  location: GeoLocationData;
  note?: string;
}): { href: string; helpline: string; body: string } {
  const pt =
    input.location.lat !== null && input.location.lng !== null
      ? { lat: input.location.lat, lng: input.location.lng }
      : null;
  const helpline = findNearestHelplineNumber(pt);
  const locStr = pt
    ? `${pt.lat.toFixed(4)},${pt.lng.toFixed(4)}`
    : input.location.addressText.slice(0, 40) || 'NoGPS';
  const body = `ASTRA SOS|${input.disasterType}|${input.needs.join(',')}|${input.peopleTotal}ppl|${locStr}${
    input.note ? `|${input.note.slice(0, 40)}` : ''
  }`;
  return {
    helpline,
    body,
    href: `sms:${encodeURIComponent(helpline)}?body=${encodeURIComponent(body)}`,
  };
}
