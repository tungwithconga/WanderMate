import { lazy, Suspense, useMemo, useState } from 'react';
import { Link, Navigate } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import { BedDouble, CalendarDays, Camera, Database, Map as MapIcon, SlidersHorizontal, Users, UtensilsCrossed, Wallet } from 'lucide-react';
import { AppHeader, Attribution } from '@/components/AppHeader';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { CardsSkeleton, ErrorState, Warnings } from '@/components/States';
import { OverviewTab } from '@/components/OverviewTab';
import { FoodTab, SpotsTab, StaysTab } from '@/components/ListsTabs';
import { WeatherStrip } from '@/components/WeatherStrip';
import { CartButton, TripCartProvider } from '@/components/TripCart';
import { useForecastFallback } from '@/hooks/useForecastFallback';
import { useSearchCriteria } from '@/hooks/useSearchCriteria';
import { api } from '@/services/api';
import { BUDGET_LABEL, STYLE_LABEL } from '@/lib/labels';
import { daysBetween, viDate } from '@/lib/format';
import { storage } from '@/lib/storage';
import type { FoodNote, ItineraryResponse } from '@/types/api';

/** Cảnh báo thời tiết của SuggestService; ẩn đi khi trình duyệt đã lấy bù đủ dự báo. */
const WEATHER_WARNING = /^(Chưa lấy được dự báo thời tiết|Thời tiết chỉ dự báo được)/;

const MapTab = lazy(() => import('@/components/MapTab'));

export default function ResultsPage() {
  const { form, request, params } = useSearchCriteria();
  const [tab, setTab] = useState('overview');
  const [itinerary, setItinerary] = useState<ItineraryResponse>();

  const dest = useQuery({
    queryKey: ['destination', form?.q],
    queryFn: () => api.searchDestination(form!.q),
    enabled: !!form,
    staleTime: 10 * 60_000,
  });
  const key = dest.data?.data.key;
  const suggest = useQuery({
    queryKey: ['suggest', key, request],
    queryFn: () => api.suggest(key!, request!),
    enabled: !!key && !!request,
    staleTime: 10 * 60_000,
  });
  const gen = useMutation({
    mutationFn: (regenerate: boolean) => api.itinerary(key!, { ...request!, regenerate, taste: storage.taste()?.summary }),
    onSuccess: setItinerary,
  });

  const notes = useMemo(() => new Map<string, FoodNote>((itinerary?.foodNotes ?? []).map((n) => [n.placeId, n])), [itinerary]);

  const { weather, complete: weatherComplete } = useForecastFallback(
    suggest.data?.data.weather,
    suggest.data?.data.goldenHours.map((g) => g.date) ?? [],
    suggest.data?.data.destination,
  );

  if (!form || !request) return <Navigate to="/" replace />;
  const data = suggest.data?.data;
  const summary = data?.destination ?? dest.data?.data;
  const cache = suggest.data?.cache ?? dest.data?.cache;
  const nights = daysBetween(request.checkIn, request.checkOut);

  return (
    <TripCartProvider destination={summary} request={request}>
      <AppHeader />
      <div className="container pt-4 md:pt-6">
        <section className="relative w-full min-w-0 overflow-hidden rounded-2xl border border-white/10 bg-gradient-to-br from-emerald-950 via-emerald-900 to-teal-950 text-white shadow-md">
          {summary?.cover && (
            <>
              <img
                src={summary.cover.url}
                alt=""
                className="absolute inset-0 h-full w-full object-cover"
              />
              <div
                aria-hidden
                className="absolute inset-0 bg-gradient-to-t from-stone-950/90 via-stone-950/60 to-stone-950/30"
              />
            </>
          )}
          <div className="relative flex flex-col gap-4 p-4 sm:p-6 md:flex-row md:items-end md:justify-between md:p-7">
            <div className="grid min-w-0 gap-2.5">
              <div className="flex flex-wrap items-center gap-1.5 sm:gap-2">
                {cache === 'HIT' && (
                  <span className="inline-flex items-center gap-1 rounded-full bg-white/15 px-2.5 py-0.5 text-[11px] font-semibold text-white backdrop-blur-sm sm:px-3 sm:py-1 sm:text-xs">
                    <Database className="size-3" aria-hidden /> Dữ liệu đã lưu đệm
                  </span>
                )}
                {cache === 'STALE' && (
                  <span className="inline-flex items-center gap-1 rounded-full border border-amber-400/30 bg-amber-500/20 px-2.5 py-0.5 text-[11px] font-semibold text-amber-200 sm:px-3 sm:py-1 sm:text-xs">
                    Dữ liệu cũ
                  </span>
                )}
                {summary?.demo && (
                  <span className="inline-flex items-center gap-1 rounded-full border border-amber-400/30 bg-amber-500/20 px-2.5 py-0.5 text-[11px] font-semibold text-amber-200 sm:px-3 sm:py-1 sm:text-xs">
                    Chế độ demo
                  </span>
                )}
              </div>
              <h1 className="break-words text-2xl font-bold leading-tight tracking-tight text-white drop-shadow-sm sm:text-display-md">
                {summary?.displayName ?? form.q}
              </h1>
              <div className="flex flex-wrap items-center gap-1.5 text-[11px] font-medium text-white/95 tabular-nums sm:gap-2 sm:text-sm">
                <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-2.5 py-1 backdrop-blur-sm sm:px-3">
                  <CalendarDays className="size-3.5 shrink-0 text-amber-300" aria-hidden />
                  {viDate(request.checkIn)} → {viDate(request.checkOut)} ({nights} đêm)
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-2.5 py-1 backdrop-blur-sm sm:px-3">
                  <Users className="size-3.5 shrink-0 text-emerald-300" aria-hidden />
                  {request.people} người
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-2.5 py-1 backdrop-blur-sm sm:px-3">
                  <Wallet className="size-3.5 shrink-0 text-amber-300" aria-hidden />
                  {BUDGET_LABEL[request.budgetLevel]}
                </span>
                {request.styles.map((s) => (
                  <span key={s} className="inline-flex items-center rounded-full bg-emerald-500/25 px-2.5 py-1 text-emerald-100 ring-1 ring-inset ring-white/20 backdrop-blur-sm sm:px-3">
                    {STYLE_LABEL[s]}
                  </span>
                ))}
              </div>
              {summary?.cover && (
                <p className="text-[11px] text-white/75">
                  Ảnh bìa:{' '}
                  <a className="underline underline-offset-2 hover:text-white" href={summary.cover.authorUrl} target="_blank" rel="noopener noreferrer">
                    {summary.cover.author}
                  </a>{' '}
                  trên{' '}
                  <a className="underline underline-offset-2 hover:text-white" href="https://unsplash.com/?utm_source=wandermate&utm_medium=referral" target="_blank" rel="noopener noreferrer">
                    Unsplash
                  </a>
                </p>
              )}
            </div>
            <Button
              variant="outline"
              size="sm"
              className="min-h-10 shrink-0 self-start border-white/25 bg-[#0b1210]/75 text-white shadow-sm backdrop-blur-md hover:bg-[#0b1210]/90 md:self-end"
              asChild
            >
              <Link to={`/?${params.toString()}`}>
                <SlidersHorizontal /> Sửa tìm kiếm
              </Link>
            </Button>
          </div>
        </section>
      </div>

      <main className="container grid w-full min-w-0 grid-cols-1 gap-5 py-5 pb-28">
        {dest.isError && <ErrorState message={dest.error.message} onRetry={() => dest.refetch()} />}
        {suggest.isError && <ErrorState message={suggest.error.message} onRetry={() => suggest.refetch()} />}
        {(dest.isLoading || suggest.isLoading) && (
          <div className="grid gap-4" role="status" aria-label="Đang tải">
            <Skeleton className="h-24" />
            <CardsSkeleton />
          </div>
        )}
        {data && (
          <>
            <WeatherStrip weather={weather ?? data.weather} golden={data.goldenHours} />
            <Warnings items={weatherComplete ? data.warnings.filter((w) => !WEATHER_WARNING.test(w)) : data.warnings} />
            <Tabs value={tab} onValueChange={setTab}>
              <TabsList>
                <TabsTrigger value="overview"><CalendarDays /> Tổng quan & Lịch trình</TabsTrigger>
                <TabsTrigger value="stays"><BedDouble /> Phòng & Dịch vụ</TabsTrigger>
                <TabsTrigger value="food"><UtensilsCrossed /> Ăn uống</TabsTrigger>
                <TabsTrigger value="spots"><Camera /> Điểm check-in</TabsTrigger>
                <TabsTrigger value="map"><MapIcon /> Bản đồ</TabsTrigger>
              </TabsList>
              <TabsContent value="overview">
                <OverviewTab data={data} itinerary={itinerary} loading={gen.isPending} error={gen.error?.message} onGenerate={(r) => gen.mutate(r)} />
              </TabsContent>
              <TabsContent value="stays"><StaysTab data={data} /></TabsContent>
              <TabsContent value="food"><FoodTab data={data} notes={notes} /></TabsContent>
              <TabsContent value="spots"><SpotsTab data={data} /></TabsContent>
              <TabsContent value="map">
                {tab === 'map' && (
                  <Suspense fallback={<Skeleton className="h-[65dvh]" />}>
                    <MapTab data={data} />
                  </Suspense>
                )}
              </TabsContent>
            </Tabs>
          </>
        )}
      </main>
      <CartButton />
      <Attribution />
    </TripCartProvider>
  );
}
