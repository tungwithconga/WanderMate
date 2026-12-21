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
import { useSearchCriteria } from '@/hooks/useSearchCriteria';
import { api } from '@/services/api';
import { BUDGET_LABEL, STYLE_LABEL } from '@/lib/labels';
import { daysBetween, viDate } from '@/lib/format';
import { storage } from '@/lib/storage';
import type { FoodNote, ItineraryResponse } from '@/types/api';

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

  if (!form || !request) return <Navigate to="/" replace />;
  const data = suggest.data?.data;
  const summary = data?.destination ?? dest.data?.data;
  const cache = suggest.data?.cache ?? dest.data?.cache;
  const nights = daysBetween(request.checkIn, request.checkOut);

  return (
    <TripCartProvider destination={summary} request={request}>
      <AppHeader />
      <div className="container pt-5 md:pt-7">
        <section className="relative overflow-hidden rounded-2xl border border-black/[0.08] bg-gradient-to-br from-emerald-900 via-emerald-800 to-teal-900 text-white shadow-md dark:border-white/[0.1]">
          {summary?.cover && (
            <>
              <img
                src={summary.cover.url}
                alt=""
                className="absolute inset-0 h-full w-full object-cover"
              />
              <div
                aria-hidden
                className="absolute inset-0 bg-gradient-to-t from-stone-950/85 via-stone-950/55 to-stone-950/25"
              />
            </>
          )}
          <div className="relative flex flex-col gap-5 p-5 sm:p-7 md:flex-row md:items-end md:justify-between md:p-8">
            <div className="grid min-w-0 gap-3">
              <div className="flex flex-wrap items-center gap-2">
                {cache === 'HIT' && (
                  <span className="inline-flex items-center gap-1 rounded-full bg-white/15 px-3 py-1 text-xs font-semibold text-white backdrop-blur-sm">
                    <Database className="size-3" aria-hidden /> Dữ liệu đã lưu đệm
                  </span>
                )}
                {cache === 'STALE' && (
                  <span className="inline-flex items-center gap-1 rounded-full bg-amber-400/90 px-3 py-1 text-xs font-semibold text-stone-950">
                    Dữ liệu cũ
                  </span>
                )}
                {summary?.demo && (
                  <span className="inline-flex items-center gap-1 rounded-full bg-amber-400/90 px-3 py-1 text-xs font-semibold text-stone-950">
                    Chế độ demo
                  </span>
                )}
              </div>
              <h1 className="text-[1.75rem] font-bold leading-tight tracking-tight text-white drop-shadow-sm sm:text-display-md">
                {summary?.displayName ?? form.q}
              </h1>
              <div className="flex flex-wrap items-center gap-2 text-xs font-medium text-white/95 tabular-nums sm:text-sm">
                <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 backdrop-blur-sm">
                  <CalendarDays className="size-3.5 text-amber-300" aria-hidden />
                  {viDate(request.checkIn)} → {viDate(request.checkOut)} ({nights} đêm)
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 backdrop-blur-sm">
                  <Users className="size-3.5 text-emerald-300" aria-hidden />
                  {request.people} người
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 backdrop-blur-sm">
                  <Wallet className="size-3.5 text-amber-300" aria-hidden />
                  {BUDGET_LABEL[request.budgetLevel]}
                </span>
                {request.styles.map((s) => (
                  <span key={s} className="inline-flex items-center rounded-full bg-emerald-500/25 px-3 py-1 text-emerald-100 ring-1 ring-inset ring-white/20 backdrop-blur-sm">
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
              className="shrink-0 self-start border-white/25 bg-white/90 text-stone-900 shadow-sm hover:bg-white md:self-end"
              asChild
            >
              <Link to={`/?${params.toString()}`}>
                <SlidersHorizontal /> Sửa tìm kiếm
              </Link>
            </Button>
          </div>
        </section>
      </div>

      <main className="container grid gap-5 py-5 pb-24">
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
            <WeatherStrip weather={data.weather} golden={data.goldenHours} />
            <Warnings items={data.warnings} />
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
