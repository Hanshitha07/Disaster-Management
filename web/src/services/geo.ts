import { collection, getDocs } from 'firebase/firestore';
import { db } from '../lib/firebase';
import type { CoverageArea, LatLngPoint, RescueTeamProfile } from '../types/astra';

const LS_TEAMS_CACHE = 'astra_cached_teams';
const LS_GEO_CACHE = 'astra_nominatim_cache';

export function haversineDistanceKm(a: LatLngPoint, b: LatLngPoint): number {
  const R = 6371;
  const dLat = ((b.lat - a.lat) * Math.PI) / 180;
  const dLng = ((b.lng - a.lng) * Math.PI) / 180;
  const lat1 = (a.lat * Math.PI) / 180;
  const lat2 = (b.lat * Math.PI) / 180;

  const sinDLat = Math.sin(dLat / 2);
  const sinDLng = Math.sin(dLng / 2);
  const h = sinDLat * sinDLat + Math.cos(lat1) * Math.cos(lat2) * sinDLng * sinDLng;
  return 2 * R * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
}

export function haversineDistanceMeters(a: LatLngPoint, b: LatLngPoint): number {
  return haversineDistanceKm(a, b) * 1000;
}

export function isPointInPolygon(point: LatLngPoint, polygon: LatLngPoint[]): boolean {
  if (polygon.length < 3) return false;
  let inside = false;
  for (let i = 0, j = polygon.length - 1; i < polygon.length; j = i++) {
    const xi = polygon[i].lat;
    const yi = polygon[i].lng;
    const xj = polygon[j].lat;
    const yj = polygon[j].lng;
    const intersect =
      yi > point.lng !== yj > point.lng &&
      point.lat < ((xj - xi) * (point.lng - yi)) / (yj - yi + 1e-12) + xi;
    if (intersect) inside = !inside;
  }
  return inside;
}

export function isPointInCoverageArea(point: LatLngPoint, area: CoverageArea): boolean {
  if (area.polygon && area.polygon.length >= 3) {
    if (isPointInPolygon(point, area.polygon)) return true;
  }
  return haversineDistanceKm(point, area.center) <= area.radiusKm;
}

export function getCachedTeams(): RescueTeamProfile[] {
  try {
    const raw = localStorage.getItem(LS_TEAMS_CACHE);
    return raw ? (JSON.parse(raw) as RescueTeamProfile[]) : [];
  } catch {
    return [];
  }
}

export async function fetchAndCacheTeams(): Promise<RescueTeamProfile[]> {
  if (!db) return getCachedTeams();
  try {
    const snap = await getDocs(collection(db, 'teams'));
    const teams = snap.docs.map((d) => d.data() as RescueTeamProfile);
    localStorage.setItem(LS_TEAMS_CACHE, JSON.stringify(teams));
    return teams;
  } catch {
    return getCachedTeams();
  }
}

export async function routePointToTeams(point: LatLngPoint | null): Promise<{
  areaIds: string[];
  outsideCoverageArea: boolean;
  nearestTeam: RescueTeamProfile | null;
}> {
  const teams = await fetchAndCacheTeams();
  if (teams.length === 0) {
    return { areaIds: ['unassigned-district'], outsideCoverageArea: true, nearestTeam: null };
  }

  if (!point) {
    return {
      areaIds: teams.map((t) => t.id),
      outsideCoverageArea: true,
      nearestTeam: teams[0],
    };
  }

  const matching = teams.filter((t) => isPointInCoverageArea(point, t.area));
  let nearest: RescueTeamProfile | null = null;
  let minKm = Infinity;
  for (const tm of teams) {
    const d = haversineDistanceKm(point, tm.area.center);
    if (d < minKm) {
      minKm = d;
      nearest = tm;
    }
  }

  if (matching.length > 0) {
    return {
      areaIds: matching.map((m) => m.id),
      outsideCoverageArea: false,
      nearestTeam: nearest,
    };
  }

  return {
    areaIds: nearest ? [nearest.id] : ['unassigned-district'],
    outsideCoverageArea: true,
    nearestTeam: nearest,
  };
}

export function findNearestHelplineNumber(point: LatLngPoint | null): string {
  const fallback =
    (import.meta.env.VITE_DEFAULT_HELPLINE_NUMBER as string | undefined)?.trim() || '112';
  const teams = getCachedTeams();
  if (teams.length === 0) return fallback;

  if (!point) {
    const firstWithSms = teams.find((t) => t.helplineSmsNumber || t.contactNumbers[0]);
    return firstWithSms?.helplineSmsNumber || firstWithSms?.contactNumbers[0] || fallback;
  }

  let best: RescueTeamProfile | null = null;
  let bestDist = Infinity;
  for (const tm of teams) {
    const d = haversineDistanceKm(point, tm.area.center);
    if (d < bestDist && (tm.helplineSmsNumber || tm.contactNumbers[0])) {
      bestDist = d;
      best = tm;
    }
  }
  return best?.helplineSmsNumber || best?.contactNumbers[0] || fallback;
}

let lastNominatimCallAt = 0;

/**
 * Reverse geocodes coordinates using OpenStreetMap Nominatim while respecting
 * its usage policy: <= 1 req/sec, local coordinate grid caching, GOOD network only.
 */
export async function reverseGeocodeNominatim(
  lat: number,
  lng: number,
  lang = 'en'
): Promise<string | null> {
  const cacheKey = `${lat.toFixed(3)},${lng.toFixed(3)},${lang}`;
  try {
    const rawCache = localStorage.getItem(LS_GEO_CACHE);
    const cache = rawCache ? (JSON.parse(rawCache) as Record<string, string>) : {};
    if (cache[cacheKey]) return cache[cacheKey];

    const now = Date.now();
    const waitMs = Math.max(0, 1100 - (now - lastNominatimCallAt));
    if (waitMs > 0) {
      await new Promise((r) => setTimeout(r, waitMs));
    }
    lastNominatimCallAt = Date.now();

    const controller = new AbortController();
    const timeout = window.setTimeout(() => controller.abort(), 5000);
    const res = await fetch(
      `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${encodeURIComponent(
        lat
      )}&lon=${encodeURIComponent(lng)}&zoom=16`,
      {
        headers: {
          Accept: 'application/json',
          'Accept-Language': lang,
        },
        signal: controller.signal,
      }
    );
    window.clearTimeout(timeout);
    if (!res.ok) return null;
    const data = (await res.json()) as { display_name?: string };
    const addr = data.display_name?.trim() || null;
    if (addr) {
      const nextCache = { ...cache, [cacheKey]: addr };
      const keys = Object.keys(nextCache);
      if (keys.length > 50) delete nextCache[keys[0]];
      localStorage.setItem(LS_GEO_CACHE, JSON.stringify(nextCache));
    }
    return addr;
  } catch {
    return null;
  }
}
