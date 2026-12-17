import { doc, onSnapshot, setDoc, updateDoc, type Unsubscribe } from 'firebase/firestore';
import { db } from '../lib/firebase';
import type { LatLngPoint, LiveShareToken, RescueTeamProfile } from '../types/astra';

const OSRM_BASE =
  (import.meta.env.VITE_OSRM_BASE_URL as string | undefined)?.trim() ||
  'https://router.project-osrm.org';

export interface RouteStep {
  instruction: string;
  distanceMeters: number;
}

export interface OsrmRouteResult {
  coordinates: Array<[number, number]>; // [lat, lng]
  distanceKm: number;
  durationMinutes: number;
  steps: RouteStep[];
}

export async function fetchOsrmRoute(
  from: LatLngPoint,
  to: LatLngPoint,
  profile: 'driving' | 'foot' = 'driving'
): Promise<OsrmRouteResult | null> {
  try {
    const controller = new AbortController();
    const timer = window.setTimeout(() => controller.abort(), 8000);
    const url = `${OSRM_BASE}/route/v1/${profile}/${from.lng},${from.lat};${to.lng},${to.lat}?overview=full&geometries=geojson&steps=true`;
    const res = await fetch(url, { signal: controller.signal });
    window.clearTimeout(timer);
    if (!res.ok) return null;
    const data = (await res.json()) as {
      routes?: Array<{
        distance: number;
        duration: number;
        geometry: { coordinates: Array<[number, number]> };
        legs?: Array<{
          steps?: Array<{
            distance: number;
            name?: string;
            maneuver?: { type?: string; modifier?: string };
          }>;
        }>;
      }>;
    };
    const route = data.routes?.[0];
    if (!route) return null;

    const coordinates: Array<[number, number]> = route.geometry.coordinates.map(
      ([lng, lat]) => [lat, lng]
    );
    const steps: RouteStep[] = (route.legs?.[0]?.steps || []).map((st) => {
      const action = [st.maneuver?.type, st.maneuver?.modifier].filter(Boolean).join(' ');
      const road = st.name ? ` onto ${st.name}` : '';
      return {
        instruction: `${action || 'Continue'}${road}`.trim(),
        distanceMeters: Math.round(st.distance),
      };
    });

    return {
      coordinates,
      distanceKm: Number((route.distance / 1000).toFixed(2)),
      durationMinutes: Math.max(1, Math.round(route.duration / 60)),
      steps,
    };
  } catch {
    return null;
  }
}

export function googleMapsDirectionsUrl(lat: number, lng: number): string {
  return `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(
    `${lat},${lng}`
  )}`;
}

export async function updateTeamLiveLocation(
  teamId: string,
  pt: LatLngPoint
): Promise<void> {
  if (!db) return;
  await updateDoc(doc(db, 'teams', teamId), {
    liveLocation: {
      lat: pt.lat,
      lng: pt.lng,
      updatedAt: Date.now(),
    },
    updatedAt: Date.now(),
  });
}

export function subscribeTeamById(
  teamId: string,
  cb: (team: RescueTeamProfile | null) => void
): Unsubscribe {
  if (!db) {
    cb(null);
    return () => {};
  }
  return onSnapshot(
    doc(db, 'teams', teamId),
    (snap) => {
      cb(snap.exists() ? (snap.data() as RescueTeamProfile) : null);
    },
    () => cb(null)
  );
}

export async function createOrUpdateLiveShare(params: {
  shareId?: string;
  citizenId: string;
  citizenName: string;
  lat: number | null;
  lng: number | null;
  accuracy: number | null;
  addressText: string;
}): Promise<string> {
  if (!db) throw new Error('Firestore unavailable');
  const shareId =
    params.shareId || `sh_${params.citizenId.slice(0, 6)}_${Date.now().toString(36)}`;
  const now = Date.now();
  const payload: LiveShareToken = {
    id: shareId,
    citizenId: params.citizenId,
    citizenName: params.citizenName || 'ASTRA Citizen',
    lat: params.lat,
    lng: params.lng,
    accuracy: params.accuracy,
    addressText: params.addressText,
    expiresAt: now + 1000 * 60 * 60 * 4, // 4 hours
    updatedAt: now,
  };
  await setDoc(doc(db, 'liveShares', shareId), payload, { merge: true });
  return shareId;
}

export function subscribeLiveShare(
  shareId: string,
  cb: (share: LiveShareToken | null) => void
): Unsubscribe {
  if (!db) {
    cb(null);
    return () => {};
  }
  return onSnapshot(
    doc(db, 'liveShares', shareId),
    (snap) => {
      cb(snap.exists() ? (snap.data() as LiveShareToken) : null);
    },
    () => cb(null)
  );
}
