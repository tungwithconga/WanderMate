import { useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';
import { z } from 'zod';
import type { BudgetLevel, SuggestRequest, TravelStyle } from '@/types/api';
import { addDays, daysBetween, ymd } from '@/lib/format';

export const STYLES: TravelStyle[] = ['NGHI_DUONG', 'KHAM_PHA', 'AM_THUC', 'SAN_MAY'];
export const BUDGETS: BudgetLevel[] = ['TIET_KIEM', 'TRUNG_BINH', 'CAO_CAP'];

export const searchSchema = z
  .object({
    q: z.string().trim().min(1, 'Hãy nhập điểm đến').max(100, 'Tối đa 100 ký tự'),
    checkIn: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'Hãy chọn ngày nhận phòng'),
    checkOut: z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'Hãy chọn ngày trả phòng'),
    people: z.coerce.number().int().min(1, 'Ít nhất 1 người').max(30, 'Tối đa 30 người'),
    budgetLevel: z.enum(['TIET_KIEM', 'TRUNG_BINH', 'CAO_CAP']),
    styles: z.array(z.enum(['NGHI_DUONG', 'KHAM_PHA', 'AM_THUC', 'SAN_MAY'])),
  })
  .refine((v) => v.checkIn >= ymd(new Date()), { message: 'Ngày nhận phòng không được ở quá khứ', path: ['checkIn'] })
  .refine((v) => {
    const n = daysBetween(v.checkIn, v.checkOut);
    return n >= 1 && n <= 14;
  }, { message: 'Trả phòng sau nhận phòng, tối đa 14 đêm', path: ['checkOut'] });

export type SearchForm = z.infer<typeof searchSchema>;

export function defaultSearch(): SearchForm {
  const inDate = addDays(ymd(new Date()), 14);
  return { q: '', checkIn: inDate, checkOut: addDays(inDate, 3), people: 4, budgetLevel: 'TRUNG_BINH', styles: ['AM_THUC'] };
}

/** Tiêu chí nằm trên query string để copy link là mở lại đúng kết quả. */
export function toParams(f: SearchForm) {
  const p = new URLSearchParams({ q: f.q.trim(), in: f.checkIn, out: f.checkOut, n: String(f.people), b: f.budgetLevel });
  if (f.styles.length) p.set('s', f.styles.join(','));
  return p;
}

export function fromParams(p: URLSearchParams): SearchForm | null {
  const parsed = searchSchema.safeParse({
    q: p.get('q') ?? '',
    checkIn: p.get('in') ?? '',
    checkOut: p.get('out') ?? '',
    people: p.get('n') ?? '',
    budgetLevel: p.get('b') ?? 'TRUNG_BINH',
    styles: (p.get('s') ?? '').split(',').filter((s): s is TravelStyle => (STYLES as string[]).includes(s)),
  });
  return parsed.success ? parsed.data : null;
}

export function useSearchCriteria() {
  const [params] = useSearchParams();
  return useMemo(() => {
    const form = fromParams(params);
    const request: SuggestRequest | null = form
      ? { checkIn: form.checkIn, checkOut: form.checkOut, people: form.people, budgetLevel: form.budgetLevel, styles: form.styles }
      : null;
    return { form, request, params };
  }, [params]);
}
