import React, { useEffect, useState } from 'react';
import { MapContainer, Marker, TileLayer } from 'react-leaflet';
import { MapPin, Clock, AlertTriangle, ArrowLeft } from 'lucide-react';
import { defaultPinIcon, MapRecenter } from '../lib/leafletHelpers';
import { subscribeLiveShare } from '../services/routing';
import type { LiveShareToken } from '../types/astra';

export const LiveShareViewer: React.FC<{ shareId: string }> = ({ shareId }) => {
  const [share, setShare] = useState<LiveShareToken | null>(null);
  const [loaded, setLoaded] = useState(false);

  useEffect(() => {
    const unsub = subscribeLiveShare(shareId, (data) => {
      setShare(data);
      setLoaded(true);
    });
    return unsub;
  }, [shareId]);

  const expired = share ? Date.now() > share.expiresAt : false;

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-6 max-w-xl mx-auto space-y-4">
      <div className="flex items-center justify-between">
        <a
          href="/"
          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-bold text-slate-700"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Open ASTRA App</span>
        </a>
        <span className="text-xs font-bold text-emerald-700">ASTRA Live Location Share</span>
      </div>

      {!loaded ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-6 text-center text-slate-600">
          Loading shared location...
        </div>
      ) : !share || expired ? (
        <div className="rounded-2xl border border-amber-300 bg-amber-50 p-6 text-center space-y-2">
          <AlertTriangle className="h-10 w-10 text-amber-600 mx-auto" />
          <div className="text-lg font-extrabold text-slate-900">
            {expired ? 'This live location link has expired' : 'Live share link not found'}
          </div>
          <p className="text-xs text-slate-600">
            Ask your contact to generate a fresh ASTRA live-location share link.
          </p>
        </div>
      ) : (
        <div className="space-y-4">
          <div className="rounded-2xl border border-emerald-300 bg-emerald-50 p-4 space-y-1">
            <div className="text-xs uppercase font-bold text-emerald-700">Sharing Live Location</div>
            <h1 className="text-xl font-black text-slate-900">{share.citizenName}</h1>
            <div className="text-xs text-slate-600 flex items-center gap-1.5">
              <Clock className="h-3.5 w-3.5" />
              <span>
                Updated {new Date(share.updatedAt).toLocaleTimeString()} • Expires{' '}
                {new Date(share.expiresAt).toLocaleTimeString()}
              </span>
            </div>
            <div className="text-xs text-slate-700 pt-1 flex items-start gap-1.5">
              <MapPin className="h-4 w-4 text-sky-600 shrink-0" />
              <span>
                {share.addressText || 'GPS fix'}
                {share.lat !== null && share.lng !== null
                  ? ` (${share.lat.toFixed(5)}, ${share.lng.toFixed(5)} ±${share.accuracy ?? '?'}m)`
                  : ''}
              </span>
            </div>
          </div>

          {share.lat !== null && share.lng !== null && (
            <div className="h-72 rounded-2xl overflow-hidden border border-slate-300">
              <MapContainer center={[share.lat, share.lng]} zoom={15} className="h-full w-full">
                <TileLayer
                  attribution="&copy; OpenStreetMap"
                  url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
                />
                <MapRecenter lat={share.lat} lng={share.lng} />
                <Marker position={[share.lat, share.lng]} icon={defaultPinIcon} />
              </MapContainer>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
