import { useMemo, useState } from 'react';
import { CircleMarker, MapContainer, Popup, TileLayer } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';
import { mapsUrl } from '@/lib/format';
import type { PlaceCard, PlaceCategory, SuggestResponse } from '@/types/api';

const LAYERS: { key: PlaceCategory; label: string; color: string }[] = [
  // Cùng màu với ô icon theo loại (components/category.ts)
  { key: 'STAY', label: 'Chỗ ở', color: '#6366F1' },
  { key: 'FOOD', label: 'Quán ăn', color: '#F97316' },
  { key: 'CAFE', label: 'Cafe', color: '#F59E0B' },
  { key: 'SPOT', label: 'Check-in', color: '#10B981' },
  { key: 'SERVICE', label: 'Dịch vụ', color: '#14B8A6' },
];

/** Bản đồ OpenStreetMap (không cần key). Dùng CircleMarker nên không phải tải ảnh icon của Leaflet. */
export default function MapTab({ data }: { data: SuggestResponse }) {
  const [on, setOn] = useState<Record<PlaceCategory, boolean>>({ STAY: true, FOOD: true, CAFE: true, SPOT: true, SERVICE: false });
  const cards = useMemo(() => {
    const foods = Object.values(data.foods).flatMap((l) => l ?? []);
    const all: PlaceCard[] = [...data.stays, ...foods, ...data.spots, ...data.services];
    const seen = new Set<string>();
    return all.filter((c) => (seen.has(c.place.id) ? false : (seen.add(c.place.id), true)));
  }, [data]);
  const d = data.destination;

  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap gap-2" role="group" aria-label="Lớp bản đồ">
        {LAYERS.map((l) => (
          <label key={l.key} className="flex min-h-10 cursor-pointer items-center gap-2 rounded-full border border-white/15 bg-card px-4 text-sm font-semibold text-slate-300 shadow-sm transition-all duration-200 active:scale-[0.98] has-[:checked]:border-primary has-[:checked]:bg-secondary has-[:checked]:text-secondary-foreground has-[:focus-visible]:ring-2 has-[:focus-visible]:ring-ring">
            <input type="checkbox" className="sr-only" checked={on[l.key]} onChange={(e) => setOn({ ...on, [l.key]: e.target.checked })} />
            <span className="size-3 rounded-full" style={{ background: l.color }} aria-hidden /> {l.label}
          </label>
        ))}
      </div>
      <div className="h-[65dvh] min-h-[360px] overflow-hidden rounded-2xl border bg-card shadow-sm">
        <MapContainer center={[d.lat, d.lon]} zoom={13} scrollWheelZoom className="h-full w-full">
          <TileLayer
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> · Powered by <a href="https://www.geoapify.com/">Geoapify</a>'
            url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
          />
          {cards.filter((c) => on[c.place.category]).map((c) => {
            const layer = LAYERS.find((l) => l.key === c.place.category)!;
            return (
              <CircleMarker key={c.place.id} center={[c.place.lat, c.place.lon]} radius={8}
                pathOptions={{ color: '#ffffff', weight: 2, fillColor: layer.color, fillOpacity: 0.9 }}>
                <Popup>
                  <strong>{c.place.name}</strong>
                  <br />
                  {layer.label} · {c.place.distanceToCenterKm} km tới trung tâm
                  <br />
                  <a href={mapsUrl(c.place.name, c.place.lat, c.place.lon)} target="_blank" rel="noopener noreferrer">Chỉ đường</a>
                </Popup>
              </CircleMarker>
            );
          })}
        </MapContainer>
      </div>
    </div>
  );
}
