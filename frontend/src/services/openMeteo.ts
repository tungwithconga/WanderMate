import type { WeatherDay } from '@/types/api';

/** Mô tả giống WeatherCodes.java của backend. */
const describe = (c: number) => {
  if (c === 0) return 'Trời quang';
  if (c <= 2) return 'Ít mây';
  if (c === 3) return 'Nhiều mây';
  if (c === 45 || c === 48) return 'Sương mù';
  if (c >= 51 && c <= 57) return 'Mưa phùn';
  if (c >= 61 && c <= 67) return 'Mưa';
  if (c >= 71 && c <= 77) return 'Tuyết';
  if (c >= 80 && c <= 82) return 'Mưa rào';
  if (c >= 85 && c <= 86) return 'Mưa tuyết';
  if (c >= 95) return 'Dông';
  return 'Không rõ';
};

interface ForecastResponse {
  daily?: {
    time?: string[];
    weather_code?: (number | null)[];
    temperature_2m_max?: (number | null)[];
    temperature_2m_min?: (number | null)[];
    precipitation_probability_max?: (number | null)[];
    sunrise?: string[];
    sunset?: string[];
  };
}

/** Gọi thẳng Open-Meteo từ trình duyệt (không cần key). Tọa độ làm tròn 2 chữ số, chỉ gửi tọa độ và ngày. */
export async function fetchForecast(lat: number, lon: number, from: string, to: string): Promise<WeatherDay[]> {
  const q = new URLSearchParams({
    latitude: lat.toFixed(2),
    longitude: lon.toFixed(2),
    daily: 'weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset',
    timezone: 'auto',
    start_date: from,
    end_date: to,
  });
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), 8_000);
  try {
    const res = await fetch(`https://api.open-meteo.com/v1/forecast?${q}`, { signal: ctrl.signal });
    if (!res.ok) throw new Error(`Open-Meteo HTTP ${res.status}`);
    const d = ((await res.json()) as ForecastResponse).daily;
    return (d?.time ?? []).flatMap((date, i): WeatherDay[] => {
      const code = d?.weather_code?.[i];
      if (code == null) return [];
      return [{
        date,
        weatherCode: code,
        description: describe(code),
        tempMin: d?.temperature_2m_min?.[i] ?? undefined,
        tempMax: d?.temperature_2m_max?.[i] ?? undefined,
        rainChance: d?.precipitation_probability_max?.[i] ?? undefined,
        sunrise: d?.sunrise?.[i],
        sunset: d?.sunset?.[i],
        dataSource: 'FORECAST',
      }];
    });
  } finally {
    clearTimeout(timer);
  }
}
