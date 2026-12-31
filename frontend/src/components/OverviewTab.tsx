import { BedDouble, BookmarkPlus, Camera, Car, Coffee, Lightbulb, Loader2, LogIn, LogOut, Moon, RefreshCw, Sparkles, Sun, Sunrise, Sunset, Wallet, Wand2 } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { ErrorState, Warnings, WEATHER_WARNING } from '@/components/States';
import { useTripCart } from '@/components/TripCart';
import { CATEGORY_TO_ITEM, SLOT_LABEL, SLOTS } from '@/lib/labels';
import { hm, mapsUrl, vnd, viDateLong } from '@/lib/format';
import type { AddItemRequest, ItineraryResponse, SuggestResponse } from '@/types/api';

export function itineraryToItems(r: ItineraryResponse): AddItemRequest[] {
  const out: AddItemRequest[] = [];
  for (const d of r.itinerary.days) {
    for (const s of d.slots) {
      for (const i of s.items) {
        if (!i.placeId || !i.placeName) continue;
        out.push({
          itemType: i.category ? CATEGORY_TO_ITEM[i.category] : 'CUSTOM',
          placeId: i.placeId,
          name: i.placeName,
          lat: i.lat,
          lon: i.lon,
          dayIndex: d.dayIndex,
          slot: s.slot,
          estCostVnd: i.estCostVnd,
          costBasis: i.costBasis ?? (i.category === 'FOOD' || i.category === 'CAFE' ? 'PER_PERSON' : 'PER_GROUP'),
          note: [i.tip, i.reason].filter(Boolean).join(' · ') || undefined,
        });
      }
    }
  }
  return out;
}

export function OverviewTab({
  data,
  itinerary,
  loading,
  error,
  onGenerate,
  weatherComplete,
}: {
  data: SuggestResponse;
  itinerary?: ItineraryResponse;
  loading: boolean;
  error?: string;
  onGenerate: (regenerate: boolean) => void;
  /** Trang đã có đủ dự báo nên không nhắc lại cảnh báo thời tiết của máy chủ. */
  weatherComplete?: boolean;
}) {
  const { applyItinerary } = useTripCart();
  const counts = [
    ['Chỗ ở', data.stays.length, BedDouble, 'bg-indigo-500/15 text-indigo-300 ring-1 ring-inset ring-indigo-400/25'],
    ['Quán ăn & cafe', Object.values(data.foods).reduce((n, l) => n + (l?.length ?? 0), 0), Coffee, 'bg-orange-500/15 text-orange-300 ring-1 ring-inset ring-orange-400/25'],
    ['Điểm check-in', data.spots.length, Camera, 'bg-emerald-500/15 text-emerald-300 ring-1 ring-inset ring-emerald-400/25'],
    ['Dịch vụ', data.services.length + data.serviceTips.length, Car, 'bg-teal-500/15 text-teal-300 ring-1 ring-inset ring-teal-400/25'],
  ] as const;

  return (
    <div className="grid min-w-0 gap-5">
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4 md:gap-4">
        {counts.map(([label, n, Icon, tone]) => (
          <Card key={label} className="flex min-w-0 items-center gap-3 p-3.5 sm:p-4">
            <span className={`inline-flex size-10 shrink-0 items-center justify-center rounded-xl sm:size-11 ${tone}`} aria-hidden><Icon className="size-5" /></span>
            <div className="min-w-0">
              <p className="font-display text-headline-md tabular-nums sm:text-headline-lg">{n}</p>
              <p className="truncate text-xs text-slate-400">{label}</p>
            </div>
          </Card>
        ))}
      </div>

      <section className="grid min-w-0 gap-5 overflow-hidden rounded-2xl border border-white/10 bg-card p-4 shadow-sm sm:p-6 md:p-7">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="grid gap-1">
            <div className="flex flex-wrap items-center gap-2">
              <h2 className="text-headline-md md:text-headline-lg">Lịch trình theo buổi</h2>
              {itinerary && (itinerary.aiGenerated
                ? <Badge variant="ai"><Sparkles className="size-3" /> AI gợi ý</Badge>
                : <Badge variant="outline">Theo quy tắc</Badge>)}
              {itinerary?.cached && <Badge variant="outline">Đã lưu đệm</Badge>}
            </div>
            {!itinerary && !loading && !error && (
              <p className="max-w-2xl text-sm text-muted-foreground">
                Các điểm check-in và quán ăn gần nhau sẽ được gom vào cùng một ngày, chia theo Sáng, Trưa, Chiều, Tối để đỡ phải đi xa.
              </p>
            )}
          </div>
          {itinerary ? (
            <Button variant="outline" onClick={() => onGenerate(true)} disabled={loading}><RefreshCw /> Tạo lại</Button>
          ) : (
            <Button size="lg" onClick={() => onGenerate(false)} disabled={loading}>
              {loading ? <Loader2 className="animate-spin" /> : <Wand2 />} Tạo lịch trình tự động
            </Button>
          )}
        </div>
        {loading && (
          <p role="status" className="flex items-center gap-2 text-sm text-muted-foreground">
            <Loader2 className="size-4 animate-spin" /> Đang xếp lịch trình, thường mất 10–40 giây…
          </p>
        )}
        {error && <ErrorState message={error} onRetry={() => onGenerate(false)} />}
        {itinerary && <ItineraryView r={itinerary} weatherComplete={weatherComplete} />}
        {itinerary && (
          <div className="flex justify-end">
            <Button variant="accent" size="lg" onClick={() => applyItinerary(itineraryToItems(itinerary), itinerary.itinerary)} disabled={loading}>
              <BookmarkPlus /> Lưu cả lịch trình vào chuyến đi
            </Button>
          </div>
        )}
      </section>
    </div>
  );
}

const TIMELINE_SLOT = {
  MORNING: { Icon: Sunrise, dot: 'bg-amber-500/15 text-amber-300 ring-amber-400/25' },
  NOON: { Icon: Sun, dot: 'bg-orange-500/15 text-orange-300 ring-orange-400/25' },
  AFTERNOON: { Icon: Sunset, dot: 'bg-rose-500/15 text-rose-300 ring-rose-400/25' },
  EVENING: { Icon: Moon, dot: 'bg-indigo-500/15 text-indigo-300 ring-indigo-400/25' },
} as const;

function ItineraryView({ r, weatherComplete }: { r: ItineraryResponse; weatherComplete?: boolean }) {
  const it = r.itinerary;
  const last = it.days.length;
  return (
    <div className="grid gap-5">
      {it.summary && <p className="max-w-3xl text-pretty leading-relaxed text-foreground/90">{it.summary}</p>}
      <Warnings items={weatherComplete ? r.warnings.filter((w) => !WEATHER_WARNING.test(w)) : r.warnings} />

      <div className="rounded-2xl border border-primary/15 bg-gradient-to-br from-secondary/70 via-background to-card p-4 sm:p-5">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <p className="flex items-center gap-2 text-title-md">
            <Wallet className="size-5 text-primary" /> Chi phí ước tính cả chuyến
          </p>
          <div className="text-right">
            <p className="font-display text-headline-lg text-primary tabular-nums">
              {vnd(r.costSummary.total)} <span className="text-xs font-normal text-muted-foreground">(tham khảo)</span>
            </p>
            <p className="text-sm font-semibold tabular-nums">≈ {vnd(r.costSummary.perPerson)} /người</p>
          </div>
        </div>
        <ul className="mt-4 grid gap-2.5 border-t border-white/10 pt-4 sm:grid-cols-2 lg:grid-cols-4">
          {r.costSummary.lines.map((l) => (
            <li key={l.key} className="rounded-xl border border-white/10 bg-card p-3 shadow-sm" title={l.note}>
              <p className="text-xs text-slate-400">{l.label}</p>
              <p className="mt-0.5 text-title-md tabular-nums">{vnd(l.amount)}</p>
            </li>
          ))}
        </ul>
        <p className="mt-3 text-xs text-slate-400">Tính cho {r.costSummary.people} người theo mức ngân sách đã chọn.</p>
      </div>

      <ol className="grid gap-4">
        {it.days.map((d) => (
          <li key={d.dayIndex} className="overflow-hidden rounded-2xl border border-white/10 bg-card shadow-sm">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-white/10 bg-muted/45 px-4 py-3.5 sm:px-5">
              <div className="flex items-center gap-3">
                <span className="inline-flex size-9 shrink-0 items-center justify-center rounded-xl bg-primary text-xs font-bold text-primary-foreground tabular-nums">
                  N{d.dayIndex}
                </span>
                <div>
                  <p className="text-title-md">Ngày {d.dayIndex} · {viDateLong(d.date).replace(/\/\d{4}$/, '')}</p>
                  {(d.title || d.weatherNote) && (
                    <p className="text-xs text-muted-foreground">{[d.title, d.weatherNote].filter(Boolean).join(' · ')}</p>
                  )}
                </div>
              </div>
              {d.dayIndex === 1 && <Badge><LogIn className="size-3" /> Nhận phòng buổi chiều</Badge>}
              {d.dayIndex === last && last > 1 && <Badge variant="soft"><LogOut className="size-3" /> Trả phòng trước trưa</Badge>}
            </div>

            {/* Timeline dọc 4 buổi */}
            <div className="relative p-4 sm:p-5">
              <div aria-hidden className="absolute bottom-7 left-[1.875rem] top-7 w-0.5 bg-white/10 sm:left-[2.125rem]" />
              <div className="grid gap-5">
                {SLOTS.map((slot) => {
                  const items = d.slots.find((s) => s.slot === slot)?.items ?? [];
                  const { Icon, dot } = TIMELINE_SLOT[slot];
                  const golden =
                    d.goldenHour &&
                    items.length > 0 &&
                    (slot === 'MORNING' ? (
                      <>
                        <Sunrise className="size-3" /> Giờ ảnh đẹp {hm(d.goldenHour.morningStart)}–{hm(d.goldenHour.morningEnd)}
                      </>
                    ) : slot === 'AFTERNOON' ? (
                      <>
                        <Sunset className="size-3" /> Giờ ảnh đẹp {hm(d.goldenHour.eveningStart)}–{hm(d.goldenHour.eveningEnd)}
                      </>
                    ) : null);
                  return (
                    <div key={slot} className="relative grid grid-cols-[1.75rem_minmax(0,1fr)] items-start gap-3">
                      <span
                        className={`relative z-10 mt-0.5 inline-flex size-7 shrink-0 items-center justify-center rounded-full ring-1 ring-inset ${dot}`}
                        aria-hidden
                      >
                        <Icon className="size-3.5" />
                      </span>
                      <div className="grid min-w-0 gap-1.5">
                        <div className="flex flex-wrap items-center gap-2">
                          <p className="text-sm font-semibold text-foreground">{SLOT_LABEL[slot]}</p>
                          {golden && <Badge variant="soft" className="py-0.5 text-[11px] tabular-nums">{golden}</Badge>}
                        </div>
                        {items.length === 0 ? (
                          <p className="text-sm italic text-muted-foreground/80">Tự do</p>
                        ) : (
                          <ul className="grid gap-1.5">
                            {items.map((i, k) => (
                              <li key={k} className="rounded-xl bg-background/80 px-3 py-2 text-sm leading-relaxed">
                                <span className="font-semibold text-foreground">{i.activity}</span>
                                {(i.tip || i.reason) && (
                                  <span className="text-muted-foreground"> · {[i.tip, i.reason].filter(Boolean).join(' · ')}</span>
                                )}
                                {i.estCostVnd != null && (
                                  <span className="font-medium text-primary tabular-nums">
                                    {' '}· ~{vnd(i.estCostVnd)}{i.costBasis === 'PER_PERSON' ? '/người' : ''}
                                  </span>
                                )}
                                {i.placeName && (
                                  <a
                                    className="ml-1.5 font-semibold text-primary underline-offset-4 hover:underline"
                                    href={mapsUrl(i.placeName, i.lat, i.lon)}
                                    target="_blank"
                                    rel="noopener noreferrer"
                                  >
                                    bản đồ
                                  </a>
                                )}
                              </li>
                            ))}
                          </ul>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          </li>
        ))}
      </ol>

      {it.tips.length > 0 && (
        <div className="rounded-2xl border border-amber-400/25 bg-amber-500/10 p-4 text-amber-200">
          <p className="flex items-center gap-2 text-title-md text-amber-200">
            <Lightbulb className="size-4 text-amber-300" /> Lưu ý cho chuyến đi
          </p>
          <ul className="mt-1.5 list-disc space-y-1 pl-5 text-sm leading-relaxed text-amber-100/90">
            {it.tips.map((t) => (
              <li key={t}>{t}</li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
