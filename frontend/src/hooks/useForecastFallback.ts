import { useMemo } from 'react';
import { useQuery } from '@tanstack/react-query';
import { withinForecast } from '@/lib/format';
import { fetchForecast } from '@/services/openMeteo';
import type { WeatherDay } from '@/types/api';

const hasData = (w?: WeatherDay) => !!w && w.dataSource !== 'UNAVAILABLE';

/**
 * Backend trên Render có thể không gọi được Open-Meteo (địa chỉ mạng dùng chung với nhiều app khác).
 * Ngày nào trong tầm dự báo mà backend không có dữ liệu thì trình duyệt tự lấy bù.
 */
export function useForecastFallback(
  weather: WeatherDay[] | undefined,
  dates: string[],
  at: { lat?: number; lon?: number } | undefined,
) {
  const missing = weather
    ? dates.filter((d) => withinForecast(d) && !hasData(weather.find((w) => w.date === d)))
    : [];
  const from = missing[0];
  const to = missing[missing.length - 1];
  const lat = at?.lat;
  const lon = at?.lon;

  const q = useQuery({
    queryKey: ['open-meteo', lat?.toFixed(2), lon?.toFixed(2), from, to],
    queryFn: () => fetchForecast(lat!, lon!, from, to),
    enabled: !!from && lat != null && lon != null,
    staleTime: 60 * 60_000,
    retry: 1,
  });

  const merged = useMemo(() => {
    if (!weather || !q.data?.length) return weather;
    const byDate = new Map(weather.map((w) => [w.date, w]));
    for (const w of q.data) if (!hasData(byDate.get(w.date))) byDate.set(w.date, w);
    return [...byDate.values()].sort((a, b) => a.date.localeCompare(b.date));
  }, [weather, q.data]);

  const complete = !!merged && dates.every((d) => hasData(merged.find((w) => w.date === d)));
  return { weather: merged, complete };
}
