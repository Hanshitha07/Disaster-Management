import React, { useState } from 'react';
import { Circle, MapContainer, Marker, Polygon, TileLayer, useMapEvents } from 'react-leaflet';
import { Crosshair, Pentagon, Trash2 } from 'lucide-react';
import { defaultPinIcon, MapRecenter } from '../lib/leafletHelpers';
import type { CoverageArea, LatLngPoint } from '../types/astra';

const MapClickHandler: React.FC<{
  polygonMode: boolean;
  onSetCenter: (pt: LatLngPoint) => void;
  onAddVertex: (pt: LatLngPoint) => void;
}> = ({ polygonMode, onSetCenter, onAddVertex }) => {
  useMapEvents({
    click(e) {
      const pt = { lat: Number(e.latlng.lat.toFixed(5)), lng: Number(e.latlng.lng.toFixed(5)) };
      if (polygonMode) onAddVertex(pt);
      else onSetCenter(pt);
    },
  });
  return null;
};

export const CoverageAreaPicker: React.FC<{
  value: CoverageArea;
  onChange: (next: CoverageArea) => void;
  hint: string;
}> = ({ value, onChange, hint }) => {
  const [polygonMode, setPolygonMode] = useState(false);

  const handleLocateMe = () => {
    if (!navigator.geolocation) return;
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        onChange({
          ...value,
          center: {
            lat: Number(pos.coords.latitude.toFixed(5)),
            lng: Number(pos.coords.longitude.toFixed(5)),
          },
        });
      },
      () => {},
      { enableHighAccuracy: true, timeout: 8000 }
    );
  };

  return (
    <div className="space-y-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span className="text-xs text-slate-600">{hint}</span>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={handleLocateMe}
            className="inline-flex items-center gap-1.5 rounded-lg bg-white border border-slate-300 px-2.5 py-1.5 text-xs font-semibold text-sky-700 hover:bg-slate-100"
          >
            <Crosshair className="h-3.5 w-3.5" />
            Use GPS
          </button>
          <button
            type="button"
            onClick={() => setPolygonMode((p) => !p)}
            className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1.5 text-xs font-semibold ${
              polygonMode
                ? 'bg-amber-100 border-amber-500 text-amber-900'
                : 'bg-white border-slate-300 text-slate-700'
            }`}
          >
            <Pentagon className="h-3.5 w-3.5" />
            {polygonMode ? 'Drawing Polygon' : 'Draw Polygon'}
          </button>
          {value.polygon && value.polygon.length > 0 && (
            <button
              type="button"
              onClick={() => onChange({ ...value, polygon: [] })}
              className="inline-flex items-center gap-1 rounded-lg bg-red-50 border border-red-300 px-2 py-1.5 text-xs text-red-700"
            >
              <Trash2 className="h-3.5 w-3.5" />
              Clear
            </button>
          )}
        </div>
      </div>

      <div className="h-56 w-full overflow-hidden rounded-2xl border border-slate-300">
        <MapContainer
          center={[value.center.lat, value.center.lng]}
          zoom={10}
          className="h-full w-full"
        >
          <TileLayer
            attribution="&copy; OpenStreetMap contributors"
            url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
          />
          <MapClickHandler
            polygonMode={polygonMode}
            onSetCenter={(pt) => onChange({ ...value, center: pt })}
            onAddVertex={(pt) =>
              onChange({ ...value, polygon: [...(value.polygon || []), pt] })
            }
          />
          <MapRecenter lat={value.center.lat} lng={value.center.lng} />
          <Marker position={[value.center.lat, value.center.lng]} icon={defaultPinIcon} />
          <Circle
            center={[value.center.lat, value.center.lng]}
            radius={value.radiusKm * 1000}
            pathOptions={{ color: '#0284c7', fillColor: '#0ea5e9', fillOpacity: 0.18 }}
          />
          {value.polygon && value.polygon.length >= 3 && (
            <Polygon
              positions={value.polygon.map((p) => [p.lat, p.lng])}
              pathOptions={{ color: '#f59e0b', fillOpacity: 0.2 }}
            />
          )}
        </MapContainer>
      </div>

      <div className="flex items-center justify-between text-xs text-slate-600">
        <span>
          Center: {value.center.lat.toFixed(4)}, {value.center.lng.toFixed(4)}
        </span>
        <span>Radius: {value.radiusKm} km</span>
      </div>
    </div>
  );
};
