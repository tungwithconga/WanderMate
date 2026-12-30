import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import { toast } from 'sonner';
import { CalendarPlus, CloudRain, Copy, CopyPlus, FileSpreadsheet, History, Inbox, KeyRound, Loader2, Lock, MapPin, Moon, Navigation, Pencil, PlusCircle, Printer, Search, Sun, Sunrise, Sunset, Trash2, Users, Wallet } from 'lucide-react';
import { AppHeader, Attribution } from '@/components/AppHeader';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Input, Label, Select } from '@/components/ui/input';
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/sheet';
import { Skeleton } from '@/components/ui/skeleton';
import { ErrorState } from '@/components/States';
import { CostSummaryBlock } from '@/components/TripCart';
import { CreatedTripDialog, type CreatedTripInfo } from '@/components/CreatedTripDialog';
import { GroupPanel, type ExpenseDraft } from '@/components/GroupPanel';
import { IndoorAlternativesModal } from '@/components/IndoorAlternativesModal';
import { OfflineBanner } from '@/components/OfflineBanner';
import { TripItemCard } from '@/components/TripItemCard';
import { TripLogisticsCard } from '@/components/TripLogisticsCard';
import { WeatherStrip } from '@/components/WeatherStrip';
import { useForecastFallback } from '@/hooks/useForecastFallback';
import { useGroup, useGroupAction } from '@/hooks/useGroup';
import { useServerWakeContext } from '@/hooks/useServerWake';
import { useEditCode, useTrip, useTripMutations } from '@/hooks/useTrip';
import { toParams } from '@/hooks/useSearchCriteria';
import { api } from '@/services/api';
import { storage } from '@/lib/storage';
import { BUDGET_LABEL, COST_BASIS_LABEL, ITEM_TYPE_LABEL, SLOT_LABEL, SLOTS, STYLE_LABEL } from '@/lib/labels';
import { addDays, dayRouteUrl, vnd, viDate, viDateLong } from '@/lib/format';
import type { CostBasis, ItemType, Slot, TripItemView, TripView } from '@/types/api';

/** Đọc mã sửa từ phần "#code=123456" của link (không gửi lên server), lưu lại rồi xóa khỏi thanh địa chỉ. */
function useCodeFromHash(token: string | undefined, setCode: (c: string) => void) {
  useEffect(() => {
    const m = window.location.hash.match(/code=(\d{6})/);
    if (token && m) {
      setCode(m[1]);
      history.replaceState(null, '', window.location.pathname + window.location.search);
    }
  }, [token, setCode]);
}

async function copy(text: string, what: string) {
  try {
    await navigator.clipboard.writeText(text);
    toast.success(`Đã sao chép ${what}`);
  } catch {
    toast.error('Trình duyệt không cho sao chép, hãy chép thủ công: ' + text);
  }
}

const SLOT_ICON = { MORNING: Sunrise, NOON: Sun, AFTERNOON: Sunset, EVENING: Moon } as const;
const SLOT_DOT = {
  MORNING: 'bg-amber-500/15 text-amber-300 ring-amber-400/25',
  NOON: 'bg-orange-500/15 text-orange-300 ring-orange-400/25',
  AFTERNOON: 'bg-rose-500/15 text-rose-300 ring-rose-400/25',
  EVENING: 'bg-indigo-500/15 text-indigo-300 ring-indigo-400/25',
} as const;

export default function TripPage() {
  const { token } = useParams();
  const navigate = useNavigate();
  const wake = useServerWakeContext();
  const [code, setCode] = useEditCode(token);
  useCodeFromHash(token, setCode);
  const q = useTrip(token, code);
  const m = useTripMutations(token, code);
  const trip = q.data;
  const isOffline = q.isOfflineSnapshot;
  const canEdit = !!trip?.canEdit && !!code && !isOffline;
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [expenseDraft, setExpenseDraft] = useState<ExpenseDraft | null>(null);
  const [indoorTarget, setIndoorTarget] = useState<TripItemView | null>(null);
  const [clonedTrip, setClonedTrip] = useState<CreatedTripInfo | null>(null);
  const group = useGroup(token);
  const gact = useGroupAction(token, code);
  const weatherQ = useQuery({
    queryKey: ['trip-weather', token],
    queryFn: () => api.tripWeather(token!),
    enabled: !!token && !isOffline,
    staleTime: 60 * 60_000,
    retry: false,
  });
  const { weather } = useForecastFallback(
    weatherQ.data,
    trip ? Array.from({ length: trip.nights + 1 }, (_, i) => addDays(trip.startDate, i)) : [],
    trip?.items.find((i) => i.lat != null && i.lon != null),
  );
  const cloneMut = useMutation({
    mutationFn: () => api.cloneTrip(token!),
    onSuccess: (res) => {
      storage.upsertTrip({
        token: res.shareToken,
        name: res.trip.name,
        destinationName: res.trip.destinationName,
        startDate: res.trip.startDate,
        editCode: res.editCode,
      });
      setClonedTrip({
        name: res.trip.name,
        token: res.shareToken,
        code: res.editCode,
        destinationName: res.trip.destinationName,
        cloned: true,
      });
    },
    onError: (e: Error) => toast.error(e.message),
  });
  const [me, setMe] = useState(() => storage.displayName());
  const votesOf = (id: string) => group.data?.votes[id] ?? [];
  const spentByItem = (id: string) =>
    (group.data?.expenses ?? [])
      .filter((e) => e.tripItemId === id && e.expenseType !== 'FUND_CONTRIBUTION')
      .reduce((sum, e) => sum + e.amountVnd, 0);
  const handleRecordExpense = (item: TripItemView) => {
    setExpenseDraft({
      title: item.name,
      amountVnd: item.lineTotal ?? item.estCostVnd,
      splitAmong: item.participantNames ?? [],
      tripItemId: item.id,
      nonce: Date.now(),
    });
    document.getElementById('group-panel')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };
  const byVotes = <T extends { id: string }>(l: T[]) => [...l].sort((a, b) => votesOf(b.id).length - votesOf(a.id).length);
  const vote = (itemId: string) => {
    const n = me.trim();
    if (!n) {
      toast.info('Nhập tên của bạn ở ô "Bạn là" phía trên để bình chọn.');
      document.getElementById('my-name')?.focus();
      return;
    }
    gact.mutate((t, c) => api.toggleVote(t, c, itemId, n));
  };

  useEffect(() => {
    if (!trip || isOffline) return;
    storage.upsertTrip({ token: trip.shareToken, name: trip.name, destinationName: trip.destinationName, startDate: trip.startDate });
    if (code && !trip.canEdit) {
      toast.error('Mã sửa đã lưu không đúng với chuyến này.');
      setCode(undefined);
    }
  }, [trip, isOffline, code, setCode]);

  if (!token) return null;
  if (q.isError && !trip) {
    return (
      <>
        <AppHeader />
        <main className="container py-10"><ErrorState message={q.error.message} onRetry={() => q.refetch()} /></main>
      </>
    );
  }
  if (!trip) {
    return (
      <>
        <AppHeader />
        <main className="container grid gap-4 py-8"><Skeleton className="h-28" /><Skeleton className="h-64" /></main>
      </>
    );
  }

  const searchMore = `/d?${toParams({
    q: trip.destinationName, checkIn: trip.startDate, checkOut: addDays(trip.startDate, trip.nights), people: trip.people,
    budgetLevel: trip.budgetLevel, styles: trip.styles,
  }).toString()}`;
  const days = Array.from({ length: trip.nights + 1 }, (_, i) => i + 1);
  const unscheduled = trip.items.filter((i) => !i.dayIndex);

  return (
    <>
      <AppHeader />
      <main className="container grid w-full min-w-0 gap-5 py-5 pb-24 md:py-7">
        {isOffline && (
          <OfflineBanner
            online={wake.online}
            wakeState={wake.state}
            lastSyncedAt={q.lastSyncedAt}
            onRetry={() => {
              wake.retry();
              q.refetch();
              group.refetch();
            }}
          />
        )}
        <section className="flex flex-col gap-5 rounded-2xl border bg-card p-5 shadow-sm md:p-8 lg:flex-row lg:items-start lg:justify-between">
          <div className="grid min-w-0 gap-3">
            <div className="flex flex-wrap items-center gap-2">
              {canEdit ? <Badge><Pencil className="size-3" /> Bạn có quyền sửa</Badge> : <Badge variant="outline"><Lock className="size-3" /> Chỉ xem</Badge>}
              <Badge variant="outline"><Wallet className="size-3" /> {BUDGET_LABEL[trip.budgetLevel]}</Badge>
              {trip.styles.length > 0 && <Badge variant="soft">{trip.styles.map((s) => STYLE_LABEL[s]).join(', ')}</Badge>}
            </div>
            {canEdit ? (
              <div>
                <Input aria-label="Tên chuyến đi (bấm để sửa)" title="Bấm để sửa tên" className="h-auto border-transparent px-0 text-[1.625rem] font-bold leading-[2.125rem] hover:border-input focus-visible:px-3 md:text-display-md"
                  defaultValue={trip.name} maxLength={120}
                  onBlur={(e) => e.target.value.trim() && e.target.value.trim() !== trip.name && m.rename.mutate({ name: e.target.value.trim(), expectedVersion: trip.version })} />
              </div>
            ) : <h1 className="text-[1.625rem] font-bold leading-[2.125rem] md:text-display-md">{trip.name}</h1>}
            <p className="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm tabular-nums text-muted-foreground md:text-base">
              <span className="inline-flex items-center gap-1 font-semibold text-foreground"><MapPin className="size-4 text-primary" />{trip.destinationName}</span>
              <span>· {viDateLong(trip.startDate)} → {viDate(addDays(trip.startDate, trip.nights))}</span>
              <span>· {trip.nights} đêm ·</span>
              {canEdit ? (
                <span className="inline-flex items-center gap-1">
                  <Users className="size-4 text-primary" aria-hidden />
                  <select aria-label="Số người" className="min-h-10 rounded-xl border bg-card px-2 text-sm font-semibold text-foreground" value={trip.people}
                    onChange={(e) => m.rename.mutate({ people: Number(e.target.value), expectedVersion: trip.version })}>
                    {Array.from({ length: 30 }, (_, i) => <option key={i} value={i + 1}>{i + 1} người</option>)}
                  </select>
                </span>
              ) : <span>{trip.people} người</span>}
            </p>
            {canEdit && (
              <label className="flex w-fit items-center gap-2 text-sm text-muted-foreground">
                Bạn là
                <Input id="my-name" className="h-9 min-h-9 w-40" placeholder="Tên của bạn" maxLength={40} value={me}
                  onChange={(e) => { setMe(e.target.value); storage.setDisplayName(e.target.value.trim()); }} />
              </label>
            )}
          </div>
          <div className="no-print flex flex-wrap gap-2 lg:max-w-md lg:justify-end">
            <Button variant="outline" onClick={() => copy(api.shareUrl(trip.shareToken), 'link xem chuyến đi')}><Copy /> Sao chép link</Button>
            {canEdit && (
              <Button variant="outline" onClick={() => copy(`${window.location.origin}/t/${trip.shareToken}#code=${code}`, 'link kèm quyền sửa')}>
                <KeyRound /> Link kèm quyền sửa
              </Button>
            )}
            <Button variant="outline" asChild><a href={api.icsUrl(trip.shareToken)}><CalendarPlus /> Lịch (.ics)</a></Button>
            <Button variant="outline" asChild><a href={api.csvUrl(trip.shareToken)}><FileSpreadsheet /> Chi phí (.csv)</a></Button>
            <Button variant="outline" onClick={() => window.print()}><Printer /> In / lưu PDF</Button>
            {!isOffline && (
              <Button variant="outline" disabled={cloneMut.isPending} onClick={() => cloneMut.mutate()}>
                {cloneMut.isPending ? <Loader2 className="animate-spin" /> : <CopyPlus />} Nhân bản chuyến
              </Button>
            )}
            <Button asChild><Link to={searchMore}><Search /> Tìm thêm gợi ý</Link></Button>
          </div>
        </section>

        {!canEdit && !isOffline && <EditCodeBox token={trip.shareToken} onOk={setCode} />}

        <TripLogisticsCard
          plan={trip.plan}
          canEdit={canEdit}
          busy={m.rename.isPending}
          onSave={(payload) => m.rename.mutate({ ...payload, expectedVersion: trip.version })}
        />

        {weather && weather.length > 0 && (
          <WeatherStrip weather={weather} />
        )}

        {/* Thanh chuyển ngày sticky tiện bấm bằng ngón cái trên mobile */}
        <nav
          aria-label="Chuyển nhanh theo ngày"
          className="no-print sticky top-[3.75rem] z-30 flex w-full flex-nowrap snap-x gap-1.5 overflow-x-auto rounded-2xl border border-white/10 bg-[#0b1210]/85 p-1.5 shadow-sm backdrop-blur-md [scrollbar-width:none] [&::-webkit-scrollbar]:hidden sm:top-[4.25rem]"
        >
          {days.map((d) => {
            const count = trip.items.filter((i) => i.dayIndex === d).length;
            return (
              <a
                key={d}
                href={`#day-${d}`}
                className="inline-flex min-h-9 shrink-0 snap-start items-center gap-1.5 whitespace-nowrap rounded-full px-3.5 text-xs font-semibold text-foreground transition-all duration-200 hover:bg-secondary hover:text-secondary-foreground active:scale-[0.97]"
              >
                <span>Ngày {d}</span>
                <span className="rounded-full bg-muted px-1.5 py-0.5 text-[10px] font-bold text-muted-foreground tabular-nums">
                  {count}
                </span>
              </a>
            );
          })}
          <a
            href="#unscheduled"
            className="inline-flex min-h-9 shrink-0 snap-start items-center gap-1.5 whitespace-nowrap rounded-full px-3.5 text-xs font-semibold text-muted-foreground transition-all duration-200 hover:bg-muted hover:text-foreground active:scale-[0.97]"
          >
            <span>Chưa xếp</span>
            <span className="rounded-full bg-muted px-1.5 py-0.5 text-[10px] font-bold tabular-nums">{unscheduled.length}</span>
          </a>
          <a
            href="#group-panel"
            className="inline-flex min-h-9 shrink-0 snap-start items-center gap-1.5 whitespace-nowrap rounded-full bg-secondary/75 px-3.5 text-xs font-semibold text-secondary-foreground transition-all duration-200 hover:bg-secondary active:scale-[0.97]"
          >
            <Users className="size-3.5" aria-hidden /> Quỹ & Nhóm
          </a>
        </nav>

        <div className="grid items-start gap-5 lg:grid-cols-[minmax(0,1fr)_22rem]">
          <aside className="min-w-0 lg:sticky lg:top-32 lg:order-2">
            <Card className="p-5"><CostSummaryBlock trip={trip} title /></Card>
          </aside>

          <div className="grid min-w-0 gap-5 lg:order-1">
        {days.map((d) => {
          const dayDate = addDays(trip.startDate, d - 1);
          const rawDayWeather = weather?.find((w) => w.date === dayDate);
          const dayWeather = rawDayWeather && rawDayWeather.dataSource !== 'UNAVAILABLE' ? rawDayWeather : undefined;
          const isHistoricalWeather = dayWeather?.dataSource === 'HISTORICAL_AVG';
          const isRainy = !!dayWeather && ((dayWeather.rainChance ?? 0) >= 50 || dayWeather.weatherCode >= 51);
          const dayItems = trip.items.filter((i) => i.dayIndex === d);
          const dayTotal = dayItems.reduce((n, i) => {
            const st = i.status ?? 'CONFIRMED';
            return st === 'CONFIRMED' || st === 'DONE' ? n + (i.lineTotal ?? 0) : n;
          }, 0);
          const routeUrl = dayRouteUrl(dayItems);
          return (
          <Card key={d} id={`day-${d}`} className="w-full min-w-0 scroll-mt-32 overflow-hidden p-4 sm:p-6">
            <div className="flex flex-wrap items-start justify-between gap-3 border-b border-white/10 pb-4">
              <div className="flex items-center gap-3">
                <span className="inline-flex size-11 shrink-0 items-center justify-center rounded-xl bg-primary text-sm font-bold text-primary-foreground shadow-sm tabular-nums">N{d}</span>
                <div>
                  <h2 className="text-headline-md">Ngày {d} · {viDateLong(dayDate)}</h2>
                  <p className="text-xs text-muted-foreground tabular-nums">
                    {dayItems.length ? `${dayItems.length} hoạt động${dayTotal ? ` · Dự kiến ${vnd(dayTotal)}` : ''}` : 'Chưa có hoạt động'}
                    {dayWeather &&
                      ` · ${dayWeather.tempMin != null && dayWeather.tempMax != null ? `${Math.round(dayWeather.tempMin)}–${Math.round(dayWeather.tempMax)}°C, ` : ''}${dayWeather.description}${dayWeather.rainChance != null ? ` (${dayWeather.rainChance}% mưa)` : ''}`}
                  </p>
                </div>
              </div>
              <div className="flex flex-wrap items-center gap-2">
                {isHistoricalWeather && (
                  <Badge variant="outline" className="shrink-0 border-indigo-400/30 bg-indigo-500/15 text-indigo-200">
                    <History className="size-3" /> Tham khảo {dayWeather.historicalYears ?? 3} năm
                  </Badge>
                )}
                {isRainy && (
                  <Badge variant="warn" className="shrink-0">
                    <CloudRain className="size-3" /> Có thể mưa
                  </Badge>
                )}
                {routeUrl && (
                  <Button size="sm" variant="soft" className="no-print" asChild>
                    <a href={routeUrl} target="_blank" rel="noopener noreferrer">
                      <Navigation className="size-3.5" /> Mở lộ trình cả ngày
                    </a>
                  </Button>
                )}
              </div>
            </div>
            {!dayItems.length ? (
              <p className="mt-4 text-sm text-muted-foreground">Chưa có gì trong ngày này. Chọn "Ngày" ở các mục chưa xếp lịch để đưa vào.</p>
            ) : (
            <div className="relative mt-5">
              {/* Đường kẻ timeline dọc nối 4 buổi */}
              <div aria-hidden className="absolute bottom-6 left-[0.9375rem] top-4 w-0.5 bg-white/10" />
              <div className="grid gap-5">
                {SLOTS.map((s) => {
                  const items = trip.items.filter((i) => i.dayIndex === d && i.slot === s);
                  const noSlot = s === 'MORNING' ? trip.items.filter((i) => i.dayIndex === d && !i.slot) : [];
                  const all = [...noSlot, ...items];
                  const SlotIcon = SLOT_ICON[s];
                  return (
                    <div key={s} className="relative grid grid-cols-[2rem_minmax(0,1fr)] items-start gap-2.5 sm:gap-3">
                      <span
                        className={`relative z-10 inline-flex size-8 shrink-0 items-center justify-center rounded-full ring-1 ring-inset ${SLOT_DOT[s]}`}
                        aria-hidden
                      >
                        <SlotIcon className="size-4" />
                      </span>
                      <div className="grid min-w-0 gap-2 pt-1">
                        <p className="text-sm font-semibold text-foreground">{SLOT_LABEL[s]}</p>
                        {all.length ? byVotes(all).map((i) => (
                          <TripItemCard
                            key={i.id}
                            item={i}
                            trip={trip}
                            canEdit={canEdit}
                            m={m}
                            voters={votesOf(i.id)}
                            me={me}
                            onVote={() => vote(i.id)}
                            groupMembers={group.data?.members ?? []}
                            recordedAmount={spentByItem(i.id)}
                            onRecordExpense={handleRecordExpense}
                            rainyDay={isRainy}
                            onSuggestIndoor={!isOffline ? setIndoorTarget : undefined}
                          />
                        )) : <p className="text-xs italic text-muted-foreground/80">Chưa có hoạt động</p>}
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
            )}
          </Card>
          );
        })}

        <Card id="unscheduled" className="scroll-mt-32 p-5 md:p-6">
          <div className="flex items-center justify-between gap-2">
            <h2 className="flex items-center gap-2 text-headline-md"><Inbox className="size-5 text-primary" /> Chưa xếp lịch</h2>
            <Badge variant="outline">{unscheduled.length} mục</Badge>
          </div>
          <div className="mt-4 grid gap-3">
            {unscheduled.length ? byVotes(unscheduled).map((i) => (
              <TripItemCard key={i.id} item={i} trip={trip} canEdit={canEdit} m={m} voters={votesOf(i.id)} me={me} onVote={() => vote(i.id)} groupMembers={group.data?.members ?? []} recordedAmount={spentByItem(i.id)} onRecordExpense={handleRecordExpense} />
            )) : <p className="text-sm text-muted-foreground">Các mục lưu từ trang gợi ý mà chưa chọn ngày sẽ nằm ở đây.</p>}
          </div>
        </Card>

        <GroupPanel
          trip={trip}
          code={code}
          canEdit={canEdit}
          onAddItem={(r) => m.add.mutate(r)}
          expenseDraft={expenseDraft}
          onClearExpenseDraft={() => setExpenseDraft(null)}
        />

        {canEdit && <AddCustomItem trip={trip} m={m} />}

        {canEdit && (
          <div className="no-print">
            <Button variant="ghost" className="text-destructive" onClick={() => setConfirmDelete(true)}><Trash2 /> Xóa chuyến đi</Button>
            <Dialog open={confirmDelete} onOpenChange={setConfirmDelete}>
              <DialogContent>
                <DialogTitle>Xóa chuyến "{trip.name}"?</DialogTitle>
                <DialogDescription>Mọi mục và chi phí của chuyến sẽ bị xóa cho cả nhóm, không khôi phục được.</DialogDescription>
                <div className="flex justify-end gap-2">
                  <Button variant="outline" onClick={() => setConfirmDelete(false)}>Hủy</Button>
                  <Button variant="destructive" onClick={async () => {
                    try {
                      await api.deleteTrip(trip.shareToken, code!);
                      storage.removeTrip(trip.shareToken);
                      toast.success('Đã xóa chuyến đi');
                      navigate('/chuyen-di');
                    } catch (e) {
                      toast.error((e as Error).message);
                    }
                  }}>Xóa</Button>
                </div>
              </DialogContent>
            </Dialog>
          </div>
        )}
          </div>
        </div>
      </main>
      <IndoorAlternativesModal
        token={trip.shareToken}
        item={indoorTarget}
        onClose={() => setIndoorTarget(null)}
        busy={m.add.isPending || m.update.isPending}
        onAdd={(req) => {
          m.add.mutate(req, { onSuccess: () => toast.success(`Đã thêm "${req.name}" vào buổi`) });
        }}
        onReplace={(oldItem, req) => {
          m.add.mutate(req, {
            onSuccess: () => {
              m.update.mutate({ id: oldItem.id, body: { status: 'SKIPPED' } });
              toast.success(`Đã thay bằng "${req.name}" (chuyển "${oldItem.name}" sang Bỏ qua)`);
            },
          });
        }}
      />
      <CreatedTripDialog
        created={clonedTrip}
        onClose={() => setClonedTrip(null)}
        primaryAction={
          clonedTrip
            ? {
                label: 'Mở bản sao ngay',
                onClick: () => {
                  const target = clonedTrip.token;
                  setClonedTrip(null);
                  navigate(`/t/${target}`);
                },
              }
            : undefined
        }
      />
      <Attribution />
    </>
  );
}

function EditCodeBox({ token, onOk }: { token: string; onOk: (c: string) => void }) {
  const [v, setV] = useState('');
  const [busy, setBusy] = useState(false);
  return (
    <form className="no-print flex flex-col gap-4 rounded-2xl border border-emerald-500/25 bg-emerald-950/45 p-4 md:flex-row md:items-center md:justify-between md:p-5"
      onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        try {
          await api.verifyCode(token, v);
          onOk(v);
          toast.success('Mã đúng, bạn có thể sửa chuyến đi.');
        } catch (err) {
          toast.error((err as Error).message);
        } finally {
          setBusy(false);
        }
      }}>
      <div className="flex items-start gap-3">
        <span className="inline-flex size-11 shrink-0 items-center justify-center rounded-xl border bg-card text-primary" aria-hidden><Lock className="size-5" /></span>
        <div className="grid gap-1">
          <Badge variant="outline" className="w-fit">Chế độ chỉ xem</Badge>
          <Label htmlFor="code" className="text-title-md">Có mã sửa 6 số? Nhập để cùng sửa</Label>
          <p className="text-xs text-muted-foreground">Thành viên có mã từ trưởng nhóm có thể thêm, bớt và sửa giá trong chuyến đi.</p>
        </div>
      </div>
      <div className="flex gap-2">
        <Input id="code" inputMode="numeric" autoComplete="one-time-code" maxLength={6} placeholder="Nhập mã 6 số" className="w-40 text-center tracking-[0.2em] tabular-nums" value={v} onChange={(e) => setV(e.target.value.replace(/\D/g, ''))} />
        <Button type="submit" disabled={v.length !== 6 || busy}>Mở quyền sửa</Button>
      </div>
    </form>
  );
}

type Mut = ReturnType<typeof useTripMutations>;

function AddCustomItem({ trip, m }: { trip: TripView; m: Mut }) {
  const [name, setName] = useState('');
  const [type, setType] = useState<ItemType>('CUSTOM');
  const [cost, setCost] = useState('');
  const [basis, setBasis] = useState<CostBasis>('PER_GROUP');
  const [day, setDay] = useState('');
  const [slot, setSlot] = useState<Slot>('MORNING');
  return (
    <Card className="no-print p-5 md:p-6">
      <h2 className="flex items-center gap-2 text-headline-md"><PlusCircle className="size-5 text-accent" /> Thêm mục tự nhập</h2>
      <p className="text-sm text-muted-foreground">Ví dụ: vé xe khách, xăng, tiền gửi xe, quà.</p>
      <form className="mt-4 grid gap-3 sm:grid-cols-3" onSubmit={(e) => {
        e.preventDefault();
        if (!name.trim()) return;
        m.add.mutate(
          { itemType: type, name: name.trim(), estCostVnd: cost ? Number(cost) : undefined, costBasis: basis,
            dayIndex: day ? Number(day) : undefined, slot: day ? slot : undefined, addedBy: storage.displayName() || undefined },
          { onSuccess: () => { setName(''); setCost(''); } },
        );
      }}>
        <div className="grid gap-1"><Label htmlFor="ci-name">Tên mục</Label><Input id="ci-name" value={name} maxLength={200} onChange={(e) => setName(e.target.value)} required /></div>
        <div className="grid gap-1"><Label htmlFor="ci-type">Loại</Label>
          <Select id="ci-type" value={type} onChange={(e) => setType(e.target.value as ItemType)}>
            {(Object.keys(ITEM_TYPE_LABEL) as ItemType[]).map((t) => <option key={t} value={t}>{ITEM_TYPE_LABEL[t]}</option>)}
          </Select></div>
        <div className="grid gap-1"><Label htmlFor="ci-cost">Đơn giá (₫)</Label><Input id="ci-cost" inputMode="numeric" value={cost} onChange={(e) => setCost(e.target.value.replace(/\D/g, ''))} /></div>
        <div className="grid gap-1"><Label htmlFor="ci-basis">Tính theo</Label>
          <Select id="ci-basis" value={basis} onChange={(e) => setBasis(e.target.value as CostBasis)}>
            {(Object.keys(COST_BASIS_LABEL) as CostBasis[]).map((b) => <option key={b} value={b}>{COST_BASIS_LABEL[b]}</option>)}
          </Select></div>
        <div className="grid gap-1"><Label htmlFor="ci-day">Ngày</Label>
          <Select id="ci-day" value={day} onChange={(e) => setDay(e.target.value)}>
            <option value="">Chưa xếp</option>
            {Array.from({ length: trip.nights + 1 }, (_, i) => <option key={i} value={i + 1}>Ngày {i + 1}</option>)}
          </Select></div>
        {day && <div className="grid gap-1"><Label htmlFor="ci-slot">Buổi</Label>
          <Select id="ci-slot" value={slot} onChange={(e) => setSlot(e.target.value as Slot)}>
            {SLOTS.map((s) => <option key={s} value={s}>{SLOT_LABEL[s]}</option>)}
          </Select></div>}
        <div className="flex items-end justify-end sm:col-span-3"><Button variant="accent" type="submit" disabled={m.add.isPending}><PlusCircle /> Thêm</Button></div>
      </form>
    </Card>
  );
}
