import { Cloud, CloudOff, CloudRain, CloudSun, Droplets, History, Sun, Sunrise, Sunset } from 'lucide-react';
import { hm, viDateLong, withinForecast } from '@/lib/format';
import { cn } from '@/lib/utils';
import type { GoldenHour, WeatherDay } from '@/types/api';

/** "T5, 14/1/2027" -> "T5, 14/1" cho thẻ thời tiết */
const shortDay = (d: string) => viDateLong(d).replace(/\/\d{4}$/, '');

function isAvailable(w?: WeatherDay): w is WeatherDay {
  return !!w && w.dataSource !== 'UNAVAILABLE';
}

function isRainyDay(w?: WeatherDay) {
  if (!isAvailable(w)) return false;
  return (w.rainChance ?? 0) >= 50 || (w.weatherCode >= 51 && w.weatherCode <= 99);
}

function WeatherIcon({ w }: { w: WeatherDay }) {
  const c = w.weatherCode;
  if (isRainyDay(w)) return <CloudRain className="size-5 shrink-0 text-sky-400 sm:size-6" aria-hidden />;
  if (c === 0) return <Sun className="size-5 shrink-0 text-amber-400 sm:size-6" aria-hidden />;
  if (c <= 2) return <CloudSun className="size-5 shrink-0 text-amber-400 sm:size-6" aria-hidden />;
  return <Cloud className="size-5 shrink-0 text-slate-400 sm:size-6" aria-hidden />;
}

export function WeatherStrip({ weather, golden = [] }: { weather: WeatherDay[]; golden?: GoldenHour[] }) {
  const days = golden.length ? golden.map((g) => g.date) : weather.map((w) => w.date);
  if (!days.length) return null;

  const historicalDays = weather.filter((w) => w.dataSource === 'HISTORICAL_AVG');
  const hasHistorical = historicalDays.length > 0;
  const historicalYears = historicalDays.find((w) => w.historicalYears)?.historicalYears ?? 3;

  return (
    <div className="grid w-full min-w-0 gap-3">
      <section
        aria-label="Thời tiết theo ngày"
        className="grid w-full min-w-0 grid-cols-2 gap-3 md:grid-cols-4"
      >
        {days.map((d) => {
          const w = weather.find((x) => x.date === d);
          const available = isAvailable(w);
          const historical = available && w.dataSource === 'HISTORICAL_AVG';
          const g = golden.find((x) => x.date === d);
          const sunrise = g?.morningStart ?? w?.sunrise;
          const sunset = g?.eveningEnd ?? w?.sunset;
          const rainy = isRainyDay(w);
          return (
            <article
              key={d}
              className={cn(
                'flex min-w-0 flex-col gap-2 overflow-hidden rounded-2xl border p-3.5 text-sm shadow-sm transition-all duration-200 sm:p-4',
                !available
                  ? 'border-white/10 bg-muted/60'
                  : rainy
                    ? 'border-sky-400/25 bg-sky-500/10'
                    : historical
                      ? 'border-indigo-400/25 bg-card'
                      : 'border-white/10 bg-card',
              )}
            >
              <div className="flex items-start justify-between gap-2">
                <div className="min-w-0">
                  <p className="truncate text-sm font-semibold tabular-nums sm:text-title-md">{shortDay(d)}</p>
                  <div className="mt-1 flex flex-wrap gap-1">
                    {historical && (
                      <span className="inline-flex items-center gap-1 rounded-full border border-indigo-400/30 bg-indigo-500/15 px-2 py-0.5 text-[11px] font-semibold text-indigo-200">
                        <History className="size-3 shrink-0" aria-hidden /> Tham khảo {w.historicalYears ?? 3} năm
                      </span>
                    )}
                    {rainy && (
                      <span className="inline-flex items-center gap-1 rounded-full border border-sky-400/25 bg-sky-500/15 px-2 py-0.5 text-[11px] font-semibold text-sky-300">
                        <Droplets className="size-3 shrink-0" aria-hidden /> Có thể mưa
                      </span>
                    )}
                  </div>
                </div>
                {available ? (
                  <WeatherIcon w={w} />
                ) : (
                  <CloudOff className="size-5 shrink-0 text-muted-foreground sm:size-6" aria-hidden />
                )}
              </div>
              {available ? (
                <div className="grid gap-0.5">
                  <p className="font-display text-base font-bold tabular-nums sm:text-lg">
                    {w.tempMin != null && w.tempMax != null
                      ? `${Math.round(w.tempMin)}–${Math.round(w.tempMax)}°C`
                      : w.description}
                  </p>
                  <p className="break-words text-xs text-slate-400 tabular-nums">
                    {w.tempMin != null && w.tempMax != null && w.description}
                    {w.rainChance != null && ` · Mưa ${w.rainChance}%`}
                  </p>
                </div>
              ) : (
                <div className="grid gap-0.5">
                  <p className="text-sm font-semibold">Chưa có dự báo</p>
                  <p className="text-xs text-slate-400">
                    {withinForecast(d) ? 'Tạm thời chưa lấy được, thử lại sau' : 'Dự báo chỉ có cho 16 ngày tới'}
                  </p>
                </div>
              )}
              {sunrise && sunset && (
                <p
                  className="mt-auto flex flex-wrap items-center justify-between gap-1.5 rounded-xl border border-amber-400/20 bg-amber-500/15 px-2.5 py-1.5 text-xs font-semibold text-amber-300 tabular-nums"
                  title="Giờ bình minh / hoàng hôn (Golden Hour)"
                >
                  <span className="inline-flex items-center gap-1">
                    <Sunrise className="size-3.5 shrink-0 text-amber-300" aria-hidden />
                    {hm(sunrise)}
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <Sunset className="size-3.5 shrink-0 text-orange-300" aria-hidden />
                    {hm(sunset)}
                  </span>
                </p>
              )}
            </article>
          );
        })}
      </section>

      {hasHistorical && (
        <div
          role="note"
          className="flex items-start gap-2.5 rounded-2xl border border-indigo-400/25 bg-slate-900/80 px-4 py-3 text-xs leading-relaxed text-slate-200 sm:text-sm"
        >
          <History className="mt-0.5 size-4 shrink-0 text-indigo-300" aria-hidden />
          <p>
            Chuyến đi còn xa hơn 16 ngày — dữ liệu trên là thời tiết trung bình cùng kỳ {historicalYears} năm gần nhất
            từ Open-Meteo để nhóm chuẩn bị trang phục.
          </p>
        </div>
      )}
    </div>
  );
}
