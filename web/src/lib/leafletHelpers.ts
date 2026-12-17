import { useEffect } from 'react';
import { useMap } from 'react-leaflet';
import L from 'leaflet';

/**
 * Creates an inline SVG Leaflet marker icon so pins render reliably even offline
 * without fetching PNG assets from external CDNs.
 */
export function createPinIcon(fill = '#ef4444'): L.DivIcon {
  return L.divIcon({
    className: 'astra-map-pin',
    html: `<svg xmlns="http://www.w3.org/2000/svg" width="28" height="38" viewBox="0 0 28 38" style="display:block;filter:drop-shadow(0 2px 4px rgba(0,0,0,0.55));">
      <path d="M14 1C6.8 1 1 6.8 1 14c0 9.6 13 22.8 13 22.8S27 23.6 27 14C27 6.8 21.2 1 14 1z" fill="${fill}" stroke="#ffffff" stroke-width="2"/>
      <circle cx="14" cy="14" r="5" fill="#ffffff"/>
    </svg>`,
    iconSize: [28, 38],
    iconAnchor: [14, 38],
    popupAnchor: [0, -34],
  });
}

export const defaultPinIcon = createPinIcon('#0284c7');
export const sosPinIcon = createPinIcon('#ef4444');
export const safePinIcon = createPinIcon('#10b981');

export const MapRecenter: React.FC<{ lat: number; lng: number }> = ({ lat, lng }) => {
  const map = useMap();
  useEffect(() => {
    map.panTo([lat, lng], { animate: true });
  }, [map, lat, lng]);
  return null;
};
