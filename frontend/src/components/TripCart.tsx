/* eslint-disable react-refresh/only-export-components */
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { ArrowRight, BookmarkPlus, CalendarDays, Check, Info, Loader2, MapPin, PlusCircle, Trash2, Wallet } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Input, Label } from '@/components/ui/input';
import { itemTile } from '@/components/category';
import { CreatedTripDialog, type CreatedTripInfo } from '@/components/CreatedTripDialog';
import { Dialog, DialogContent, DialogDescription, DialogTitle, Sheet, SheetContent } from '@/components/ui/sheet';
import { useMediaQuery } from '@/hooks/useMediaQuery';
import { tripKey, useTrip, useTripMutations } from '@/hooks/useTrip';
import { api } from '@/services/api';
import { storage, type SavedTripRef } from '@/lib/storage';
import { COST_BASIS_LABEL, ITEM_STATUS_LABEL, ITEM_TYPE_LABEL } from '@/lib/labels';
import { daysBetween, vnd, viDate } from '@/lib/format';
import type { AddItemRequest, DestinationSummary, SuggestRequest, TripView } from '@/types/api';

type Pending =
  | { kind: 'item'; item: AddItemRequest }
  | { kind: 'apply'; items: AddItemRequest[]; plan: unknown }
  | null;

interface Cart {
  trip?: TripView;
  activeToken: string | null;
  editCode?: string;
  save: (item: AddItemRequest) => void;
  applyItinerary: (items: AddItemRequest[], plan: unknown) => void;
  openDrawer: () => void;
  isSaved: (placeId?: string) => boolean;
}

const CartContext = createContext<Cart | null>(null);

const withAuthor = (item: AddItemRequest): AddItemRequest => ({ ...item, addedBy: item.addedBy ?? (storage.displayName() || undefined) });

export function useTripCart() {
  const c = useContext(CartContext);
  if (!c) throw new Error('useTripCart phải nằm trong TripCartProvider');
  return c;
}

export function TripCartProvider({
  destination,
  request,
  children,
}: {
  destination?: DestinationSummary;
  request?: SuggestRequest;
  children: ReactNode;
}) {
  const qc = useQueryClient();
  const [activeToken, setActiveTokenState] = useState<string | null>(() => storage.activeTrip());
  // Đổi state này để vẽ lại sau khi vừa lưu mã sửa vào localStorage
  const [, setCodeVersion] = useState(0);
  const editCode = activeToken ? storage.editCode(activeToken) : undefined;
  const { data: trip } = useTrip(activeToken ?? undefined, editCode);
  const mutations = useTripMutations(activeToken ?? undefined, editCode);
  const [pending, setPending] = useState<Pending>(null);
  const [pickerOpen, setPickerOpen] = useState(false);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [created, setCreated] = useState<CreatedTripInfo | null>(null);
  const [busy, setBusy] = useState(false);

  const setActive = (token: string | null) => {
    storage.setActiveTrip(token);
    setActiveTokenState(token);
  };

  const run = useCallback(
    async (token: string, code: string, p: Exclude<Pending, null>, replaceScheduled = false) => {
      setBusy(true);
      try {
        const t =
          p.kind === 'item'
            ? await api.addItem(token, code, withAuthor(p.item))
            : await api.applyItinerary(token, code, { items: p.items.map(withAuthor), replaceScheduled, plan: p.plan });
        qc.setQueryData([...tripKey(token), 'edit'], t);
        toast.success(p.kind === 'item' ? `Đã lưu "${p.item.name}" vào ${t.name}` : `Đã đưa lịch trình vào ${t.name}`, {
          action: { label: 'Xem', onClick: () => setDrawerOpen(true) },
        });
        setPending(null);
        setPickerOpen(false);
      } catch (e) {
        toast.error((e as Error).message);
      } finally {
        setBusy(false);
      }
    },
    [qc],
  );

  const save = (item: AddItemRequest) => {
    if (activeToken && editCode) {
      run(activeToken, editCode, { kind: 'item', item });
    } else {
      setPending({ kind: 'item', item });
      setPickerOpen(true);
    }
  };

  const applyItinerary = (items: AddItemRequest[], plan: unknown) => {
    setPending({ kind: 'apply', items, plan });
    setPickerOpen(true);
  };

  const savedIds = useMemo(() => new Set(trip?.items.map((i) => i.placeId).filter(Boolean)), [trip]);

  const value: Cart = {
    trip,
    activeToken,
    editCode,
    save,
    applyItinerary,
    openDrawer: () => setDrawerOpen(true),
    isSaved: (id) => !!id && savedIds.has(id),
  };

  return (
    <CartContext.Provider value={value}>
      {children}
      <TripPicker
        open={pickerOpen}
        onOpenChange={(o) => {
          setPickerOpen(o);
          if (!o) setPending(null);
        }}
        pending={pending}
        busy={busy}
        destination={destination}
        request={request}
        activeToken={activeToken}
        onCreated={setCreated}
        onUse={(ref, code, replace) => {
          setActive(ref.token);
          setCodeVersion((v) => v + 1);
          if (pending) run(ref.token, code, pending, replace);
          else setPickerOpen(false);
        }}
      />
      <CreatedTripDialog created={created} onClose={() => setCreated(null)} />
      <CostDrawer
        open={drawerOpen}
        onOpenChange={setDrawerOpen}
        trip={trip}
        canEdit={!!editCode && !!trip?.canEdit}
        mutations={mutations}
        onSwitch={() => {
          setDrawerOpen(false);
          setPickerOpen(true);
        }}
      />
    </CartContext.Provider>
  );
}

/** Chọn chuyến đi để lưu vào, hoặc tạo chuyến mới từ tiêu chí đang tìm. */
function TripPicker({
  open,
  onOpenChange,
  pending,
  busy,
  destination,
  request,
  activeToken,
  onUse,
  onCreated,
}: {
  open: boolean;
  onOpenChange: (o: boolean) => void;
  pending: Pending;
  busy: boolean;
  destination?: DestinationSummary;
  request?: SuggestRequest;
  activeToken: string | null;
  onUse: (ref: SavedTripRef, code: string, replaceScheduled: boolean) => void;
  onCreated: (c: CreatedTripInfo) => void;
}) {
  const trips = open ? storage.trips() : [];
  const [chosen, setChosen] = useState<string | 'new'>('new');
  const [name, setName] = useState('');
  const [author, setAuthor] = useState(storage.displayName());
  const [code, setCode] = useState('');
  const [replace, setReplace] = useState(true);
  const [creating, setCreating] = useState(false);

  useEffect(() => {
    if (!open) return;
    const list = storage.trips();
    setChosen(activeToken && list.some((t) => t.token === activeToken) ? activeToken : list[0]?.token ?? 'new');
    setCode('');
  }, [open, activeToken]);

  const selected = trips.find((t) => t.token === chosen);
  const needCode = !!selected && !selected.editCode;

  const submit = async () => {
    if (author.trim()) storage.setDisplayName(author.trim());
    if (chosen === 'new') {
      if (!destination || !request) return;
      setCreating(true);
      try {
        const res = await api.createTrip({
          name: name.trim() || undefined,
          destinationKey: destination.key,
          destinationName: destination.displayName,
          startDate: request.checkIn,
          nights: daysBetween(request.checkIn, request.checkOut),
          people: request.people,
          budgetLevel: request.budgetLevel,
          styles: request.styles,
        });
        const ref = { token: res.shareToken, name: res.trip.name, destinationName: res.trip.destinationName, startDate: res.trip.startDate, editCode: res.editCode };
        storage.upsertTrip(ref);
        onCreated({ name: res.trip.name, token: res.shareToken, code: res.editCode, destinationName: res.trip.destinationName });
        onUse({ ...ref, savedAt: Date.now() }, res.editCode, false);
      } catch (e) {
        toast.error((e as Error).message);
      } finally {
        setCreating(false);
      }
      return;
    }
    if (!selected) return;
    let c = selected.editCode;
    if (!c) {
      try {
        await api.verifyCode(selected.token, code.trim());
        c = code.trim();
        storage.setEditCode(selected.token, c);
      } catch (e) {
        toast.error((e as Error).message);
        return;
      }
    }
    onUse(selected, c, replace);
  };

  const working = busy || creating;
  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <div className="flex items-start gap-3 pr-8">
          <span className="inline-flex size-10 shrink-0 items-center justify-center rounded-xl bg-secondary text-secondary-foreground" aria-hidden><BookmarkPlus className="size-5" /></span>
          <div className="grid gap-0.5">
          <DialogTitle>{pending?.kind === 'apply' ? 'Đưa lịch trình vào chuyến đi' : 'Lưu vào chuyến đi'}</DialogTitle>
          <DialogDescription>
            {pending?.kind === 'item' ? `"${pending.item.name}" sẽ được thêm vào chuyến bạn chọn.` : 'Chọn chuyến đi có sẵn hoặc tạo chuyến mới.'}
          </DialogDescription>
          </div>
        </div>
        <fieldset className="grid gap-2">
          <legend className="sr-only">Chọn chuyến đi</legend>
          {trips.map((t) => (
            <label key={t.token} className="flex min-h-11 cursor-pointer items-center gap-3 rounded-2xl border border-white/10 p-4 transition-all duration-200 hover:bg-muted/60 has-[:checked]:border-primary has-[:checked]:bg-secondary/70 has-[:checked]:ring-1 has-[:checked]:ring-primary">
              <input type="radio" name="trip" checked={chosen === t.token} onChange={() => setChosen(t.token)} className="size-5 shrink-0 accent-[hsl(var(--primary))]" />
              <span className="grid flex-1 gap-1">
                <span className="text-title-md">{t.name}</span>
                <span className="flex flex-wrap gap-x-3 text-xs text-muted-foreground">
                  <span className="inline-flex items-center gap-1"><MapPin className="size-3" />{t.destinationName}</span>
                  <span className="inline-flex items-center gap-1"><CalendarDays className="size-3" />{viDate(t.startDate)}</span>
                  {t.token === activeToken && <span className="font-semibold text-primary">Đang chọn</span>}
                  {!t.editCode && <span>Cần mã sửa</span>}
                </span>
              </span>
            </label>
          ))}
          <label className="flex min-h-11 cursor-pointer items-center gap-3 rounded-2xl border border-white/10 p-4 transition-all duration-200 hover:bg-muted/60 has-[:checked]:border-primary has-[:checked]:bg-secondary/70 has-[:checked]:ring-1 has-[:checked]:ring-primary">
            <input type="radio" name="trip" checked={chosen === 'new'} onChange={() => setChosen('new')} className="size-5 shrink-0 accent-[hsl(var(--primary))]" />
            <span className="flex items-center gap-2 text-title-md"><PlusCircle className="size-5 text-primary" /> Tạo chuyến mới{destination ? ` đi ${destination.displayName}` : ''}</span>
          </label>
        </fieldset>
        {chosen === 'new' && (
          <div className="grid gap-1.5">
            <Label htmlFor="trip-name">Tên chuyến (không bắt buộc)</Label>
            <Input id="trip-name" value={name} maxLength={120} onChange={(e) => setName(e.target.value)} placeholder={`Chuyến ${destination?.displayName ?? ''}`} />
          </div>
        )}
        {needCode && (
          <div className="grid gap-1.5">
            <Label htmlFor="trip-code">Mã sửa của chuyến này</Label>
            <Input id="trip-code" inputMode="numeric" maxLength={6} value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))} />
          </div>
        )}
        {pending?.kind === 'apply' && chosen !== 'new' && (
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" checked={replace} onChange={(e) => setReplace(e.target.checked)} className="size-4" />
            Thay các mục đã xếp ngày trước đó bằng lịch trình mới
          </label>
        )}
        <div className="grid gap-1.5">
          <Label htmlFor="author">Tên của bạn (để nhóm biết ai thêm)</Label>
          <Input id="author" value={author} maxLength={60} onChange={(e) => setAuthor(e.target.value)} placeholder="Ví dụ: Minh" />
        </div>
        <Button size="lg" onClick={submit} disabled={working || (needCode && code.length !== 6) || (chosen === 'new' && !destination)}>
          {working ? <Loader2 className="animate-spin" /> : <Check />} {chosen === 'new' ? 'Tạo chuyến và lưu' : 'Lưu vào chuyến này'}
        </Button>
      </DialogContent>
    </Dialog>
  );
}

/** Ngăn kéo chi phí: drawer dưới đáy trên điện thoại, Sheet bên phải trên máy tính. */
function CostDrawer({
  open,
  onOpenChange,
  trip,
  canEdit,
  mutations,
  onSwitch,
}: {
  open: boolean;
  onOpenChange: (o: boolean) => void;
  trip?: TripView;
  canEdit: boolean;
  mutations: ReturnType<typeof useTripMutations>;
  onSwitch: () => void;
}) {
  const desktop = useMediaQuery('(min-width: 768px)');
  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent side={desktop ? 'right' : 'bottom'}>
        <div className="flex items-start gap-3 pr-8">
          <span className="inline-flex size-10 shrink-0 items-center justify-center rounded-xl bg-secondary text-secondary-foreground" aria-hidden><Wallet className="size-5" /></span>
          <div className="grid gap-0.5">
          <DialogTitle>Chi phí dự kiến</DialogTitle>
          <DialogDescription>{trip ? `${trip.name} · ${trip.people} người · ${trip.nights} đêm` : 'Chưa chọn chuyến đi nào.'}</DialogDescription>
          </div>
        </div>
        {!trip ? (
          <Button onClick={onSwitch}><PlusCircle /> Chọn hoặc tạo chuyến đi</Button>
        ) : (
          <>
            <CostSummaryBlock trip={trip} />
            <ul className="grid divide-y">
              {trip.items.length === 0 && <li className="py-3 text-sm text-muted-foreground">Chưa có mục nào. Bấm "Lưu vào chuyến" trên các thẻ để thêm.</li>}
              {trip.items.map((i) => {
                const look = itemTile(i.itemType);
                const Icon = look.icon;
                const st = i.status ?? 'CONFIRMED';
                const excluded = st === 'OPTION' || st === 'SKIPPED';
                return (
                <li key={i.id} className="py-3">
                  <div className="flex items-start justify-between gap-3">
                    <span className={`inline-flex size-10 shrink-0 items-center justify-center rounded-xl ${look.tile}`} aria-hidden><Icon className="size-5" /></span>
                    <div className="min-w-0 flex-1">
                      <p className={`truncate text-title-md ${st === 'SKIPPED' ? 'line-through opacity-60' : ''}`}>{i.name}</p>
                      <p className="text-xs text-muted-foreground">
                        {ITEM_TYPE_LABEL[i.itemType]}
                        {st !== 'CONFIRMED' ? ` · ${ITEM_STATUS_LABEL[st]}` : ''}
                        {i.dayIndex ? ` · Ngày ${i.dayIndex}` : ''} {i.addedBy ? `· ${i.addedBy}` : ''}
                      </p>
                    </div>
                    <span className={`whitespace-nowrap text-sm font-semibold tabular-nums ${excluded ? 'text-muted-foreground line-through' : ''}`}>
                      {i.lineTotal != null ? vnd(i.lineTotal) : <Badge variant="warn">Chưa có giá</Badge>}
                    </span>
                  </div>
                  {canEdit && (
                    <div className="mt-2 flex flex-wrap items-end gap-2 pl-[3.25rem]">
                      <label className="grid gap-1 text-xs">
                        Đơn giá ({COST_BASIS_LABEL[i.costBasis]})
                        <Input
                          className="min-h-9 w-32"
                          inputMode="numeric"
                          defaultValue={i.estCostVnd ?? ''}
                          onBlur={(e) => {
                            const v = e.target.value.replace(/\D/g, '');
                            const n = v ? Number(v) : undefined;
                            if (n !== i.estCostVnd) mutations.update.mutate({ id: i.id, body: n == null ? { clearCost: true } : { estCostVnd: n } });
                          }}
                        />
                      </label>
                      <label className="grid gap-1 text-xs">
                        Số lượng
                        <Input
                          className="min-h-9 w-20"
                          type="number"
                          min={1}
                          max={1000}
                          defaultValue={i.quantity}
                          onBlur={(e) => {
                            const n = Math.max(1, Math.min(1000, Number(e.target.value) || 1));
                            if (n !== i.quantity) mutations.update.mutate({ id: i.id, body: { quantity: n } });
                          }}
                        />
                      </label>
                      <Button size="icon" variant="ghost" aria-label={`Xóa ${i.name}`} onClick={() => mutations.remove.mutate(i.id)}>
                        <Trash2 />
                      </Button>
                    </div>
                  )}
                </li>
                );
              })}
            </ul>
            {trip.cost.missingPrice > 0 && (
              <p className="flex items-center gap-1.5 text-sm text-muted-foreground"><Info className="size-4 shrink-0 text-amber-600" /> {trip.cost.missingPrice} mục chưa có giá, chưa tính vào tổng</p>
            )}
            <div className="mt-auto grid gap-2 sm:grid-cols-[1fr_auto]">
              <Button size="lg" asChild>
                <Link to={`/t/${trip.shareToken}`}>Mở trang chuyến đi <ArrowRight /></Link>
              </Button>
              <Button size="lg" variant="outline" onClick={onSwitch}>Đổi chuyến</Button>
            </div>
          </>
        )}
      </SheetContent>
    </Sheet>
  );
}

/** Có mục nhưng chưa mục nào có giá: hiện "Chưa có giá" thay vì 0 ₫. */
const noPriceYet = (c: TripView['cost']) => c.total === 0 && c.missingPrice > 0;

export function CostSummaryBlock({ trip, title }: { trip: TripView; title?: boolean }) {
  const c = trip.cost;
  const optionCount = c.optionCount ?? 0;
  const skippedCount = c.skippedCount ?? 0;
  return (
    <section className="grid gap-4" aria-label="Tổng chi phí">
      {title && (
        <div className="flex items-center justify-between gap-2">
          <h2 className="text-headline-md">Tổng quan chi phí</h2>
          <span className="inline-flex size-9 items-center justify-center rounded-xl bg-secondary text-primary" aria-hidden>
            <Wallet className="size-4" />
          </span>
        </div>
      )}
      <div className="rounded-2xl border border-emerald-500/25 bg-gradient-to-br from-emerald-950/60 via-secondary/50 to-card p-4 sm:p-5">
        <p className="text-xs font-semibold text-emerald-200">Tổng chi phí dự kiến (đã chốt & đã đi)</p>
        <p className="mt-1 font-display text-[1.75rem] font-bold leading-9 text-white tabular-nums">{noPriceYet(c) ? 'Chưa có giá' : vnd(c.total)}</p>
        <p className="mt-1 text-sm font-semibold text-primary tabular-nums">
          {noPriceYet(c) ? 'Nhập đơn giá cho từng mục để tính tổng' : `${vnd(c.perPerson)} / người (${c.people} người)`}
        </p>
      </div>
      {(optionCount > 0 || skippedCount > 0) && (
        <div className="flex flex-wrap gap-1.5 text-xs">
          {optionCount > 0 && <Badge variant="warn">{optionCount} đang cân nhắc (chưa cộng)</Badge>}
          {skippedCount > 0 && <Badge variant="outline">{skippedCount} bỏ qua</Badge>}
        </div>
      )}
      {c.lines.length > 0 && (
        <div className="grid gap-2">
          <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Phân bổ theo hạng mục</p>
          <ul className="grid gap-2.5 text-sm">
            {c.lines.map((l) => {
              const pct = c.total > 0 ? Math.max(4, Math.round((l.amount / c.total) * 100)) : 0;
              return (
                <li key={l.key} className="grid gap-1">
                  <div className="flex justify-between gap-2">
                    <span className="text-muted-foreground">{l.label} ({l.itemCount})</span>
                    <span className="font-semibold tabular-nums">{vnd(l.amount)}</span>
                  </div>
                  <div className="h-1.5 overflow-hidden rounded-full bg-muted">
                    <div className="h-full rounded-full bg-primary/75" style={{ width: `${pct}%` }} />
                  </div>
                </li>
              );
            })}
          </ul>
        </div>
      )}
      <p className="text-xs leading-relaxed text-muted-foreground">
        Chỉ tính các mục Đã chốt và Đã đi.{c.remainder !== 0 && ` Chênh ${vnd(Math.abs(c.remainder))} do làm tròn đến 1.000 ₫.`}
        {c.missingPrice > 0 && ` ${c.missingPrice} mục chưa có giá, chưa tính vào tổng.`}
      </p>
    </section>
  );
}

/** Thanh nổi tóm tắt chi phí & bình quân mỗi người, mở Sheet mượt từ đáy trên mobile. */
export function CartButton() {
  const { trip, openDrawer } = useTripCart();
  return (
    <Button
      size="lg"
      className="no-print fixed bottom-3 right-3 z-30 h-auto min-h-12 max-w-[calc(100vw-24px)] truncate rounded-full border border-white/15 bg-primary px-4 py-2 shadow-lg hover:bg-primary-hover sm:bottom-4 sm:right-4 sm:min-h-14 sm:px-5 sm:py-2.5"
      onClick={openDrawer}
    >
      <Wallet className="!size-5 shrink-0" />
      <span className="grid min-w-0 text-left leading-tight">
        <span className="truncate text-sm font-bold">
          {!trip ? 'Chi phí chuyến đi' : noPriceYet(trip.cost) ? 'Chưa có giá' : vnd(trip.cost.total)}
        </span>
        {trip && (
          <span className="truncate text-[11px] font-medium tabular-nums opacity-90">
            {trip.items.length} mục{!noPriceYet(trip.cost) && ` · ≈ ${vnd(trip.cost.perPerson)}/người`}
          </span>
        )}
      </span>
    </Button>
  );
}
