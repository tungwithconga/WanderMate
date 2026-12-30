import type { Slot, TripItemView } from '@/types/api';

const nf = new Intl.NumberFormat('vi-VN');

export const vnd = (n?: number | null) => (n == null ? '' : `${nf.format(Math.round(n))} ₫`);

export const vndShort = (n?: number | null) => {
  if (n == null) return '';
  if (n >= 1_000_000) return `${nf.format(Math.round(n / 100_000) / 10)} tr`;
  if (n >= 1_000) return `${nf.format(Math.round(n / 1_000))}k`;
  return `${n}`;
};

export const priceRange = (min?: number, max?: number, unit?: string) => {
  if (min == null && max == null) return '';
  const body = min != null && max != null && min !== max ? `${vndShort(min)}–${vndShort(max)}` : vndShort(min ?? max);
  return unit ? `${body}/${unit}` : body;
};

/** Ngày theo giờ máy, dạng yyyy-mm-dd (không dùng toISOString vì lệch múi giờ). */
export const ymd = (d: Date) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

export const parseYmd = (s: string) => {
  const [y, m, d] = s.split('-').map(Number);
  return new Date(y, m - 1, d);
};

export const addDays = (s: string, n: number) => {
  const d = parseYmd(s);
  d.setDate(d.getDate() + n);
  return ymd(d);
};

export const daysBetween = (a: string, b: string) =>
  Math.round((parseYmd(b).getTime() - parseYmd(a).getTime()) / 86_400_000);

/** Open-Meteo dự báo được hôm nay và 15 ngày tiếp theo. */
export const withinForecast = (s: string) => {
  const n = daysBetween(ymd(new Date()), s);
  return n >= 0 && n <= 15;
};

const WEEKDAYS = ['CN', 'T2', 'T3', 'T4', 'T5', 'T6', 'T7'];

export const viDate = (s?: string) => {
  if (!s) return '';
  const d = parseYmd(s);
  return `${d.getDate()}/${d.getMonth() + 1}`;
};

export const viDateLong = (s?: string) => {
  if (!s) return '';
  const d = parseYmd(s);
  return `${WEEKDAYS[d.getDay()]}, ${d.getDate()}/${d.getMonth() + 1}/${d.getFullYear()}`;
};

/** "05:59:00" hoặc "2026-12-20T05:59" -> "05:59" */
export const hm = (s?: string) => {
  if (!s) return '';
  const t = s.includes('T') ? s.split('T')[1] : s;
  return t.slice(0, 5);
};

/** Chỉ mở link https từ dữ liệu bên ngoài. */
export const safeUrl = (u?: string) => (u && u.startsWith('https://') ? u : undefined);

/** Chỉ mở link ngoài http:// hoặc https:// hợp lệ (dùng cho ticketUrl). */
export const safeExternalUrl = (u?: string) => {
  if (!u) return undefined;
  try {
    const parsed = new URL(u.trim());
    if (parsed.protocol === 'http:' || parsed.protocol === 'https:') return parsed.toString();
  } catch {
    /* bỏ qua */
  }
  return undefined;
};

/** Định dạng timestamp (ms) sang HH:mm theo giờ máy. */
export const formatTimeHm = (ts?: number) => {
  if (!ts) return '';
  const d = new Date(ts);
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
};

const SLOT_ORDER: Record<Slot, number> = { MORNING: 1, NOON: 2, AFTERNOON: 3, EVENING: 4 };

/**
 * Tạo URL Google Maps Directions ghép tọa độ (lat, lon) các điểm CONFIRMED/DONE trong ngày theo thứ tự buổi.
 * Trả undefined nếu không có điểm nào có tọa độ.
 */
export const dayRouteUrl = (items: TripItemView[]): string | undefined => {
  const stops = items
    .filter((i) => {
      const st = i.status ?? 'CONFIRMED';
      return (st === 'CONFIRMED' || st === 'DONE') && i.lat != null && i.lon != null;
    })
    .sort((a, b) => (a.slot ? SLOT_ORDER[a.slot] : 0) - (b.slot ? SLOT_ORDER[b.slot] : 0));
  if (stops.length === 0) return undefined;
  if (stops.length === 1) {
    return `https://www.google.com/maps/dir/?api=1&destination=${stops[0].lat},${stops[0].lon}&travelmode=driving`;
  }
  const first = stops[0];
  const last = stops[stops.length - 1];
  const middle = stops.slice(1, -1).slice(0, 9);
  const wp = middle.length ? `&waypoints=${encodeURIComponent(middle.map((p) => `${p.lat},${p.lon}`).join('|'))}` : '';
  return `https://www.google.com/maps/dir/?api=1&origin=${first.lat},${first.lon}&destination=${last.lat},${last.lon}${wp}&travelmode=driving`;
};

/** Tìm địa điểm theo tên quanh đúng tọa độ trên Google Maps, để mở được trang có ảnh và điểm đánh giá. */
export const reviewsUrl = (name: string, lat?: number, lon?: number) =>
  lat != null && lon != null
    ? `https://www.google.com/maps/search/${encodeURIComponent(name)}/@${lat},${lon},17z`
    : `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(name)}`;

export const mapsUrl = (name: string, lat?: number, lon?: number) =>
  lat != null && lon != null
    ? `https://www.google.com/maps/search/?api=1&query=${lat},${lon}`
    : `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(name)}`;
