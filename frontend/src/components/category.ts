import { BedDouble, Camera, Car, Coffee, PenLine, UtensilsCrossed, type LucideIcon } from 'lucide-react';
import type { ItemType, PlaceCategory } from '@/types/api';

/** Bảng màu pastel mềm + chữ đậm cho 5 nhóm địa điểm (thay cho ảnh địa điểm OSM). */
export const CAT_TILE: Record<PlaceCategory, { tile: string; solid: string; icon: LucideIcon; dot: string }> = {
  STAY: {
    tile: 'bg-indigo-50/90 text-indigo-700 ring-1 ring-inset ring-indigo-600/10 dark:bg-indigo-950/60 dark:text-indigo-300 dark:ring-indigo-400/20',
    solid: 'bg-indigo-600 text-white',
    icon: BedDouble,
    dot: '#4F46E5',
  },
  FOOD: {
    tile: 'bg-orange-50/90 text-orange-700 ring-1 ring-inset ring-orange-600/10 dark:bg-orange-950/60 dark:text-orange-300 dark:ring-orange-400/20',
    solid: 'bg-orange-600 text-white',
    icon: UtensilsCrossed,
    dot: '#EA580C',
  },
  CAFE: {
    tile: 'bg-amber-50/90 text-amber-800 ring-1 ring-inset ring-amber-600/15 dark:bg-amber-950/60 dark:text-amber-300 dark:ring-amber-400/20',
    solid: 'bg-amber-600 text-white',
    icon: Coffee,
    dot: '#B45309',
  },
  SPOT: {
    tile: 'bg-emerald-50/90 text-emerald-700 ring-1 ring-inset ring-emerald-700/10 dark:bg-emerald-950/60 dark:text-emerald-300 dark:ring-emerald-400/20',
    solid: 'bg-emerald-700 text-white',
    icon: Camera,
    dot: '#047857',
  },
  SERVICE: {
    tile: 'bg-teal-50/90 text-teal-700 ring-1 ring-inset ring-teal-700/10 dark:bg-teal-950/60 dark:text-teal-300 dark:ring-teal-400/20',
    solid: 'bg-teal-700 text-white',
    icon: Car,
    dot: '#0F766E',
  },
};

/** Cùng bảng màu cho mục trong chuyến đi; mục tự nhập dùng xám đá ấm. */
export function itemTile(t: ItemType) {
  return t === 'CUSTOM'
    ? {
        tile: 'bg-stone-100 text-stone-600 ring-1 ring-inset ring-stone-500/10 dark:bg-stone-800 dark:text-stone-300',
        solid: 'bg-stone-600 text-white',
        icon: PenLine,
        dot: '#57534E',
      }
    : CAT_TILE[t];
}
