import { useEffect } from 'react';
import { useForm, Controller } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import {
  AlertCircle,
  Banknote,
  Check,
  Cloud,
  Compass,
  Gem,
  MapPin,
  Minus,
  Palmtree,
  Plus,
  Search,
  UtensilsCrossed,
  Wallet,
  Zap,
} from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input, Label } from '@/components/ui/input';
import { BUDGETS, STYLES, searchSchema, type SearchForm as SearchValues } from '@/hooks/useSearchCriteria';
import { BUDGET_LABEL, STYLE_LABEL } from '@/lib/labels';
import { addDays, daysBetween, ymd } from '@/lib/format';
import { cn } from '@/lib/utils';
import type { BudgetLevel, TravelStyle } from '@/types/api';

function FieldError({ msg }: { msg?: string }) {
  if (!msg) return null;
  return (
    <p className="flex items-center gap-1 text-xs font-medium text-destructive">
      <AlertCircle className="size-3.5 shrink-0" aria-hidden />
      {msg}
    </p>
  );
}

const POPULAR_CHIPS = ['Đà Lạt', 'Đà Nẵng', 'Phú Quốc', 'Sa Pa', 'Hội An', 'Ninh Bình'] as const;

const STYLE_ICON: Record<TravelStyle, typeof MapPin> = {
  NGHI_DUONG: Palmtree,
  KHAM_PHA: Compass,
  AM_THUC: UtensilsCrossed,
  SAN_MAY: Cloud,
};

const BUDGET_META: Record<BudgetLevel, { Icon: typeof Wallet; hint: string }> = {
  TIET_KIEM: { Icon: Banknote, hint: 'Gọn nhẹ' },
  TRUNG_BINH: { Icon: Wallet, hint: 'Cân bằng' },
  CAO_CAP: { Icon: Gem, hint: 'Thoải mái' },
};

/**
 * Form tìm kiếm phong cách Modern Travel Editorial. Logic giữ nguyên 100%: cùng schema zod, cùng giá trị trả về.
 */
export function SearchForm({
  initial,
  onSubmit,
  prefill,
}: {
  initial: SearchValues;
  onSubmit: (v: SearchValues) => void;
  prefill?: { q?: string; styles?: TravelStyle[]; budget?: BudgetLevel; n: number };
}) {
  const {
    register,
    handleSubmit,
    control,
    setValue,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<SearchValues>({ resolver: zodResolver(searchSchema), defaultValues: initial });

  const qVal = watch('q');
  const checkIn = watch('checkIn');
  const checkOut = watch('checkOut');
  const nights = checkIn && checkOut ? daysBetween(checkIn, checkOut) : 0;

  useEffect(() => {
    if (!prefill) return;
    if (prefill.q) setValue('q', prefill.q, { shouldValidate: true });
    if (prefill.styles) setValue('styles', prefill.styles);
    if (prefill.budget) setValue('budgetLevel', prefill.budget);
  }, [prefill, setValue]);

  return (
    <form
      onSubmit={handleSubmit(onSubmit)}
      noValidate
      className="grid gap-5 rounded-2xl border border-black/[0.07] bg-card p-5 text-card-foreground shadow-lg sm:p-7 dark:border-white/[0.1]"
    >
      <div className="flex items-center justify-between gap-3 border-b border-black/[0.06] pb-4 dark:border-white/[0.08]">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-primary">Bước 1 · Chọn hành trình</p>
          <h2 className="mt-0.5 text-headline-md">Lên kèo đi chơi cùng hội bạn</h2>
        </div>
        <Badge variant="soft" className="shrink-0">
          <Zap className="size-3" aria-hidden /> Miễn phí
        </Badge>
      </div>

      <div className="grid gap-2">
        <Label htmlFor="q">Điểm đến</Label>
        <div className="relative">
          <MapPin className="pointer-events-none absolute left-3.5 top-1/2 size-4 -translate-y-1/2 text-primary" aria-hidden />
          <Input
            id="q"
            className="pl-10"
            placeholder="Nhập thành phố hoặc địa danh…"
            autoComplete="off"
            aria-invalid={!!errors.q}
            {...register('q')}
          />
        </div>
        <div className="flex flex-wrap gap-1.5 pt-0.5" aria-label="Điểm đến phổ biến">
          {POPULAR_CHIPS.map((city) => {
            const active = qVal?.trim().toLowerCase() === city.toLowerCase();
            return (
              <button
                key={city}
                type="button"
                onClick={() => setValue('q', city, { shouldValidate: true })}
                className={cn(
                  'inline-flex min-h-8 items-center rounded-full border px-3 text-xs font-semibold transition-all duration-200 active:scale-[0.97] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
                  active
                    ? 'border-primary bg-secondary text-secondary-foreground'
                    : 'border-black/[0.07] bg-muted/50 text-muted-foreground hover:bg-muted hover:text-foreground dark:border-white/[0.09]',
                )}
              >
                {city}
              </button>
            );
          })}
        </div>
        <FieldError msg={errors.q?.message} />
      </div>

      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
        <div className="grid content-start gap-1.5">
          <Label htmlFor="checkIn">Ngày nhận phòng</Label>
          <Input
            id="checkIn"
            type="date"
            className="tabular-nums"
            min={ymd(new Date())}
            aria-invalid={!!errors.checkIn}
            {...register('checkIn', {
              onChange: (e) => {
                const v = e.target.value as string;
                if (v && (!checkOut || checkOut <= v)) setValue('checkOut', addDays(v, 2), { shouldValidate: true });
              },
            })}
          />
          <FieldError msg={errors.checkIn?.message} />
        </div>
        <div className="grid content-start gap-1.5">
          <Label htmlFor="checkOut">
            Ngày trả phòng{' '}
            {nights > 0 && (
              <span className="ml-1 inline-flex items-center rounded-full bg-secondary px-2 py-0.5 text-xs font-semibold text-secondary-foreground tabular-nums">
                {nights} đêm
              </span>
            )}
          </Label>
          <Input
            id="checkOut"
            type="date"
            className="tabular-nums aria-[invalid=true]:border-destructive"
            min={checkIn ? addDays(checkIn, 1) : undefined}
            aria-invalid={!!errors.checkOut}
            {...register('checkOut')}
          />
          <FieldError msg={errors.checkOut?.message} />
        </div>
      </div>

      <div className="grid content-start gap-1.5">
        <div className="flex items-baseline justify-between gap-2">
          <Label htmlFor="people">Số lượng thành viên</Label>
          <span className="text-xs text-muted-foreground tabular-nums">1–30 người</span>
        </div>
        <Controller
          control={control}
          name="people"
          render={({ field }) => {
            const n = Number(field.value) || 1;
            const set = (v: number) => field.onChange(Math.max(1, Math.min(30, v)));
            return (
              <div
                role="group"
                aria-label="Số người"
                className="flex min-h-11 items-center justify-between rounded-xl border border-black/[0.1] bg-card px-1.5 dark:border-white/[0.14]"
              >
                <button
                  type="button"
                  aria-label="Giảm số người"
                  disabled={n <= 1}
                  onClick={() => set(n - 1)}
                  className="inline-flex size-9 items-center justify-center rounded-lg text-muted-foreground transition-all hover:bg-muted active:scale-95 disabled:pointer-events-none disabled:opacity-40"
                >
                  <Minus className="size-4" />
                </button>
                <div className="flex items-baseline gap-1">
                  <input
                    id="people"
                    type="number"
                    inputMode="numeric"
                    min={1}
                    max={30}
                    value={n}
                    onChange={(e) => set(Number(e.target.value) || 1)}
                    onBlur={field.onBlur}
                    className="w-12 bg-transparent text-center text-base font-bold tabular-nums focus:outline-none"
                  />
                  <span className="text-sm text-muted-foreground">người</span>
                </div>
                <button
                  type="button"
                  aria-label="Tăng số người"
                  disabled={n >= 30}
                  onClick={() => set(n + 1)}
                  className="inline-flex size-9 items-center justify-center rounded-lg text-muted-foreground transition-all hover:bg-muted active:scale-95 disabled:pointer-events-none disabled:opacity-40"
                >
                  <Plus className="size-4" />
                </button>
              </div>
            );
          }}
        />
        <FieldError msg={errors.people?.message} />
      </div>

      <fieldset className="grid gap-2">
        <legend className="text-sm font-semibold">Mức ngân sách</legend>
        <Controller
          control={control}
          name="budgetLevel"
          render={({ field }) => (
            <div role="radiogroup" aria-label="Ngân sách" className="grid grid-cols-3 gap-2">
              {BUDGETS.map((b) => {
                const selected = field.value === b;
                const { Icon, hint } = BUDGET_META[b];
                return (
                  <button
                    key={b}
                    type="button"
                    role="radio"
                    aria-checked={selected}
                    onClick={() => field.onChange(b)}
                    className={cn(
                      'flex flex-col items-start gap-1 rounded-xl border p-2.5 text-left transition-all duration-200 active:scale-[0.98] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring sm:p-3',
                      selected
                        ? 'border-primary bg-secondary/90 text-secondary-foreground ring-1 ring-primary/20'
                        : 'border-black/[0.08] bg-card text-foreground hover:bg-muted/60 dark:border-white/[0.1]',
                    )}
                  >
                    <span className="flex w-full items-center justify-between gap-1">
                      <Icon className={cn('size-4', selected ? 'text-primary' : 'text-muted-foreground')} aria-hidden />
                      {selected && <Check className="size-3.5 text-primary" aria-hidden />}
                    </span>
                    <span className="text-xs font-semibold leading-tight sm:text-sm">{BUDGET_LABEL[b]}</span>
                    <span className="text-[11px] text-muted-foreground">{hint}</span>
                  </button>
                );
              })}
            </div>
          )}
        />
      </fieldset>

      <fieldset className="grid gap-2">
        <legend className="text-sm font-semibold">Phong cách du lịch</legend>
        <Controller
          control={control}
          name="styles"
          render={({ field }) => (
            <div className="grid grid-cols-2 gap-2">
              {STYLES.map((s) => {
                const on = field.value.includes(s);
                const Icon = STYLE_ICON[s];
                return (
                  <button
                    key={s}
                    type="button"
                    aria-pressed={on}
                    onClick={() => field.onChange(on ? field.value.filter((x) => x !== s) : [...field.value, s])}
                    className={cn(
                      'inline-flex min-h-11 items-center justify-between gap-2 rounded-xl border px-3.5 text-sm font-semibold transition-all duration-200 active:scale-[0.98] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
                      on
                        ? 'border-primary bg-primary text-primary-foreground shadow-sm'
                        : 'border-black/[0.08] bg-card text-foreground hover:bg-muted/60 dark:border-white/[0.1]',
                    )}
                  >
                    <span className="inline-flex items-center gap-2">
                      <Icon className="size-4 shrink-0" aria-hidden /> {STYLE_LABEL[s]}
                    </span>
                    {on && <Check className="size-4 shrink-0" aria-hidden />}
                  </button>
                );
              })}
            </div>
          )}
        />
      </fieldset>

      <Button type="submit" variant="accent" size="lg" className="w-full" disabled={isSubmitting}>
        <Search /> Khám phá gợi ý ngay
      </Button>
    </form>
  );
}
