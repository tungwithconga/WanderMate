import { Cloud, CloudOff, CloudRain, CloudSun, Droplets, Sun, Sunrise, Sunset } from 'lucide-react';
import { hm, viDateLong } from '@/lib/format';
import { cn } from '@/lib/utils';
import type { GoldenHour, WeatherDay } from '@/types/api';

/** "T5, 14/1/2027" -> "T5, 14/1" cho thẻ thời tiết */
const shortDay = (d: string) => viDateLong(d).replace(/\/\d{4}$/, '');

function isRainyDay(w?: WeatherDay) {
  if (!w) return false;
  return (w.rainChance ?? 0) >= 50 || (w.weatherCode >= 51 && w.weatherCode <= 99);
}

function WeatherIcon({ w }: { w: WeatherDay }) {
  const c = w.weatherCode;
  if (isRainyDay(w)) return <CloudRain className="size-6 text-sky-600 dark:text-sky-400" aria-hidden />;
  if (c === 0) return <Sun className="size-6 text-amber-500" aria-hidden />;
  if (c <= 2) return <CloudSun className="size-6 text-amber-500" aria-hidden />;
  return <Cloud className="size-6 text-stone-500 dark:text-stone-400" aria-hidden />;
}

export function WeatherStrip({ weather, golden }: { weather: WeatherDay[]; golden: GoldenHour[] }) {
  const days = golden.length ? golden.map((g) => g.date) : weather.map((w) => w.date);
  if (!days.length) return null;
  return (
    <section
      aria-label="Thời tiết theo ngày"
      className="grid snap-x snap-mandatory auto-cols-[minmax(12rem,1fr)] grid-flow-col gap-3 overflow-x-auto pb-1.5 [scrollbar-width:thin] md:gap-4"
    >
      {days.map((d) => {
        const w = weather.find((x) => x.date === d);
        const g = golden.find((x) => x.date === d);
        const rainy = isRainyDay(w);
        return (
          <article
            key={d}
            className={cn(
              'flex snap-start flex-col gap-2 rounded-2xl border p-4 text-sm shadow-sm transition-all duration-200',
              !w
                ? 'border-black/[0.06] bg-muted/60 dark:border-white/[0.08]'
                : rainy
                  ? 'border-sky-200 bg-sky-50/45 dark:border-sky-900 dark:bg-sky-950/35'
                  : 'border-black/[0.07] bg-card dark:border-white/[0.09]',
            )}
          >
            <div className="flex items-start justify-between gap-2">
              <div>
                <p className="text-title-md tabular-nums">{shortDay(d)}</p>
                {rainy && (
                  <span className="mt-0.5 inline-flex items-center gap-1 rounded-full bg-sky-100 px-2 py-0.5 text-[11px] font-semibold text-sky-800 dark:bg-sky-900/70 dark:text-sky-200">
                    <Droplets className="size-3" aria-hidden /> Có thể mưa
                  </span>
                )}
              </div>
              {w ? <WeatherIcon w={w} /> : <CloudOff className="size-6 text-muted-foreground" aria-hidden />}
            </div>
            {w ? (
              <div className="grid gap-0.5">
                <p className="font-display text-lg font-bold tabular-nums">
                  {w.tempMin != null && w.tempMax != null ? `${Math.round(w.tempMin)}–${Math.round(w.tempMax)}°C` : w.description}
                </p>
                <p className="text-xs text-muted-foreground tabular-nums">
                  {w.tempMin != null && w.tempMax != null && w.description}
                  {w.rainChance != null && ` · Mưa ${w.rainChance}%`}
                </p>
              </div>
            ) : (
              <div className="grid gap-0.5">
                <p className="text-sm font-semibold">Chưa có dự báo</p>
                <p className="text-xs text-muted-foreground">Dự báo chỉ có cho 16 ngày tới</p>
              </div>
            )}
            {g && (
              <p
                className="mt-auto flex items-center justify-between gap-2 rounded-xl bg-amber-50/90 px-2.5 py-1.5 text-xs font-semibold text-amber-900 ring-1 ring-inset ring-amber-500/20 tabular-nums dark:bg-amber-950/50 dark:text-amber-200"
                title="Khung giờ ảnh đẹp (Golden Hour)"
              >
                <span className="inline-flex items-center gap-1">
                  <Sunrise className="size-3.5 text-amber-600 dark:text-amber-400" aria-hidden />
                  {hm(g.morningStart)}
                </span>
                <span className="inline-flex items-center gap-1">
                  <Sunset className="size-3.5 text-orange-600 dark:text-orange-400" aria-hidden />
                  {hm(g.eveningEnd)}
                </span>
              </p>
            )}
          </article>
        );
      })}
    </section>
  );
}
