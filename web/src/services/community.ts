import {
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
import { getDownloadURL, ref, uploadBytes } from 'firebase/storage';
import { getToken } from 'firebase/messaging';
import { getLocalDB } from '../lib/db';
import { db, getFirebaseMessagingIfSupported, storage } from '../lib/firebase';
import {
  SUPPORTED_LANGUAGES,
  type AlertBroadcast,
  type AlertSeverity,
  type DangerZone,
  type GeoLocationData,
  type LanguageCode,
  type MissingPersonReport,
  type MissingPersonStatus,
  type SafePlace,
  type SafePlaceStatus,
} from '../types/astra';
import { routePointToTeams } from './geo';
import { isGeminiConfigured, translateDictionaryWithGemini } from './gemini';

export async function compressImageUnder150Kb(file: File): Promise<Blob> {
  const bitmap = await createImageBitmap(file);
  const maxDim = 900;
  let w = bitmap.width;
  let h = bitmap.height;
  if (w > maxDim || h > maxDim) {
    const scale = maxDim / Math.max(w, h);
    w = Math.round(w * scale);
    h = Math.round(h * scale);
  }

  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('Canvas unavailable');
  ctx.drawImage(bitmap, 0, 0, w, h);

  let quality = 0.78;
  while (quality >= 0.25) {
    const blob = await new Promise<Blob | null>((resolve) =>
      canvas.toBlob(resolve, 'image/jpeg', quality)
    );
    if (blob && blob.size <= 150 * 1024) {
      return blob;
    }
    quality -= 0.12;
  }

  const finalBlob = await new Promise<Blob | null>((resolve) =>
    canvas.toBlob(resolve, 'image/jpeg', 0.22)
  );
  if (!finalBlob) throw new Error('Image compression failed');
  return finalBlob;
}

export async function createMissingPersonReport(input: {
  reporterId: string;
  reporterName: string;
  reporterPhone: string;
  personName: string;
  age: number | null;
  gender: MissingPersonReport['gender'];
  description: string;
  lastSeenPlace: string;
  lastSeenTime: string;
  location: GeoLocationData;
  photoFile?: File | null;
}): Promise<string> {
  if (!db) throw new Error('Firestore not initialized');
  const repRef = doc(collection(db, 'missingPersons'));
  let photoUrl: string | undefined;

  if (input.photoFile && storage) {
    const compressed = await compressImageUnder150Kb(input.photoFile);
    const storageRef = ref(storage, `missingPersons/${input.reporterId}/${repRef.id}.jpg`);
    await uploadBytes(storageRef, compressed, { contentType: 'image/jpeg' });
    photoUrl = await getDownloadURL(storageRef);
  }

  const point =
    input.location.lat !== null && input.location.lng !== null
      ? { lat: input.location.lat, lng: input.location.lng }
      : null;
  const routing = await routePointToTeams(point);
  const now = Date.now();

  const payload: MissingPersonReport = {
    id: repRef.id,
    reporterId: input.reporterId,
    reporterName: input.reporterName,
    reporterPhone: input.reporterPhone,
    personName: input.personName.trim(),
    age: input.age,
    gender: input.gender,
    description: input.description.trim(),
    lastSeenPlace: input.lastSeenPlace.trim(),
    lastSeenTime: input.lastSeenTime.trim(),
    location: input.location,
    ...(photoUrl ? { photoUrl } : {}),
    status: 'NEW',
    areaIds: routing.areaIds,
    createdAt: now,
    updatedAt: now,
  };

  await setDoc(repRef, payload);
  return repRef.id;
}

export function subscribeCitizenMissingPersons(
  reporterId: string,
  cb: (items: MissingPersonReport[]) => void
): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }
  const q = query(
    collection(db, 'missingPersons'),
    where('reporterId', '==', reporterId),
    orderBy('createdAt', 'desc')
  );
  let fallbackUnsub: Unsubscribe | null = null;
  const primaryUnsub = onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => ({ ...(d.data() as MissingPersonReport), id: d.id })));
    },
    () => {
      if (!db || fallbackUnsub) return;
      const simpleQ = query(
        collection(db, 'missingPersons'),
        where('reporterId', '==', reporterId)
      );
      fallbackUnsub = onSnapshot(
        simpleQ,
        (snap) => {
          cb(
            snap.docs
              .map((d) => ({ ...(d.data() as MissingPersonReport), id: d.id }))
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

export function subscribeRescueMissingPersons(
  teamId: string,
  showAllAreas: boolean,
  cb: (items: MissingPersonReport[]) => void
): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }
  const q = showAllAreas
    ? query(collection(db, 'missingPersons'), orderBy('createdAt', 'desc'))
    : query(
        collection(db, 'missingPersons'),
        where('areaIds', 'array-contains', teamId),
        orderBy('createdAt', 'desc')
      );
  let fallbackUnsub: Unsubscribe | null = null;
  const primaryUnsub = onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => ({ ...(d.data() as MissingPersonReport), id: d.id })));
    },
    () => {
      if (!db || fallbackUnsub || showAllAreas) {
        cb([]);
        return;
      }
      const simpleQ = query(
        collection(db, 'missingPersons'),
        where('areaIds', 'array-contains', teamId)
      );
      fallbackUnsub = onSnapshot(
        simpleQ,
        (snap) => {
          cb(
            snap.docs
              .map((d) => ({ ...(d.data() as MissingPersonReport), id: d.id }))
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

export async function updateMissingPersonStatus(
  id: string,
  status: MissingPersonStatus,
  teamId: string,
  teamName: string
): Promise<void> {
  if (!db) return;
  await updateDoc(doc(db, 'missingPersons', id), {
    status,
    assignedTeamId: teamId,
    assignedTeamName: teamName,
    updatedAt: Date.now(),
  });
}

export async function mergeMissingPersonDuplicate(
  primaryId: string,
  duplicateId: string
): Promise<void> {
  if (!db) return;
  await updateDoc(doc(db, 'missingPersons', duplicateId), {
    mergedIntoId: primaryId,
    status: 'NOT_FOUND',
    updatedAt: Date.now(),
  });
}

export function subscribeSafePlaces(cb: (items: SafePlace[]) => void): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }
  const q = query(collection(db, 'safePlaces'), orderBy('updatedAt', 'desc'));
  return onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => ({ ...(d.data() as SafePlace), id: d.id })));
    },
    () => cb([])
  );
}

export async function saveSafePlace(
  place: Omit<SafePlace, 'id' | 'createdAt' | 'updatedAt'> & { id?: string }
): Promise<string> {
  if (!db) throw new Error('Firestore not initialized');
  const placeRef = place.id
    ? doc(db, 'safePlaces', place.id)
    : doc(collection(db, 'safePlaces'));
  const now = Date.now();
  await setDoc(
    placeRef,
    {
      ...place,
      id: placeRef.id,
      createdAt: now,
      updatedAt: now,
    },
    { merge: true }
  );
  return placeRef.id;
}

export async function updateSafePlaceStatus(
  id: string,
  status: SafePlaceStatus,
  occupancy?: number
): Promise<void> {
  if (!db) return;
  const patch: Record<string, unknown> = { status, updatedAt: Date.now() };
  if (typeof occupancy === 'number') patch.occupancy = occupancy;
  await updateDoc(doc(db, 'safePlaces', id), patch);
}

export async function fetchOsmSafePlacesOverpass(
  lat: number,
  lng: number,
  radiusMeters = 5000
): Promise<SafePlace[]> {
  const cacheKey = `osm_${lat.toFixed(2)}_${lng.toFixed(2)}`;

  const queryStr = `[out:json][timeout:12];
(
  node["amenity"~"hospital|clinic|shelter|school|community_centre|townhall|fire_station|police"](around:${radiusMeters},${lat},${lng});
  way["amenity"~"hospital|clinic|shelter|school|community_centre|townhall|fire_station|police"](around:${radiusMeters},${lat},${lng});
  node["emergency"="shelter"](around:${radiusMeters},${lat},${lng});
);
out center 40;`;

  try {
    const controller = new AbortController();
    const timer = window.setTimeout(() => controller.abort(), 12000);
    const res = await fetch('https://overpass-api.de/api/interpreter', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
      body: `data=${encodeURIComponent(queryStr)}`,
      signal: controller.signal,
    });
    window.clearTimeout(timer);
    if (!res.ok) throw new Error('Overpass error');
    const data = (await res.json()) as {
      elements?: Array<{
        id: number;
        lat?: number;
        lon?: number;
        center?: { lat: number; lon: number };
        tags?: Record<string, string>;
      }>;
    };

    const now = Date.now();
    const places: SafePlace[] = (data.elements || [])
      .map((el) => {
        const pLat = el.lat ?? el.center?.lat;
        const pLng = el.lon ?? el.center?.lon;
        if (typeof pLat !== 'number' || typeof pLng !== 'number') return null;
        const tags = el.tags || {};
        const amenity = tags.amenity || tags.emergency || 'other';
        const type: SafePlace['type'] =
          amenity === 'hospital' || amenity === 'clinic'
            ? 'hospital'
            : amenity === 'school'
              ? 'school'
              : amenity === 'community_centre' || amenity === 'townhall'
                ? 'community_hall'
                : amenity === 'fire_station'
                  ? 'fire_station'
                  : amenity === 'police'
                    ? 'police'
                    : 'shelter';
        return {
          id: `osm_${el.id}`,
          name: tags.name || `${amenity.replace(/_/g, ' ')} #${el.id}`,
          type,
          lat: pLat,
          lng: pLng,
          address: [tags['addr:street'], tags['addr:city']].filter(Boolean).join(', ') || 'OpenStreetMap POI',
          capacity: 0,
          occupancy: 0,
          contact: tags.phone || tags['contact:phone'] || '',
          facilities: [amenity],
          status: 'OPEN' as SafePlaceStatus,
          source: 'osm' as const,
          publishedToCitizens: true,
          createdAt: now,
          updatedAt: now,
        } as SafePlace;
      })
      .filter((p): p is SafePlace => p !== null);

    try {
      const local = await getLocalDB();
      await local.put('cachedSafePlaces', { id: cacheKey, items: places, updatedAt: now }, 'latest');
    } catch {
      // Ignore cache failure
    }
    return places;
  } catch {
    try {
      const local = await getLocalDB();
      const cached = await local.get('cachedSafePlaces', 'latest');
      return (cached?.items as SafePlace[]) || [];
    } catch {
      return [];
    }
  }
}

export function subscribeDangerZones(cb: (items: DangerZone[]) => void): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }
  const q = query(collection(db, 'dangerZones'), orderBy('createdAt', 'desc'));
  return onSnapshot(
    q,
    (snap) => {
      cb(snap.docs.map((d) => ({ ...(d.data() as DangerZone), id: d.id })));
    },
    () => cb([])
  );
}

export async function saveDangerZone(
  zone: Omit<DangerZone, 'id' | 'createdAt' | 'updatedAt'>
): Promise<string> {
  if (!db) throw new Error('Firestore not initialized');
  const zRef = doc(collection(db, 'dangerZones'));
  const now = Date.now();
  await setDoc(zRef, {
    ...zone,
    id: zRef.id,
    createdAt: now,
    updatedAt: now,
  });
  return zRef.id;
}

export async function toggleDangerZoneActive(id: string, active: boolean): Promise<void> {
  if (!db) return;
  await updateDoc(doc(db, 'dangerZones', id), { active, updatedAt: Date.now() });
}

export async function broadcastAreaAlert(input: {
  title: string;
  message: string;
  severity: AlertSeverity;
  alertType: string;
  evacuationNote?: string;
  safePlaceId?: string;
  safePlaceName?: string;
  areaIds: string[];
  teamId: string;
  teamName: string;
}): Promise<string> {
  if (!db) throw new Error('Firestore not initialized');
  const aRef = doc(collection(db, 'alerts'));
  const translations: Partial<Record<LanguageCode, { title: string; message: string }>> = {
    en: { title: input.title, message: input.message },
  };

  if (isGeminiConfigured()) {
    const priorityTargets = SUPPORTED_LANGUAGES.filter((l) =>
      ['te', 'hi', 'ta', 'kn', 'ml', 'bn', 'or', 'mr'].includes(l.code)
    );
    await Promise.all(
      priorityTargets.map(async (lang) => {
        try {
          const translated = await translateDictionaryWithGemini(
            { title: input.title, message: input.message },
            lang.englishName
          );
          if (translated) {
            translations[lang.code] = {
              title: translated.title || input.title,
              message: translated.message || input.message,
            };
          }
        } catch {
          // Skip individual language translation error
        }
      })
    );
  }

  const payload: AlertBroadcast = {
    id: aRef.id,
    title: input.title,
    message: input.message,
    translations,
    severity: input.severity,
    alertType: input.alertType,
    evacuationNote: input.evacuationNote || '',
    safePlaceId: input.safePlaceId || '',
    safePlaceName: input.safePlaceName || '',
    areaIds: input.areaIds.length ? input.areaIds : ['all'],
    teamId: input.teamId,
    teamName: input.teamName,
    createdAt: Date.now(),
  };

  await setDoc(aRef, payload);
  return aRef.id;
}

export function subscribeAlerts(cb: (items: AlertBroadcast[]) => void): Unsubscribe {
  if (!db) {
    cb([]);
    return () => {};
  }
  const q = query(collection(db, 'alerts'), orderBy('createdAt', 'desc'));
  return onSnapshot(
    q,
    (snap) => {
      const items = snap.docs.map((d) => ({ ...(d.data() as AlertBroadcast), id: d.id }));
      cb(items);
      void getLocalDB()
        .then((local) =>
          local.put('cachedAlerts', { id: 'latest', items, updatedAt: Date.now() }, 'latest')
        )
        .catch(() => {});
    },
    () => {
      void getLocalDB()
        .then((local) => local.get('cachedAlerts', 'latest'))
        .then((cached) => cb((cached?.items as AlertBroadcast[]) || []))
        .catch(() => cb([]));
    }
  );
}

export async function registerWebPushToken(citizenUid: string): Promise<{
  ok: boolean;
  reason?: string;
}> {
  const vapidKey = (import.meta.env.VITE_FIREBASE_VAPID_KEY as string | undefined)?.trim();
  if (!vapidKey) {
    return { ok: false, reason: 'VITE_FIREBASE_VAPID_KEY not configured' };
  }
  if (typeof Notification === 'undefined') {
    return { ok: false, reason: 'Notifications unsupported in this browser' };
  }
  const perm = await Notification.requestPermission();
  if (perm !== 'granted') {
    return { ok: false, reason: 'Notification permission denied' };
  }
  const messaging = await getFirebaseMessagingIfSupported();
  if (!messaging || !db) {
    return { ok: false, reason: 'FCM unsupported on this browser' };
  }
  const token = await getToken(messaging, { vapidKey });
  if (token) {
    await updateDoc(doc(db, 'citizens', citizenUid), { fcmToken: token, updatedAt: Date.now() });
    return { ok: true };
  }
  return { ok: false, reason: 'No FCM token issued' };
}
