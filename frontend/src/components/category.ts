import { BedDouble, Camera, Car, Coffee, PenLine, UtensilsCrossed, type LucideIcon } from 'lucide-react';
import type { ItemType, PlaceCategory } from '@/types/api';

/** Bảng màu trong suốt hài hòa dark theme cho 5 nhóm địa điểm (thay cho ảnh địa điểm OSM). */
export const CAT_TILE: Record<PlaceCategory, { tile: string; solid: string; icon: LucideIcon; dot: string }> = {
  STAY: {
    tile: 'bg-indigo-500/15 text-indigo-300 ring-1 ring-inset ring-indigo-400/25',
    solid: 'bg-indigo-600 text-white',
    icon: BedDouble,
    dot: '#6366F1',
  },
  FOOD: {
    tile: 'bg-orange-500/15 text-orange-300 ring-1 ring-inset ring-orange-400/25',
    solid: 'bg-orange-600 text-white',
    icon: UtensilsCrossed,
    dot: '#F97316',
  },
  CAFE: {
    tile: 'bg-amber-500/15 text-amber-300 ring-1 ring-inset ring-amber-400/25',
    solid: 'bg-amber-600 text-white',
    icon: Coffee,
    dot: '#F59E0B',
  },
  SPOT: {
    tile: 'bg-emerald-500/15 text-emerald-300 ring-1 ring-inset ring-emerald-400/25',
    solid: 'bg-emerald-700 text-white',
    icon: Camera,
    dot: '#10B981',
  },
  SERVICE: {
    tile: 'bg-teal-500/15 text-teal-300 ring-1 ring-inset ring-teal-400/25',
    solid: 'bg-teal-700 text-white',
    icon: Car,
    dot: '#14B8A6',
  },
};

/** Cùng bảng màu cho mục trong chuyến đi; mục tự nhập dùng xám tối trong suốt. */
export function itemTile(t: ItemType) {
  return t === 'CUSTOM'
    ? {
        tile: 'bg-white/10 text-slate-300 ring-1 ring-inset ring-white/15',
        solid: 'bg-slate-600 text-white',
        icon: PenLine,
        dot: '#94A3B8',
      }
    : CAT_TILE[t];
}
