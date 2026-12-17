import {
  addDoc,
  collection,
  doc,
  getDoc,
  getDocs,
  onSnapshot,
  orderBy,
  query,
  runTransaction,
  setDoc,
  updateDoc,
  where,
  type Unsubscribe,
} from 'firebase/firestore';
import type { HelplineEntry } from '../data/helplines';
import { getLocalDB } from '../lib/db';
import { db } from '../lib/firebase';
import type {
  RescueMemberRole,
  RescueTeamProfile,
  RescueUserProfile,
  ShiftHandoverNote,
  SosDocument,
} from '../types/astra';
import { haversineDistanceKm, haversineDistanceMeters } from './geo';

export interface PriorityResult {
  score: number;
  level: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';
  reasons: string[];
}

export function computeSosPriority(
  sos: SosDocument,
  satelliteFloodRiskOverride?: number
): PriorityResult {
  if (sos.status === 'RESOLVED' || sos.status === 'CANCELLED') {
    return { score: 0, level: 'LOW', reasons: ['Closed'] };
  }

  let score = 10;
  const reasons: string[] = [];

  const pc = sos.peopleCounts;
  const vulnPts =
    pc.injured * 18 +
    pc.pregnant * 14 +
    pc.disabled * 12 +
    pc.elderly * 10 +
    pc.children * 8 +
    Math.min(12, pc.total * 2);

  if (vulnPts > 0) {
    score += vulnPts;
    const parts = [
      pc.injured ? `${pc.injured} injured` : '',
      pc.pregnant ? `${pc.pregnant} pregnant` : '',
      pc.disabled ? `${pc.disabled} disabled` : '',
      pc.elderly ? `${pc.elderly} elderly` : '',
      pc.children ? `${pc.children} children` : '',
    ].filter(Boolean);
    reasons.push(parts.length ? `Vulnerable: ${parts.join(', ')}` : `${pc.total} people`);
  }

  if (sos.needs.includes('medical')) {
    score += 20;
    reasons.push('Medical need (+20)');
  }
  if (sos.needs.includes('rescue')) {
    score += 18;
    reasons.push('Immediate rescue (+18)');
  }
  if (sos.needs.includes('shelter')) {
    score += 10;
    reasons.push('Shelter needed (+10)');
  }
  if (sos.needs.includes('food')) {
    score += 8;
    reasons.push('Food/Water needed (+8)');
  }
  if (sos.needs.includes('safe_report')) {
    score = Math.max(5, score - 25);
    reasons.push('Reporting safe status');
  }

  const minsWaiting = Math.max(0, (Date.now() - sos.createdAt) / 60000);
  const waitPts = Math.min(25, Math.round(minsWaiting * 0.6));
  if (waitPts >= 3 && sos.status === 'NEW') {
    score += waitPts;
    reasons.push(`Waiting ${Math.round(minsWaiting)}m (+${waitPts})`);
  }

  const satRisk = satelliteFloodRiskOverride ?? sos.satelliteFloodRisk ?? 0;
  if (satRisk > 0) {
    const satPts = Math.round(satRisk * 25);
    score += satPts;
    reasons.push(`Satellite flood/damage risk (+${satPts})`);
  }

  const clamped = Math.min(100, Math.max(0, score));
  const level: PriorityResult['level'] =
    clamped >= 75
      ? 'CRITICAL'
      : clamped >= 50
        ? 'HIGH'
        : clamped >= 25
          ? 'MEDIUM'
          : 'LOW';

  return { score: clamped, level, reasons };
}

export function subscribeRescueSosList(
  teamId: string,
  showAllAreas: boolean,
  cb: (items: SosDocument[]) => void
): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }

  const q = showAllAreas
    ? query(collection(db, 'sos'), orderBy('createdAt', 'desc'))
    : query(
        collection(db, 'sos'),
        where('areaIds', 'array-contains', teamId),
        orderBy('createdAt', 'desc')
      );

  let fallbackUnsub: Unsubscribe | null = null;
  const primaryUnsub = onSnapshot(
    q,
    (snap) => {
      const items = snap.docs.map((d) => ({ ...(d.data() as SosDocument), id: d.id }));
      cb(items);
    },
    () => {
      if (!db || fallbackUnsub || showAllAreas) {
        cb([]);
        return;
      }
      const simpleQ = query(collection(db, 'sos'), where('areaIds', 'array-contains', teamId));
      fallbackUnsub = onSnapshot(
        simpleQ,
        (snap) => {
          const items = snap.docs
            .map((d) => ({ ...(d.data() as SosDocument), id: d.id }))
            .sort((a, b) => b.createdAt - a.createdAt);
          cb(items);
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

export async function acceptSosTransaction(
  sosId: string,
  team: RescueTeamProfile,
  user: RescueUserProfile
): Promise<void> {
  if (!db) throw new Error('Firestore not initialized');
  const sosRef = doc(db, 'sos', sosId);

  await runTransaction(db, async (tx) => {
    const snap = await tx.get(sosRef);
    if (!snap.exists()) throw new Error('SOS not found');
    const data = snap.data() as SosDocument;

    if (
      data.assignedTeamId &&
      data.assignedTeamId !== team.id &&
      data.status !== 'NEW' &&
      data.status !== 'ESCALATED'
    ) {
      throw new Error(`Already accepted by ${data.assignedTeamName || 'another team'}`);
    }

    const now = Date.now();
    tx.update(sosRef, {
      status: 'ACCEPTED',
      assignedTeamId: team.id,
      assignedTeamName: team.teamName,
      assignedTeamPhone: team.contactNumbers[0] || team.helplineSmsNumber || '',
      'checkboxes.accepted': { by: user.displayName, at: now },
      updatedAt: now,
    });
  });

  await addDoc(collection(db, 'sos', sosId, 'audit'), {
    action: 'SOS_ACCEPTED',
    actorId: user.uid,
    actorName: user.displayName,
    actorRole: 'rescue',
    detail: `Accepted by ${team.teamName}`,
    createdAt: Date.now(),
  });
}

async function queueOfflineRescueUpdate(sosId: string, patch: Record<string, unknown>) {
  const local = await getLocalDB();
  await local.put('offlineRescueUpdates', {
    id: `ru_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
    sosId,
    patch,
    createdAt: Date.now(),
  });
}

export async function flushOfflineRescueUpdates(): Promise<number> {
  if (!db || !navigator.onLine) return 0;
  const local = await getLocalDB();
  const items = await local.getAll('offlineRescueUpdates');
  let synced = 0;
  for (const item of items) {
    try {
      await updateDoc(doc(db, 'sos', item.sosId), item.patch);
      await local.delete('offlineRescueUpdates', item.id);
      synced += 1;
    } catch {
      // Keep queued
    }
  }
  return synced;
}

export async function performSosWorkflowAction(params: {
  sos: SosDocument;
  team: RescueTeamProfile;
  user: RescueUserProfile;
  actionType:
    | 'rescueSent'
    | 'medicalSent'
    | 'foodSent'
    | 'shelterArranged'
    | 'reached'
    | 'resolved'
    | 'cannotReach';
  vehicle?: string;
  personnel?: number;
  etaMinutes?: number;
  foodQuantity?: number;
  safePlaceId?: string;
  safePlaceName?: string;
  outcomeNote?: string;
  rescuedCount?: number;
  escalationReason?: string;
}): Promise<{ queuedOffline: boolean }> {
  const now = Date.now();
  const { sos, team, user, actionType } = params;

  const patch: Record<string, unknown> = { updatedAt: now };
  let auditAction = '';
  let auditDetail = '';

  if (actionType === 'rescueSent') {
    patch.status = params.etaMinutes ? 'ON_THE_WAY' : 'DISPATCHED';
    if (params.etaMinutes) patch.etaMinutes = params.etaMinutes;
    patch['checkboxes.rescueSent'] = {
      by: user.displayName,
      at: now,
      vehicle: params.vehicle || 'Rescue Vehicle',
      personnel: params.personnel || 2,
      etaMinutes: params.etaMinutes || undefined,
    };
    auditAction = 'RESCUE_TEAM_DISPATCHED';
    auditDetail = `${params.personnel || 2} personnel${params.vehicle ? ` (${params.vehicle})` : ''}${
      params.etaMinutes ? `, ETA ${params.etaMinutes}m` : ''
    }`;
  } else if (actionType === 'medicalSent') {
    patch.status = sos.status === 'NEW' || sos.status === 'ACCEPTED' ? 'DISPATCHED' : sos.status;
    patch['checkboxes.medicalSent'] = { by: user.displayName, at: now };
    auditAction = 'MEDICAL_TEAM_SENT';
    auditDetail = 'Medical kit & responder dispatched';
  } else if (actionType === 'foodSent') {
    const qty = Math.max(1, params.foodQuantity || 5);
    patch.status = sos.status === 'NEW' || sos.status === 'ACCEPTED' ? 'DISPATCHED' : sos.status;
    patch['checkboxes.foodSent'] = { by: user.displayName, at: now, quantity: qty };
    auditAction = 'SUPPLIES_SENT';
    auditDetail = `${qty} food/water packets dispatched`;
  } else if (actionType === 'shelterArranged') {
    patch['checkboxes.shelterArranged'] = {
      by: user.displayName,
      at: now,
      safePlaceId: params.safePlaceId || '',
      safePlaceName: params.safePlaceName || 'Assigned Safe Shelter',
    };
    auditAction = 'SHELTER_ARRANGED';
    auditDetail = params.safePlaceName || 'Shelter assigned';
  } else if (actionType === 'reached') {
    patch.status = 'REACHED';
    patch['checkboxes.reached'] = { by: user.displayName, at: now };
    auditAction = 'TEAM_REACHED_LOCATION';
    auditDetail = `${team.teamName} reached citizen location`;
  } else if (actionType === 'resolved') {
    patch.status = 'RESOLVED';
    patch['checkboxes.resolved'] = {
      by: user.displayName,
      at: now,
      note: params.outcomeNote || 'Rescued / assisted',
      rescuedCount: params.rescuedCount ?? sos.peopleCounts.total,
    };
    auditAction = 'SOS_RESOLVED';
    auditDetail = `${params.rescuedCount ?? sos.peopleCounts.total} people assisted. ${
      params.outcomeNote || ''
    }`.trim();
  } else if (actionType === 'cannotReach') {
    patch.status = 'ESCALATED';
    patch['checkboxes.cannotReach'] = {
      by: user.displayName,
      at: now,
      reason: params.escalationReason || 'Access blocked / needs backup',
    };
    auditAction = 'ESCALATED_CANNOT_REACH';
    auditDetail = params.escalationReason || 'Rerouting to nearest backup team';
  }

  if (!db || !navigator.onLine) {
    await queueOfflineRescueUpdate(sos.id, patch);
    return { queuedOffline: true };
  }

  // Handle escalation routing if cannotReach
  if (actionType === 'cannotReach') {
    const teamsSnap = await getDocs(collection(db, 'teams'));
    const allTeams = teamsSnap.docs.map((d) => d.data() as RescueTeamProfile);
    const point =
      sos.location.lat !== null && sos.location.lng !== null
        ? { lat: sos.location.lat, lng: sos.location.lng }
        : team.area.center;
    const nextNearest = allTeams
      .filter((t) => !sos.areaIds.includes(t.id) && t.id !== team.id)
      .sort(
        (a, b) =>
          haversineDistanceKm(point, a.area.center) - haversineDistanceKm(point, b.area.center)
      )[0];
    if (nextNearest) {
      patch.areaIds = [...sos.areaIds, nextNearest.id];
      auditDetail += ` → Escalated to ${nextNearest.teamName}`;
    }
  }

  await updateDoc(doc(db, 'sos', sos.id), patch);

  // Update team resource inventory in Firestore
  const inv = { ...team.inventory };
  if (actionType === 'rescueSent') {
    inv.personnelAvailable = Math.max(0, inv.personnelAvailable - (params.personnel || 2));
    inv.vehiclesAvailable = Math.max(0, inv.vehiclesAvailable - 1);
  } else if (actionType === 'medicalSent') {
    inv.medicalKits = Math.max(0, inv.medicalKits - 1);
  } else if (actionType === 'foodSent') {
    inv.foodPackets = Math.max(0, inv.foodPackets - (params.foodQuantity || 5));
  } else if (actionType === 'resolved' && sos.checkboxes.rescueSent) {
    inv.personnelAvailable = Math.min(
      team.personnelCount,
      inv.personnelAvailable + (sos.checkboxes.rescueSent.personnel || 2)
    );
    inv.vehiclesAvailable = inv.vehiclesAvailable + 1;
  }

  await updateDoc(doc(db, 'teams', team.id), { inventory: inv, updatedAt: now });

  await addDoc(collection(db, 'sos', sos.id, 'audit'), {
    action: auditAction,
    actorId: user.uid,
    actorName: user.displayName,
    actorRole: 'rescue',
    detail: auditDetail,
    createdAt: now,
  });

  return { queuedOffline: false };
}

export function findDuplicateSosPairs(list: SosDocument[]): Map<string, SosDocument> {
  const active = list.filter(
    (s) => s.status !== 'RESOLVED' && s.status !== 'CANCELLED' && !s.mergedIntoId
  );
  const dupMap = new Map<string, SosDocument>();
  for (let i = 0; i < active.length; i++) {
    for (let j = i + 1; j < active.length; j++) {
      const a = active[i];
      const b = active[j];
      if (
        a.location.lat !== null &&
        a.location.lng !== null &&
        b.location.lat !== null &&
        b.location.lng !== null
      ) {
        const dist = haversineDistanceMeters(
          { lat: a.location.lat, lng: a.location.lng },
          { lat: b.location.lat, lng: b.location.lng }
        );
        const dtMin = Math.abs(a.createdAt - b.createdAt) / 60000;
        if (dist <= 150 && dtMin <= 30) {
          dupMap.set(b.id, a);
        }
      }
    }
  }
  return dupMap;
}

export async function mergeDuplicateSos(
  primary: SosDocument,
  duplicate: SosDocument,
  user: RescueUserProfile
): Promise<void> {
  if (!db) return;
  const now = Date.now();
  const mergedNote = [primary.note, duplicate.note].filter(Boolean).join(' | Merged: ');
  await updateDoc(doc(db, 'sos', primary.id), {
    note: mergedNote,
    'peopleCounts.total': Math.max(primary.peopleCounts.total, duplicate.peopleCounts.total),
    updatedAt: now,
  });
  await updateDoc(doc(db, 'sos', duplicate.id), {
    mergedIntoId: primary.id,
    status: 'CANCELLED',
    updatedAt: now,
  });
  await addDoc(collection(db, 'sos', primary.id, 'audit'), {
    action: 'MERGED_DUPLICATE_SOS',
    actorId: user.uid,
    actorName: user.displayName,
    actorRole: 'rescue',
    detail: `Merged duplicate SOS ${duplicate.id.slice(0, 6)}`,
    createdAt: now,
  });
}

export function subscribeShiftNotes(
  teamId: string,
  cb: (notes: ShiftHandoverNote[]) => void
): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }
  const q = query(
    collection(db, 'shiftNotes'),
    where('teamId', '==', teamId),
    orderBy('createdAt', 'desc')
  );
  let fallbackUnsub: Unsubscribe | null = null;
  const primaryUnsub = onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => ({ ...(d.data() as ShiftHandoverNote), id: d.id })));
    },
    () => {
      if (!db || fallbackUnsub) return;
      const simpleQ = query(collection(db, 'shiftNotes'), where('teamId', '==', teamId));
      fallbackUnsub = onSnapshot(
        simpleQ,
        (snap) => {
          cb(
            snap.docs
              .map((d) => ({ ...(d.data() as ShiftHandoverNote), id: d.id }))
              .sort((a, b) => b.createdAt - a.createdAt)
          );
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

export async function addShiftHandoverNote(
  teamId: string,
  user: RescueUserProfile,
  note: string
): Promise<void> {
  if (!db || !note.trim()) return;
  const ref = doc(collection(db, 'shiftNotes'));
  await setDoc(ref, {
    id: ref.id,
    teamId,
    authorId: user.uid,
    authorName: user.displayName,
    note: note.trim(),
    createdAt: Date.now(),
  });
}

export function subscribeTeamMembers(
  teamId: string,
  cb: (members: RescueUserProfile[]) => void
): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }
  const q = query(collection(db, 'rescueUsers'), where('teamId', '==', teamId));
  return onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => d.data() as RescueUserProfile));
    },
    () => cb([])
  );
}

export async function updateTeamMemberRole(
  uid: string,
  role: RescueMemberRole
): Promise<void> {
  if (!db) return;
  await updateDoc(doc(db, 'rescueUsers', uid), { role });
}

export async function saveEditableHelplines(entries: HelplineEntry[]): Promise<void> {
  if (!db) return;
  await setDoc(doc(db, 'config', 'helplines'), { entries, updatedAt: Date.now() });
}

export async function loadHelplinesOrDefault(
  defaults: HelplineEntry[]
): Promise<HelplineEntry[]> {
  if (!db) return defaults;
  try {
    const snap = await getDoc(doc(db, 'config', 'helplines'));
    if (snap.exists() && Array.isArray(snap.data().entries) && snap.data().entries.length > 0) {
      return snap.data().entries as HelplineEntry[];
    }
  } catch {
    // Fallback
  }
  return defaults;
}
