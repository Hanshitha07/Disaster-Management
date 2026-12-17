import React, { useState } from 'react';
import {
  Circle,
  ImageOverlay,
  MapContainer,
  Marker,
  Popup,
  TileLayer,
} from 'react-leaflet';
import { Satellite, Loader2, HelpCircle, Radar, Eye } from 'lucide-react';
import { sosPinIcon } from '../lib/leafletHelpers';
import {
  buildNasaGibsModisUrl,
  buildOpticalTileUrl,
  buildSarTileUrl,
  computeAdaptiveFusionWeights,
  computeCanvasSarFloodMask,
  detectSilentZonesOverpass,
  fetchPrePostSatelliteScenes,
  formatRelativeSceneAge,
  type SarFloodAnalysisResult,
  type SatelliteScene,
  type SilentZoneCell,
} from '../services/satellite';
import type { RescueTeamProfile, SatelliteSummarySnapshot, SosDocument } from '../types/astra';

export const RescueSatellitePanel: React.FC<{
  team: RescueTeamProfile;
  sosList: SosDocument[];
  onRiskScored: (riskMap: Record<string, number>, summary: SatelliteSummarySnapshot) => void;
}> = ({ team, sosList, onRiskScored }) => {
  const todayStr = new Date().toISOString().slice(0, 10);
  const [eventDate, setEventDate] = useState(todayStr);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [preOptical, setPreOptical] = useState<SatelliteScene[]>([]);
  const [postOptical, setPostOptical] = useState<SatelliteScene[]>([]);
  const [preSar, setPreSar] = useState<SatelliteScene[]>([]);
  const [postSar, setPostSar] = useState<SatelliteScene[]>([]);

  const [selectedPostOptIdx, setSelectedPostOptIdx] = useState(0);
  const [selectedPostSarIdx, setSelectedPostSarIdx] = useState(0);
  const [selectedPreSarIdx, setSelectedPreSarIdx] = useState(0);

  const [mode, setMode] = useState<'AUTO' | 'OPTICAL' | 'SAR' | 'FUSED'>('AUTO');
  const [opticalVariant, setOpticalVariant] = useState<'truecolor' | 'ndwi'>('truecolor');
  const [manualOpticalWeight, setManualOpticalWeight] = useState<number | null>(null);
  const [sarDropThreshold, setSarDropThreshold] = useState(32);
  const [opticalOpacity, setOpticalOpacity] = useState(0.75);
  const [sarOpacity, setSarOpacity] = useState(0.7);
  const [showGibs, setShowGibs] = useState(false);
  const [showExplainer, setShowExplainer] = useState(false);

  const [sarResult, setSarResult] = useState<SarFloodAnalysisResult | null>(null);
  const [silentZones, setSilentZones] = useState<SilentZoneCell[]>([]);
  const [silentNote, setSilentNote] = useState<string | null>(null);

  const activePostOpt = postOptical[selectedPostOptIdx] || preOptical[0] || null;
  const activePostSar = postSar[selectedPostSarIdx] || preSar[0] || null;
  const activePreSar = preSar[selectedPreSarIdx] || null;

  const weights = computeAdaptiveFusionWeights(activePostOpt, activePostSar, activePreSar);
  const effectiveOpticalWeight =
    manualOpticalWeight !== null ? manualOpticalWeight : weights.wOptical;
  const effectiveSarWeight = Number((1 - effectiveOpticalWeight).toFixed(2));
  const resolvedMode =
    mode === 'AUTO'
      ? weights.recommendedMode === 'GROUND_VERIFICATION'
        ? 'FUSED'
        : weights.recommendedMode
      : mode;

  const handleSearchAndAnalyze = async () => {
    setLoading(true);
    setError(null);
    try {
      const scenes = await fetchPrePostSatelliteScenes(
        team.area.center,
        team.area.radiusKm,
        eventDate
      );
      setPreOptical(scenes.preOptical);
      setPostOptical(scenes.postOptical);
      setPreSar(scenes.preSar);
      setPostSar(scenes.postSar);
      setSelectedPostOptIdx(0);
      setSelectedPostSarIdx(0);
      setSelectedPreSarIdx(0);

      const pOpt = scenes.postOptical[0] || scenes.preOptical[0] || null;
      const pSar = scenes.postSar[0] || scenes.preSar[0] || null;
      const preS = scenes.preSar[0] || null;

      const mask = await computeCanvasSarFloodMask({
        center: team.area.center,
        radiusKm: team.area.radiusKm,
        preSar: preS,
        postSar: pSar,
        dropThreshold: sarDropThreshold,
        sosList,
      });
      setSarResult(mask);

      const w = computeAdaptiveFusionWeights(pOpt, pSar, preS);
      onRiskScored(mask.sosRiskMap, {
        analyzedAt: Date.now(),
        mode,
        preSceneDate: preS?.datetime || scenes.preOptical[0]?.datetime,
        postSceneDate: pSar?.datetime || pOpt?.datetime,
        cloudCoverPct: pOpt?.cloudCover ?? undefined,
        floodedAreaKm2: mask.floodedAreaKm2 ?? undefined,
        weightOptical: w.wOptical,
        weightSar: w.wSar,
        notes: `${w.explanation} ${mask.note}`,
      });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Satellite query failed');
    } finally {
      setLoading(false);
    }
  };

  const handleRunSilentZones = async () => {
    setSilentNote('Scanning OpenStreetMap building density...');
    const res = await detectSilentZonesOverpass({
      center: team.area.center,
      radiusKm: team.area.radiusKm,
      sosList,
    });
    setSilentZones(res.zones);
    setSilentNote(res.note);
  };

  return (
    <div className="space-y-4 pb-10">
      <div className="rounded-2xl border border-slate-200 bg-white p-4 space-y-3 shadow-xs">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-lg font-black text-slate-900 flex items-center gap-2">
              <Satellite className="h-5 w-5 text-sky-600" />
              <span>Satellite Intelligence (Optical + SAR Fusion)</span>
            </h2>
            <p className="text-xs text-slate-600">
              Real Microsoft Planetary Computer STAC (Sentinel-2 L2A + Sentinel-1 RTC/GRD) & NASA GIBS
            </p>
          </div>
          <button
            type="button"
            onClick={() => setShowExplainer((s) => !s)}
            className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-slate-50 px-3 py-1.5 text-xs font-bold text-sky-700"
          >
            <HelpCircle className="h-4 w-4" />
            <span>How this works</span>
          </button>
        </div>

        {showExplainer && (
          <div className="rounded-xl border border-sky-200 bg-sky-50 p-3 text-xs text-sky-900 space-y-1">
            <p>
              <strong>Explainable Optical-SAR Fusion:</strong> Satellite acquisitions are periodic (not
              instantaneous). Sentinel-2 optical reliability is weighted by <code>1 - cloud_cover</code>,
              while all-weather Sentinel-1 SAR reliability reflects pre/post radar availability.
            </p>
            <p>
              When cloud cover is high, AUTO shifts weight toward SAR backscatter-drop flood detection
              (calm water reflects radar away, lowering VV intensity). This is a transparent threshold &
              index fusion — not an opaque black-box ML model.
            </p>
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 items-end">
          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1">Event Date</label>
            <input
              type="date"
              value={eventDate}
              max={todayStr}
              onChange={(e) => setEventDate(e.target.value)}
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
            />
          </div>
          <button
            type="button"
            disabled={loading}
            onClick={() => void handleSearchAndAnalyze()}
            className="flex items-center justify-center gap-2 rounded-xl bg-sky-600 hover:bg-sky-700 py-2.5 px-4 text-sm font-extrabold text-white"
          >
            {loading ? <Loader2 className="h-4 w-4 animate-spin" /> : <Radar className="h-4 w-4" />}
            <span>Fetch Real Scenes & Fuse</span>
          </button>
          <button
            type="button"
            onClick={() => void handleRunSilentZones()}
            className="flex items-center justify-center gap-2 rounded-xl border border-amber-300 bg-amber-50 py-2.5 px-4 text-sm font-extrabold text-amber-900 hover:bg-amber-100"
          >
            <Eye className="h-4 w-4" />
            <span>Scan Silent Zones (OSM)</span>
          </button>
        </div>

        {error && (
          <div className="rounded-xl border border-red-300 bg-red-50 p-3 text-xs text-red-800">
            {error}
          </div>
        )}

        {/* Mode & Weight Controls */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
          {(['AUTO', 'OPTICAL', 'SAR', 'FUSED'] as const).map((m) => (
            <button
              key={m}
              type="button"
              onClick={() => setMode(m)}
              className={`rounded-xl py-2 text-xs font-black border ${
                mode === m
                  ? 'border-sky-600 bg-sky-600 text-white'
                  : 'border-slate-300 bg-slate-50 text-slate-700'
              }`}
            >
              {m}
            </button>
          ))}
        </div>

        <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs space-y-2">
          <div className="font-bold text-amber-800">{weights.explanation}</div>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div>
              <label className="block text-slate-600 mb-1">
                Fusion Weight (Optical {Math.round(effectiveOpticalWeight * 100)}% / SAR{' '}
                {Math.round(effectiveSarWeight * 100)}%)
              </label>
              <input
                type="range"
                min={0}
                max={1}
                step={0.05}
                value={effectiveOpticalWeight}
                onChange={(e) => setManualOpticalWeight(Number(e.target.value))}
                className="w-full accent-sky-600"
              />
            </div>
            <div>
              <label className="block text-slate-600 mb-1">
                SAR Backscatter Drop Threshold: {sarDropThreshold}
              </label>
              <input
                type="range"
                min={10}
                max={80}
                value={sarDropThreshold}
                onChange={(e) => setSarDropThreshold(Number(e.target.value))}
                className="w-full accent-cyan-600"
              />
            </div>
            <div className="flex items-center justify-between gap-2">
              <select
                value={opticalVariant}
                onChange={(e) => setOpticalVariant(e.target.value as 'truecolor' | 'ndwi')}
                className="rounded-lg bg-white border border-slate-300 px-2 py-1.5 text-slate-900"
              >
                <option value="truecolor">Optical: True Color</option>
                <option value="ndwi">Optical: NDWI Water</option>
              </select>
              <label className="flex items-center gap-1.5 text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={showGibs}
                  onChange={(e) => setShowGibs(e.target.checked)}
                />
                <span>NASA GIBS</span>
              </label>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3 pt-1">
            <div>
              <label className="text-[11px] text-slate-600">
                Optical Opacity ({Math.round(opticalOpacity * 100)}%)
              </label>
              <input
                type="range"
                min={0}
                max={1}
                step={0.05}
                value={opticalOpacity}
                onChange={(e) => setOpticalOpacity(Number(e.target.value))}
                className="w-full accent-emerald-600"
              />
            </div>
            <div>
              <label className="text-[11px] text-slate-600">
                SAR Opacity ({Math.round(sarOpacity * 100)}%)
              </label>
              <input
                type="range"
                min={0}
                max={1}
                step={0.05}
                value={sarOpacity}
                onChange={(e) => setSarOpacity(Number(e.target.value))}
                className="w-full accent-cyan-600"
              />
            </div>
          </div>
        </div>

        {/* Scene Pickers with Honest Acquisition Timestamps */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 text-xs">
          <div className="rounded-xl border border-slate-200 bg-slate-50 p-2.5">
            <div className="font-bold text-slate-700 mb-1">Optical Post-Event</div>
            {postOptical.length === 0 && preOptical.length === 0 ? (
              <div className="text-slate-500">No Sentinel-2 scenes fetched yet.</div>
            ) : (
              <select
                value={selectedPostOptIdx}
                onChange={(e) => setSelectedPostOptIdx(Number(e.target.value))}
                className="w-full bg-white border border-slate-300 rounded-lg p-1.5 text-slate-900"
              >
                {(postOptical.length ? postOptical : preOptical).map((sc, i) => (
                  <option key={sc.id} value={i}>
                    {sc.datetime.slice(0, 10)} ({formatRelativeSceneAge(sc.datetime)}) •{' '}
                    {sc.cloudCover ?? '?'}% cloud
                  </option>
                ))}
              </select>
            )}
          </div>

          <div className="rounded-xl border border-slate-200 bg-slate-50 p-2.5">
            <div className="font-bold text-slate-700 mb-1">SAR Post-Event</div>
            {postSar.length === 0 && preSar.length === 0 ? (
              <div className="text-slate-500">No Sentinel-1 scenes fetched yet.</div>
            ) : (
              <select
                value={selectedPostSarIdx}
                onChange={(e) => setSelectedPostSarIdx(Number(e.target.value))}
                className="w-full bg-white border border-slate-300 rounded-lg p-1.5 text-slate-900"
              >
                {(postSar.length ? postSar : preSar).map((sc, i) => (
                  <option key={sc.id} value={i}>
                    {sc.datetime.slice(0, 10)} ({formatRelativeSceneAge(sc.datetime)}) •{' '}
                    {sc.collection}
                  </option>
                ))}
              </select>
            )}
          </div>

          <div className="rounded-xl border border-slate-200 bg-slate-50 p-2.5">
            <div className="font-bold text-slate-700 mb-1">SAR Pre-Event Baseline</div>
            {preSar.length === 0 ? (
              <div className="text-slate-500">No baseline SAR scene yet.</div>
            ) : (
              <select
                value={selectedPreSarIdx}
                onChange={(e) => setSelectedPreSarIdx(Number(e.target.value))}
                className="w-full bg-white border border-slate-300 rounded-lg p-1.5 text-slate-900"
              >
                {preSar.map((sc, i) => (
                  <option key={sc.id} value={i}>
                    {sc.datetime.slice(0, 10)} ({formatRelativeSceneAge(sc.datetime)})
                  </option>
                ))}
              </select>
            )}
          </div>
        </div>

        {sarResult && (
          <div className="rounded-xl border border-cyan-300 bg-cyan-50 p-3 text-xs text-cyan-950 flex flex-wrap items-center justify-between gap-2">
            <div>
              <strong>SAR Change Detection:</strong>{' '}
              {sarResult.floodedAreaKm2 !== null
                ? `Estimated ${sarResult.floodedAreaKm2} km² changed/flooded (${sarResult.floodedPixelRatio}% of analyzed tile)`
                : 'Visual comparison mode'}
              <div className="text-[11px] opacity-80 mt-0.5">{sarResult.note}</div>
            </div>
            <div className="flex items-center gap-2 text-[11px]">
              <span className="inline-block h-3 w-3 rounded bg-cyan-500" />
              <span>Flood / Backscatter Drop</span>
            </div>
          </div>
        )}

        {silentNote && (
          <div className="rounded-xl border border-amber-300 bg-amber-50 p-3 text-xs text-amber-900">
            <strong>Silent Zones:</strong> {silentNote}
          </div>
        )}
      </div>

      {/* Satellite Map */}
      <div className="h-[420px] rounded-2xl overflow-hidden border border-slate-300">
        <MapContainer
          center={[team.area.center.lat, team.area.center.lng]}
          zoom={11}
          className="h-full w-full"
        >
          <TileLayer
            attribution="&copy; OpenStreetMap"
            url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
          />
          {showGibs && (
            <TileLayer
              url={buildNasaGibsModisUrl(eventDate)}
              opacity={0.55}
              attribution="NASA GIBS MODIS"
            />
          )}
          {activePostOpt && (resolvedMode === 'OPTICAL' || resolvedMode === 'FUSED') && (
            <TileLayer
              url={buildOpticalTileUrl(activePostOpt, opticalVariant)}
              opacity={
                resolvedMode === 'FUSED'
                  ? opticalOpacity * effectiveOpticalWeight
                  : opticalOpacity
              }
            />
          )}
          {activePostSar && (resolvedMode === 'SAR' || resolvedMode === 'FUSED') && (
            <TileLayer
              url={buildSarTileUrl(activePostSar)}
              opacity={
                resolvedMode === 'FUSED' ? sarOpacity * effectiveSarWeight : sarOpacity
              }
            />
          )}
          {sarResult?.overlayDataUrl && sarResult.overlayBounds && (
            <ImageOverlay
              url={sarResult.overlayDataUrl}
              bounds={sarResult.overlayBounds}
              opacity={0.75}
            />
          )}
          <Circle
            center={[team.area.center.lat, team.area.center.lng]}
            radius={team.area.radiusKm * 1000}
            pathOptions={{ color: '#38bdf8', fillOpacity: 0.04 }}
          />
          {sosList
            .filter((s) => s.location.lat !== null && s.location.lng !== null)
            .map((s) => (
              <Marker key={s.id} position={[s.location.lat!, s.location.lng!]} icon={sosPinIcon}>
                <Popup>
                  <strong>{s.disasterType.toUpperCase()}</strong> • {s.peopleCounts.total} people
                  {sarResult?.sosRiskMap[s.id]
                    ? ` • Flood mask overlap: ${Math.round(sarResult.sosRiskMap[s.id] * 100)}%`
                    : ''}
                </Popup>
              </Marker>
            ))}
          {silentZones.map((sz) => (
            <Circle
              key={sz.id}
              center={[sz.lat, sz.lng]}
              radius={550}
              pathOptions={{ color: '#f59e0b', fillColor: '#f59e0b', fillOpacity: 0.3 }}
            >
              <Popup>
                <strong>SILENT ZONE</strong>
                <br />
                {sz.reason}
              </Popup>
            </Circle>
          ))}
        </MapContainer>
      </div>
    </div>
  );
};
