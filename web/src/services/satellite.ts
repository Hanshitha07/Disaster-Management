import type { LatLngPoint, SosDocument } from '../types/astra';
import { haversineDistanceKm } from './geo';

export interface SatelliteScene {
  id: string;
  collection: 'sentinel-2-l2a' | 'sentinel-1-rtc' | 'sentinel-1-grd';
  platform: string;
  datetime: string;
  timestamp: number;
  cloudCover: number | null;
  bbox: [number, number, number, number];
}

export interface FusionWeights {
  opticalReliability: number;
  sarReliability: number;
  wOptical: number;
  wSar: number;
  recommendedMode: 'OPTICAL' | 'SAR' | 'FUSED' | 'GROUND_VERIFICATION';
  explanation: string;
}

export interface SarFloodAnalysisResult {
  corsReadable: boolean;
  floodedAreaKm2: number | null;
  floodedPixelRatio: number | null;
  overlayDataUrl: string | null;
  overlayBounds: [[number, number], [number, number]] | null;
  sosRiskMap: Record<string, number>;
  note: string;
}

export interface SilentZoneCell {
  id: string;
  lat: number;
  lng: number;
  buildingCount: number;
  sosCount: number;
  floodRisk: number;
  reason: string;
}

const STAC_SEARCH_URL = 'https://planetarycomputer.microsoft.com/api/stac/v1/search';

export function formatRelativeSceneAge(isoDate: string): string {
  const ts = Date.parse(isoDate);
  if (Number.isNaN(ts)) return isoDate;
  const diffHours = Math.max(0, (Date.now() - ts) / 3600000);
  if (diffHours < 24) return `${Math.round(diffHours)} hours ago`;
  const days = Math.round(diffHours / 24);
  return `${days} day${days === 1 ? '' : 's'} ago`;
}

export function buildCoverageBbox(
  center: LatLngPoint,
  radiusKm: number
): [number, number, number, number] {
  const dLat = radiusKm / 111.32;
  const dLng = radiusKm / (111.32 * Math.max(0.2, Math.cos((center.lat * Math.PI) / 180)));
  return [
    Number((center.lng - dLng).toFixed(4)),
    Number((center.lat - dLat).toFixed(4)),
    Number((center.lng + dLng).toFixed(4)),
    Number((center.lat + dLat).toFixed(4)),
  ];
}

async function searchCollectionScenes(params: {
  collections: Array<'sentinel-2-l2a' | 'sentinel-1-rtc' | 'sentinel-1-grd'>;
  bbox: [number, number, number, number];
  startIso: string;
  endIso: string;
  limit?: number;
}): Promise<SatelliteScene[]> {
  const controller = new AbortController();
  const timer = window.setTimeout(() => controller.abort(), 12000);

  const res = await fetch(STAC_SEARCH_URL, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      collections: params.collections,
      bbox: params.bbox,
      datetime: `${params.startIso}/${params.endIso}`,
      limit: params.limit || 12,
      sortby: [{ field: 'properties.datetime', direction: 'desc' }],
    }),
    signal: controller.signal,
  });
  window.clearTimeout(timer);

  if (!res.ok) {
    throw new Error(`Planetary Computer STAC error (${res.status})`);
  }

  const data = (await res.json()) as {
    features?: Array<{
      id: string;
      collection: SatelliteScene['collection'];
      bbox?: [number, number, number, number];
      properties?: {
        datetime?: string;
        platform?: string;
        'eo:cloud_cover'?: number;
      };
    }>;
  };

  return (data.features || []).map((f) => ({
    id: f.id,
    collection: f.collection,
    platform: f.properties?.platform || f.collection,
    datetime: f.properties?.datetime || '',
    timestamp: Date.parse(f.properties?.datetime || '') || 0,
    cloudCover:
      typeof f.properties?.['eo:cloud_cover'] === 'number'
        ? Number(f.properties['eo:cloud_cover'].toFixed(1))
        : null,
    bbox: f.bbox || params.bbox,
  }));
}

export async function fetchPrePostSatelliteScenes(
  center: LatLngPoint,
  radiusKm: number,
  eventDateStr: string
): Promise<{
  preOptical: SatelliteScene[];
  postOptical: SatelliteScene[];
  preSar: SatelliteScene[];
  postSar: SatelliteScene[];
}> {
  const bbox = buildCoverageBbox(center, Math.min(25, Math.max(5, radiusKm)));
  const eventMs = Date.parse(`${eventDateStr}T23:59:59Z`) || Date.now();
  const preStart = new Date(eventMs - 1000 * 60 * 60 * 24 * 60).toISOString();
  const eventEnd = new Date(eventMs).toISOString();
  const postEnd = new Date(Math.max(Date.now(), eventMs + 1000 * 60 * 60 * 24 * 2)).toISOString();

  const [preOptical, postOptical, preSarRtc, postSarRtc] = await Promise.all([
    searchCollectionScenes({
      collections: ['sentinel-2-l2a'],
      bbox,
      startIso: preStart,
      endIso: eventEnd,
      limit: 8,
    }).catch(() => []),
    searchCollectionScenes({
      collections: ['sentinel-2-l2a'],
      bbox,
      startIso: eventEnd,
      endIso: postEnd,
      limit: 8,
    }).catch(() => []),
    searchCollectionScenes({
      collections: ['sentinel-1-rtc'],
      bbox,
      startIso: preStart,
      endIso: eventEnd,
      limit: 8,
    }).catch(() => []),
    searchCollectionScenes({
      collections: ['sentinel-1-rtc'],
      bbox,
      startIso: eventEnd,
      endIso: postEnd,
      limit: 8,
    }).catch(() => []),
  ]);

  let preSar = preSarRtc;
  let postSar = postSarRtc;
  if (preSar.length === 0 || postSar.length === 0) {
    const [preGrd, postGrd] = await Promise.all([
      preSar.length
        ? Promise.resolve(preSar)
        : searchCollectionScenes({
            collections: ['sentinel-1-grd'],
            bbox,
            startIso: preStart,
            endIso: eventEnd,
            limit: 6,
          }).catch(() => []),
      postSar.length
        ? Promise.resolve(postSar)
        : searchCollectionScenes({
            collections: ['sentinel-1-grd'],
            bbox,
            startIso: eventEnd,
            endIso: postEnd,
            limit: 6,
          }).catch(() => []),
    ]);
    preSar = preGrd;
    postSar = postGrd;
  }

  return { preOptical, postOptical, preSar, postSar };
}

export function buildOpticalTileUrl(
  scene: SatelliteScene,
  variant: 'truecolor' | 'ndwi'
): string {
  const base = `https://planetarycomputer.microsoft.com/api/data/v1/item/tiles/WebMercatorQuad/{z}/{x}/{y}@1x?collection=${encodeURIComponent(
    scene.collection
  )}&item=${encodeURIComponent(scene.id)}`;
  if (variant === 'ndwi') {
    return `${base}&expression=(B03-B08)/(B03%2BB08)&asset_as_band=true&colormap_name=blues&rescale=-0.4,0.6`;
  }
  return `${base}&assets=visual`;
}

export function buildSarTileUrl(scene: SatelliteScene): string {
  const rescale = scene.collection === 'sentinel-1-rtc' ? '0,0.3' : '0,600';
  return `https://planetarycomputer.microsoft.com/api/data/v1/item/tiles/WebMercatorQuad/{z}/{x}/{y}@1x?collection=${encodeURIComponent(
    scene.collection
  )}&item=${encodeURIComponent(scene.id)}&assets=vv&rescale=${rescale}&colormap_name=viridis`;
}

export function buildNasaGibsModisUrl(dateStr: string): string {
  return `https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/MODIS_Terra_CorrectedReflectance_TrueColor/default/${dateStr}/GoogleMapsCompatible_Level9/{z}/{y}/{x}.jpg`;
}

export function computeAdaptiveFusionWeights(
  postOptical: SatelliteScene | null,
  postSar: SatelliteScene | null,
  preSar: SatelliteScene | null
): FusionWeights {
  let opticalReliability = 0;
  if (postOptical) {
    const cc = postOptical.cloudCover ?? 50;
    opticalReliability = Math.max(0.05, Math.min(1, (100 - cc) / 100));
  }

  let sarReliability = 0;
  if (postSar && preSar) {
    sarReliability = postSar.collection === 'sentinel-1-rtc' ? 0.9 : 0.75;
  } else if (postSar) {
    sarReliability = 0.55;
  }

  const total = opticalReliability + sarReliability;
  if (total < 0.25) {
    return {
      opticalReliability,
      sarReliability,
      wOptical: 0.5,
      wSar: 0.5,
      recommendedMode: 'GROUND_VERIFICATION',
      explanation:
        'Neither recent cloud-free optical nor SAR imagery is reliable here. Ground verification needed.',
    };
  }

  const wOptical = Number((opticalReliability / total).toFixed(2));
  const wSar = Number((sarReliability / total).toFixed(2));

  let recommendedMode: FusionWeights['recommendedMode'] = 'FUSED';
  let explanation = `Fused reliability: Optical ${Math.round(wOptical * 100)}% / SAR ${Math.round(
    wSar * 100
  )}%.`;

  if (!postOptical || (postOptical.cloudCover ?? 0) > 65) {
    recommendedMode = 'SAR';
    explanation = `Heavy cloud cover (${postOptical?.cloudCover ?? 'N/A'}%) reduces optical visibility — AUTO prioritizes SAR all-weather radar.`;
  } else if (!postSar && opticalReliability > 0.7) {
    recommendedMode = 'OPTICAL';
    explanation = `Clear optical acquisition (${postOptical.cloudCover ?? 0}% cloud) — optical imagery reliable.`;
  }

  return {
    opticalReliability,
    sarReliability,
    wOptical,
    wSar,
    recommendedMode,
    explanation,
  };
}

function latLngToTile(lat: number, lng: number, zoom: number): { x: number; y: number } {
  const n = Math.pow(2, zoom);
  const x = Math.floor(((lng + 180) / 360) * n);
  const latRad = (lat * Math.PI) / 180;
  const y = Math.floor(
    ((1 - Math.log(Math.tan(latRad) + 1 / Math.cos(latRad)) / Math.PI) / 2) * n
  );
  return { x, y };
}

function tileToBounds(x: number, y: number, zoom: number): [[number, number], [number, number]] {
  const n = Math.pow(2, zoom);
  const lngWest = (x / n) * 360 - 180;
  const lngEast = ((x + 1) / n) * 360 - 180;
  const latNorth = (Math.atan(Math.sinh(Math.PI * (1 - (2 * y) / n))) * 180) / Math.PI;
  const latSouth = (Math.atan(Math.sinh(Math.PI * (1 - (2 * (y + 1)) / n))) * 180) / Math.PI;
  return [
    [latSouth, lngWest],
    [latNorth, lngEast],
  ];
}

function loadTileImageCors(url: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = () => reject(new Error('Tile load failed or blocked by CORS'));
    img.src = url;
  });
}

/**
 * Computes SAR backscatter drop (post - pre) in browser canvas over the team center tile.
 * Falls back cleanly if CORS blocks pixel readback.
 */
export async function computeCanvasSarFloodMask(params: {
  center: LatLngPoint;
  radiusKm: number;
  preSar: SatelliteScene | null;
  postSar: SatelliteScene | null;
  dropThreshold: number; // e.g. 25..90 intensity units in rendered tile
  sosList: SosDocument[];
}): Promise<SarFloodAnalysisResult> {
  const { center, radiusKm, preSar, postSar, dropThreshold, sosList } = params;
  if (!preSar || !postSar) {
    return {
      corsReadable: false,
      floodedAreaKm2: null,
      floodedPixelRatio: null,
      overlayDataUrl: null,
      overlayBounds: null,
      sosRiskMap: {},
      note: 'Both pre-event and post-event Sentinel-1 SAR scenes are required for change detection.',
    };
  }

  const zoom = 11;
  const tile = latLngToTile(center.lat, center.lng, zoom);
  const bounds = tileToBounds(tile.x, tile.y, zoom);

  const preUrl = buildSarTileUrl(preSar)
    .replace('{z}', String(zoom))
    .replace('{x}', String(tile.x))
    .replace('{y}', String(tile.y));
  const postUrl = buildSarTileUrl(postSar)
    .replace('{z}', String(zoom))
    .replace('{x}', String(tile.x))
    .replace('{y}', String(tile.y));

  try {
    const [preImg, postImg] = await Promise.all([
      loadTileImageCors(preUrl),
      loadTileImageCors(postUrl),
    ]);

    const w = preImg.width || 256;
    const h = preImg.height || 256;
    const cPre = document.createElement('canvas');
    const cPost = document.createElement('canvas');
    const cOut = document.createElement('canvas');
    cPre.width = cPost.width = cOut.width = w;
    cPre.height = cPost.height = cOut.height = h;

    const ctxPre = cPre.getContext('2d')!;
    const ctxPost = cPost.getContext('2d')!;
    const ctxOut = cOut.getContext('2d')!;
    ctxPre.drawImage(preImg, 0, 0, w, h);
    ctxPost.drawImage(postImg, 0, 0, w, h);

    // Will throw SecurityError if server lacks CORS headers
    const preData = ctxPre.getImageData(0, 0, w, h).data;
    const postData = ctxPost.getImageData(0, 0, w, h).data;
    const outImg = ctxOut.createImageData(w, h);

    let validPixels = 0;
    let floodedPixels = 0;

    for (let i = 0; i < preData.length; i += 4) {
      const preAlpha = preData[i + 3];
      const postAlpha = postData[i + 3];
      if (preAlpha < 10 || postAlpha < 10) continue;

      validPixels += 1;
      // Viridis/grayscale luminance proxy for VV backscatter intensity
      const lumPre = 0.299 * preData[i] + 0.587 * preData[i + 1] + 0.114 * preData[i + 2];
      const lumPost = 0.299 * postData[i] + 0.587 * postData[i + 1] + 0.114 * postData[i + 2];
      const drop = lumPre - lumPost;

      if (drop >= dropThreshold) {
        floodedPixels += 1;
        outImg.data[i] = 6;
        outImg.data[i + 1] = 182;
        outImg.data[i + 2] = 212;
        outImg.data[i + 3] = 165;
      }
    }

    ctxOut.putImageData(outImg, 0, 0);
    const ratio = validPixels > 0 ? floodedPixels / validPixels : 0;
    const coverageAreaKm2 = Math.PI * radiusKm * radiusKm;
    const tileWidthKm = haversineDistanceKm(
      { lat: bounds[0][0], lng: bounds[0][1] },
      { lat: bounds[0][0], lng: bounds[1][1] }
    );
    const tileHeightKm = haversineDistanceKm(
      { lat: bounds[0][0], lng: bounds[0][1] },
      { lat: bounds[1][0], lng: bounds[0][1] }
    );
    const tileAreaKm2 = Math.max(1, tileWidthKm * tileHeightKm);
    const floodedAreaKm2 = Number(
      Math.min(coverageAreaKm2, ratio * tileAreaKm2).toFixed(2)
    );

    // Score SOS coordinates against pixel mask
    const sosRiskMap: Record<string, number> = {};
    const [[south, west], [north, east]] = bounds;
    for (const sos of sosList) {
      if (sos.location.lat === null || sos.location.lng === null) continue;
      const { lat, lng } = sos.location;
      if (lat < south || lat > north || lng < west || lng > east) continue;
      const px = Math.min(w - 1, Math.max(0, Math.floor(((lng - west) / (east - west)) * w)));
      const py = Math.min(h - 1, Math.max(0, Math.floor(((north - lat) / (north - south)) * h)));
      let hits = 0;
      let samples = 0;
      for (let dy = -2; dy <= 2; dy++) {
        for (let dx = -2; dx <= 2; dx++) {
          const sx = Math.min(w - 1, Math.max(0, px + dx));
          const sy = Math.min(h - 1, Math.max(0, py + dy));
          const idx = (sy * w + sx) * 4;
          samples += 1;
          if (outImg.data[idx + 3] > 0) hits += 1;
        }
      }
      if (samples > 0 && hits > 0) {
        sosRiskMap[sos.id] = Number((hits / samples).toFixed(2));
      }
    }

    return {
      corsReadable: true,
      floodedAreaKm2,
      floodedPixelRatio: Number((ratio * 100).toFixed(1)),
      overlayDataUrl: cOut.toDataURL('image/png'),
      overlayBounds: bounds,
      sosRiskMap,
      note: `Computed from real Planetary Computer Sentinel-1 tiles (${validPixels} valid pixels analyzed).`,
    };
  } catch {
    return {
      corsReadable: false,
      floodedAreaKm2: null,
      floodedPixelRatio: null,
      overlayDataUrl: null,
      overlayBounds: null,
      sosRiskMap: {},
      note: 'Browser CORS blocked direct pixel readback on tile host — showing visual swipe/opacity overlay comparison instead.',
    };
  }
}

/**
 * Silent Zones layer: fetches real OSM buildings via Overpass in the team's coverage area
 * and flags populated grid cells with zero SOS reports.
 */
export async function detectSilentZonesOverpass(params: {
  center: LatLngPoint;
  radiusKm: number;
  sosList: SosDocument[];
}): Promise<{ zones: SilentZoneCell[]; note: string }> {
  const { center, radiusKm, sosList } = params;
  const searchRadiusM = Math.min(5000, Math.round(radiusKm * 1000));
  const queryStr = `[out:json][timeout:10];
way["building"](around:${searchRadiusM},${center.lat},${center.lng});
out center 250;`;

  try {
    const controller = new AbortController();
    const timer = window.setTimeout(() => controller.abort(), 11000);
    const res = await fetch('https://overpass-api.de/api/interpreter', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
      body: `data=${encodeURIComponent(queryStr)}`,
      signal: controller.signal,
    });
    window.clearTimeout(timer);
    if (!res.ok) throw new Error('Overpass unavailable');
    const data = (await res.json()) as {
      elements?: Array<{ center?: { lat: number; lon: number } }>;
    };

    const grid = new Map<
      string,
      { latSum: number; lngSum: number; count: number }
    >();
    for (const el of data.elements || []) {
      if (!el.center) continue;
      const key = `${el.center.lat.toFixed(2)},${el.center.lon.toFixed(2)}`;
      const cell = grid.get(key) || { latSum: 0, lngSum: 0, count: 0 };
      cell.latSum += el.center.lat;
      cell.lngSum += el.center.lon;
      cell.count += 1;
      grid.set(key, cell);
    }

    const zones: SilentZoneCell[] = [];
    for (const [key, cell] of grid.entries()) {
      if (cell.count < 8) continue;
      const cellCenter = {
        lat: cell.latSum / cell.count,
        lng: cell.lngSum / cell.count,
      };
      const nearbySos = sosList.filter(
        (s) =>
          s.location.lat !== null &&
          s.location.lng !== null &&
          haversineDistanceKm(cellCenter, { lat: s.location.lat, lng: s.location.lng }) <= 1.2
      );
      if (nearbySos.length === 0) {
        zones.push({
          id: key,
          lat: cellCenter.lat,
          lng: cellCenter.lng,
          buildingCount: cell.count,
          sosCount: 0,
          floodRisk: 0,
          reason: `${cell.count} OSM buildings detected with 0 SOS reports within 1.2 km`,
        });
      }
    }

    zones.sort((a, b) => b.buildingCount - a.buildingCount);
    return {
      zones: zones.slice(0, 12),
      note:
        zones.length > 0
          ? `Found ${zones.length} populated OSM building cluster(s) with zero SOS reports.`
          : 'No uncontacted dense building clusters found in scanned radius.',
    };
  } catch {
    return {
      zones: [],
      note: 'OSM building footprint query unavailable (offline or Overpass rate-limited).',
    };
  }
}
