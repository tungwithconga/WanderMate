import { useState } from 'react';
import { toast } from 'sonner';
import {
  Check,
  ChevronDown,
  ChevronUp,
  CloudRain,
  Copy,
  ExternalLink,
  Heart,
  Map as MapIcon,
  Phone,
  Receipt,
  Ticket,
  Trash2,
  Users,
} from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input, Select } from '@/components/ui/input';
import { itemTile } from '@/components/category';
import {
  BOOKING_STATUSES,
  BOOKING_STATUS_LABEL,
  COST_BASIS_LABEL,
  ITEM_STATUSES,
  ITEM_STATUS_LABEL,
  ITEM_TYPE_LABEL,
  SLOT_LABEL,
  SLOTS,
} from '@/lib/labels';
import { addDays, mapsUrl, safeExternalUrl, vnd } from '@/lib/format';
import { buildStayBookingLinks } from '@/utils/bookingLinks';
import { cn } from '@/lib/utils';
import type { useTripMutations } from '@/hooks/useTrip';
import type {
  BookingStatus,
  CostBasis,
  GroupMember,
  ItemStatus,
  Slot,
  TripItemView,
  TripView,
} from '@/types/api';

type Mut = ReturnType<typeof useTripMutations>;

const STATUS_STYLE: Record<ItemStatus, string> = {
  OPTION: 'border-amber-400/30 bg-amber-500/15 text-amber-200',
  CONFIRMED: 'border-emerald-400/30 bg-emerald-500/15 text-emerald-200',
  DONE: 'border-teal-400/30 bg-teal-500/15 text-teal-200',
  SKIPPED: 'border-white/15 bg-white/10 text-slate-300',
};

const CARD_ACCENT: Record<ItemStatus, string> = {
  OPTION: 'border-dashed border-amber-400/35 bg-amber-500/10',
  CONFIRMED: 'border-white/10 bg-card',
  DONE: 'border-emerald-500/25 bg-emerald-950/35',
  SKIPPED: 'border-white/10 bg-muted/40 opacity-70',
};

const BOOKING_STYLE: Record<BookingStatus, string> = {
  UNBOOKED: 'border-amber-400/30 bg-amber-500/15 text-amber-200',
  DEPOSITED: 'border-teal-400/30 bg-teal-500/15 text-teal-200',
  BOOKED: 'border-emerald-400/30 bg-emerald-500/15 text-emerald-200',
};

async function copyCode(text: string) {
  try {
    await navigator.clipboard.writeText(text);
    toast.success('Đã sao chép mã đặt chỗ');
  } catch {
    toast.error('Không sao chép được: ' + text);
  }
}

export function TripItemCard({
  item,
  trip,
  canEdit,
  m,
  voters,
  me,
  onVote,
  groupMembers,
  recordedAmount,
  onRecordExpense,
  rainyDay,
  onSuggestIndoor,
}: {
  item: TripItemView;
  trip: TripView;
  canEdit: boolean;
  m: Mut;
  voters: string[];
  me: string;
  onVote: () => void;
  groupMembers: GroupMember[];
  recordedAmount?: number;
  onRecordExpense?: (item: TripItemView) => void;
  rainyDay?: boolean;
  onSuggestIndoor?: (item: TripItemView) => void;
}) {
  const status: ItemStatus = item.status ?? 'CONFIRMED';
  const participants = item.participantNames ?? [];
  const liked = !!me.trim() && voters.some((v) => v.toLowerCase() === me.trim().toLowerCase());
  // Không gửi expectedVersion cho thao tác trên từng mục để giảm xung đột 409 khi nhiều người dùng cùng lúc
  const upd = (body: Parameters<Mut['update']['mutate']>[0]['body']) => m.update.mutate({ id: item.id, body });
  const look = itemTile(item.itemType);
  const Icon = look.icon;
  const ticketHref = safeExternalUrl(item.ticketUrl);

  const [showDetails, setShowDetails] = useState(false);
  const [phoneInput, setPhoneInput] = useState(item.phone ?? '');
  const [codeInput, setCodeInput] = useState(item.bookingCode ?? '');
  const [urlInput, setUrlInput] = useState(item.ticketUrl ?? '');
  const [noteInput, setNoteInput] = useState(item.note ?? '');

  const isExcluded = status === 'OPTION' || status === 'SKIPPED';
  const hasPracticalInfo = !!(item.phone || item.bookingStatus || item.bookingCode || ticketHref || participants.length);
  const stayLinks =
    item.itemType === 'STAY'
      ? buildStayBookingLinks({
          placeName: item.name,
          destinationName: trip.destinationName,
          checkIn: trip.startDate,
          checkOut: addDays(trip.startDate, trip.nights),
          guests: trip.people,
        })
      : null;

  const savePractical = () => {
    const trimmedUrl = urlInput.trim();
    if (trimmedUrl && !safeExternalUrl(trimmedUrl)) {
      toast.error('Liên kết vé/đặt chỗ phải bắt đầu bằng http:// hoặc https://');
      return;
    }
    upd({
      phone: phoneInput.trim(),
      bookingCode: codeInput.trim(),
      ticketUrl: trimmedUrl,
      note: noteInput.trim(),
    });
    toast.success('Đã lưu thông tin điểm dừng');
  };

  const toggleParticipant = (name: string) => {
    const exists = participants.some((p) => p.toLowerCase() === name.toLowerCase());
    const next = exists
      ? participants.filter((p) => p.toLowerCase() !== name.toLowerCase())
      : [...participants, name];
    upd({ participantNames: next });
  };

  return (
    <div
      className={cn(
        'w-full min-w-0 overflow-hidden rounded-2xl border p-3.5 shadow-sm transition-all duration-200 sm:p-4',
        CARD_ACCENT[status],
      )}
    >
      <div className="flex flex-wrap items-start gap-x-3 gap-y-2">
        <span className={`inline-flex size-11 shrink-0 items-center justify-center rounded-xl ${look.tile}`} aria-hidden>
          <Icon className="size-5" />
        </span>
        <div className="min-w-0 flex-1 basis-44">
          <div className="flex flex-wrap items-center gap-1.5">
            <p className={cn('text-title-md', status === 'SKIPPED' && 'line-through')}>{item.name}</p>
            {!canEdit && (
              <span className={cn('inline-flex items-center rounded-full border px-2 py-0.5 text-[11px] font-semibold', STATUS_STYLE[status])}>
                {ITEM_STATUS_LABEL[status]}
              </span>
            )}
          </div>
          <p className="text-xs text-muted-foreground">
            {ITEM_TYPE_LABEL[item.itemType]}
            {item.estCostVnd != null &&
              ` · ${vnd(item.estCostVnd)} ${COST_BASIS_LABEL[item.costBasis]}${item.quantity > 1 ? ` × ${item.quantity}` : ''}`}
            {item.addedBy && ` · ${item.addedBy} thêm`}
          </p>
          {item.note && <p className="mt-1 text-sm">{item.note}</p>}

          {hasPracticalInfo && (
            <div className="mt-2 flex flex-wrap items-center gap-1.5 text-xs">
              {item.bookingStatus && (
                <span className={cn('inline-flex items-center rounded-full border px-2.5 py-0.5 font-semibold', BOOKING_STYLE[item.bookingStatus])}>
                  {BOOKING_STATUS_LABEL[item.bookingStatus]}
                </span>
              )}
              {item.bookingCode && (
                <button
                  type="button"
                  onClick={() => copyCode(item.bookingCode!)}
                  title="Chạm để sao chép mã đặt chỗ"
                  className="inline-flex min-h-7 items-center gap-1 rounded-full border bg-card px-2.5 font-mono font-semibold hover:bg-muted"
                >
                  <Ticket className="size-3 text-primary" aria-hidden />
                  {item.bookingCode}
                  <Copy className="size-3 text-muted-foreground" aria-hidden />
                </button>
              )}
              {item.phone && (
                <a
                  href={`tel:${item.phone.replace(/\s+/g, '')}`}
                  className="inline-flex min-h-7 items-center gap-1 rounded-full border bg-card px-2.5 font-semibold text-primary hover:bg-muted"
                >
                  <Phone className="size-3" aria-hidden /> {item.phone}
                </a>
              )}
              {ticketHref && (
                <a
                  href={ticketHref}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex min-h-7 items-center gap-1 rounded-full border bg-card px-2.5 font-semibold text-primary hover:bg-muted"
                >
                  <ExternalLink className="size-3" aria-hidden /> Link vé
                </a>
              )}
              {participants.length > 0 && (
                <span className="inline-flex min-h-7 items-center gap-1 rounded-full border bg-muted/60 px-2.5 text-muted-foreground">
                  <Users className="size-3" aria-hidden />
                  {participants.length} người: {participants.slice(0, 3).join(', ')}
                  {participants.length > 3 ? ` +${participants.length - 3}` : ''}
                </span>
              )}
              {recordedAmount != null && recordedAmount > 0 && (
                <span className="inline-flex min-h-7 items-center gap-1 rounded-full border border-emerald-400/30 bg-emerald-500/15 px-2.5 font-semibold text-emerald-200">
                  <Receipt className="size-3" aria-hidden /> Đã chi {vnd(recordedAmount)}
                </span>
              )}
            </div>
          )}
          {!hasPracticalInfo && recordedAmount != null && recordedAmount > 0 && (
            <div className="mt-2 flex flex-wrap items-center gap-1.5 text-xs">
              <span className="inline-flex min-h-7 items-center gap-1 rounded-full border border-emerald-400/30 bg-emerald-500/15 px-2.5 font-semibold text-emerald-200">
                <Receipt className="size-3" aria-hidden /> Đã chi {vnd(recordedAmount)}
              </span>
            </div>
          )}
        </div>

        <div className="ml-auto flex items-center gap-1">
          {(canEdit || voters.length > 0) && (
            <button
              type="button"
              disabled={!canEdit}
              onClick={onVote}
              aria-pressed={liked}
              aria-label={`${liked ? 'Bỏ thích' : 'Thích'} ${item.name}, ${voters.length} lượt thích`}
              title={voters.length ? `Thích: ${voters.join(', ')}` : 'Chưa ai thích'}
              className={`no-print inline-flex min-h-9 items-center gap-1 rounded-full px-2.5 text-sm font-semibold tabular-nums transition-all duration-200 active:scale-95 disabled:cursor-default ${
                liked ? 'bg-orange-500/15 text-orange-300 ring-1 ring-inset ring-orange-400/25' : 'text-slate-400 hover:bg-muted'
              }`}
            >
              <Heart className={`size-4 ${liked ? 'fill-current' : ''}`} /> {voters.length || ''}
            </button>
          )}
          <div className="text-right">
            <span
              className={cn(
                'whitespace-nowrap font-semibold tabular-nums',
                isExcluded && 'text-muted-foreground line-through',
              )}
            >
              {item.lineTotal != null ? vnd(item.lineTotal) : <Badge variant="warn">Chưa có giá</Badge>}
            </span>
            {status === 'OPTION' && item.lineTotal != null && (
              <p className="text-[11px] text-amber-300">Chưa tính tổng</p>
            )}
          </div>
          {(item.lat != null || item.placeId) && (
            <Button size="icon" variant="ghost" asChild aria-label={`Bản đồ ${item.name}`}>
              <a href={mapsUrl(item.name, item.lat, item.lon)} target="_blank" rel="noopener noreferrer">
                <MapIcon />
              </a>
            </Button>
          )}
          {canEdit && (
            <Button size="icon" variant="ghost" className="no-print" aria-label={`Xóa ${item.name}`} onClick={() => m.remove.mutate(item.id)}>
              <Trash2 />
            </Button>
          )}
        </div>
      </div>

      {/* Deep-link kiểm tra phòng trống & đối chiếu giá cho chỗ ở */}
      {stayLinks && (
        <div className="no-print mt-3 flex flex-wrap items-center gap-2 border-t border-white/10 pt-3">
          <Button size="sm" className="min-h-9" asChild>
            <a
              href={stayLinks.booking}
              target="_blank"
              rel="noopener noreferrer"
              title="Mở Booking.com với ngày nhận/trả phòng và số người của chuyến đi"
            >
              Xem phòng trống <ExternalLink className="size-3.5" aria-hidden />
            </a>
          </Button>
          <div className="flex flex-wrap items-center gap-1.5 text-xs text-slate-400">
            <span>Đối chiếu:</span>
            <a
              href={stayLinks.agoda}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex min-h-8 items-center gap-1 rounded-full border border-white/15 bg-white/5 px-2.5 font-semibold text-slate-200 transition-colors hover:border-primary/40 hover:bg-white/10 hover:text-white"
            >
              Agoda <ExternalLink className="size-3" aria-hidden />
            </a>
            <a
              href={stayLinks.googleHotels}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex min-h-8 items-center gap-1 rounded-full border border-white/15 bg-white/5 px-2.5 font-semibold text-slate-200 transition-colors hover:border-primary/40 hover:bg-white/10 hover:text-white"
            >
              Google Hotels <ExternalLink className="size-3" aria-hidden />
            </a>
          </div>
        </div>
      )}

      {/* Đổi nhanh trạng thái 1 chạm trên mobile */}
      {canEdit && (
        <div className="no-print mt-3 flex flex-wrap items-center justify-between gap-2 border-t pt-3">
          <div className="flex flex-wrap gap-1.5" role="group" aria-label={`Trạng thái ${item.name}`}>
            {ITEM_STATUSES.map((st) => {
              const active = status === st;
              return (
                <button
                  key={st}
                  type="button"
                  aria-pressed={active}
                  onClick={() => st !== status && upd({ status: st })}
                  className={cn(
                    'inline-flex min-h-9 items-center gap-1 rounded-full border px-2.5 text-xs font-semibold transition-all duration-200 active:scale-[0.97]',
                    active ? STATUS_STYLE[st] : 'border-transparent bg-muted/60 text-muted-foreground hover:bg-muted hover:text-foreground',
                  )}
                >
                  {active && <Check className="size-3" aria-hidden />}
                  {ITEM_STATUS_LABEL[st]}
                </button>
              );
            })}
          </div>
          <div className="flex flex-wrap items-center gap-1">
            {onSuggestIndoor && item.lat != null && item.lon != null && (
              <Button
                type="button"
                size="sm"
                variant={rainyDay ? 'accent' : 'outline'}
                className="h-9 text-xs"
                onClick={() => onSuggestIndoor(item)}
              >
                <CloudRain className="size-3.5" /> Đổi điểm trong nhà
              </Button>
            )}
            {onRecordExpense && (
              <Button
                type="button"
                size="sm"
                variant="soft"
                className="h-9 text-xs"
                onClick={() => onRecordExpense(item)}
              >
                <Receipt className="size-3.5" /> Ghi nhận đã chi
              </Button>
            )}
            <Button
              type="button"
              size="sm"
              variant="ghost"
              className="h-9 text-xs"
              onClick={() => {
                if (!showDetails) {
                  setPhoneInput(item.phone ?? '');
                  setCodeInput(item.bookingCode ?? '');
                  setUrlInput(item.ticketUrl ?? '');
                  setNoteInput(item.note ?? '');
                }
                setShowDetails((v) => !v);
              }}
            >
              {showDetails ? <ChevronUp className="size-3.5" /> : <ChevronDown className="size-3.5" />}
              Đặt chỗ & SĐT
            </Button>
          </div>
        </div>
      )}

      {/* Chỉnh sửa thông tin thực chiến */}
      {canEdit && showDetails && (
        <div className="no-print mt-3 grid gap-3 rounded-xl border bg-muted/30 p-3">
          <div className="grid gap-2 sm:grid-cols-2">
            <label className="grid gap-1 text-xs font-semibold text-muted-foreground">
              Trạng thái đặt chỗ
              <Select
                className="min-h-10 w-full bg-card"
                value={item.bookingStatus ?? ''}
                onChange={(e) =>
                  e.target.value
                    ? upd({ bookingStatus: e.target.value as BookingStatus })
                    : upd({ clearBookingStatus: true })
                }
              >
                <option value="">Không áp dụng</option>
                {BOOKING_STATUSES.map((b) => (
                  <option key={b} value={b}>
                    {BOOKING_STATUS_LABEL[b]}
                  </option>
                ))}
              </Select>
            </label>
            <label className="grid gap-1 text-xs font-semibold text-muted-foreground">
              Mã đặt chỗ / phòng
              <Input
                className="min-h-10 bg-card"
                placeholder="VD: BK-2026"
                maxLength={80}
                value={codeInput}
                onChange={(e) => setCodeInput(e.target.value)}
              />
            </label>
            <label className="grid gap-1 text-xs font-semibold text-muted-foreground">
              SĐT liên hệ
              <Input
                className="min-h-10 bg-card"
                type="tel"
                placeholder="VD: 0901 234 567"
                maxLength={30}
                value={phoneInput}
                onChange={(e) => setPhoneInput(e.target.value)}
              />
            </label>
            <label className="grid gap-1 text-xs font-semibold text-muted-foreground">
              Link vé / đặt chỗ (http/https)
              <Input
                className="min-h-10 bg-card"
                type="url"
                placeholder="https://..."
                maxLength={500}
                value={urlInput}
                onChange={(e) => setUrlInput(e.target.value)}
              />
            </label>
            <label className="grid gap-1 text-xs font-semibold text-muted-foreground sm:col-span-2">
              Ghi chú
              <Input
                className="min-h-10 bg-card"
                placeholder="Giờ check-in, lưu ý đặc biệt…"
                maxLength={500}
                value={noteInput}
                onChange={(e) => setNoteInput(e.target.value)}
              />
            </label>
          </div>

          {groupMembers.length > 0 && (
            <div className="grid gap-1.5">
              <div className="flex items-center justify-between gap-2">
                <span className="text-xs font-semibold text-muted-foreground">
                  Thành viên tham gia ({participants.length ? `${participants.length} người` : 'Cả đoàn'})
                </span>
                {participants.length > 0 && (
                  <button
                    type="button"
                    className="text-xs font-semibold text-primary hover:underline"
                    onClick={() => upd({ participantNames: [] })}
                  >
                    Đặt lại cả đoàn
                  </button>
                )}
              </div>
              <div className="flex flex-wrap gap-1.5">
                {groupMembers.map((gm) => {
                  const on = participants.some((p) => p.toLowerCase() === gm.name.toLowerCase());
                  return (
                    <button
                      key={gm.id}
                      type="button"
                      aria-pressed={on}
                      onClick={() => toggleParticipant(gm.name)}
                      className={cn(
                        'inline-flex min-h-8 items-center rounded-full border px-2.5 text-xs font-semibold transition-colors',
                        on ? 'border-primary bg-secondary text-secondary-foreground' : 'bg-card text-muted-foreground hover:bg-muted',
                      )}
                    >
                      {gm.name}
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          <div className="flex justify-end">
            <Button type="button" size="sm" onClick={savePractical} disabled={m.update.isPending}>
              <Check className="size-3.5" /> Lưu thông tin
            </Button>
          </div>
        </div>
      )}

      {canEdit && (
        <div className="no-print mt-3 grid grid-cols-2 gap-2 border-t pt-3 sm:grid-cols-3 xl:grid-cols-5">
          <label className="grid gap-1 text-xs font-semibold text-muted-foreground">
            Ngày
            <Select
              className="min-h-10 w-full"
              value={item.dayIndex ?? ''}
              onChange={(e) =>
                e.target.value ? upd({ dayIndex: Number(e.target.value), slot: item.slot ?? 'MORNING' }) : upd({ unschedule: true })
              }
            >
              <option value="">Chưa xếp</option>
              {Array.from({ length: trip.nights + 1 }, (_, i) => (
                <option key={i} value={i + 1}>
                  Ngày {i + 1}
                </option>
              ))}
            </Select>
          </label>
          {item.dayIndex && (
            <label className="grid gap-1 text-xs font-semibold text-muted-foreground">
              Buổi
              <Select className="min-h-10 w-full" value={item.slot ?? 'MORNING'} onChange={(e) => upd({ slot: e.target.value as Slot })}>
                {SLOTS.map((s) => (
                  <option key={s} value={s}>
                    {SLOT_LABEL[s]}
                  </option>
                ))}
              </Select>
            </label>
          )}
          <label className="grid gap-1 text-xs font-semibold text-muted-foreground">
            Đơn giá (₫)
            <Input
              className="min-h-10 w-full"
              inputMode="numeric"
              defaultValue={item.estCostVnd ?? ''}
              onBlur={(e) => {
                const v = e.target.value.replace(/\D/g, '');
                const n = v ? Number(v) : undefined;
                if (n !== item.estCostVnd) upd(n == null ? { clearCost: true } : { estCostVnd: n });
              }}
            />
          </label>
          <label className="grid gap-1 text-xs font-semibold text-muted-foreground">
            Tính theo
            <Select className="min-h-10 w-full" value={item.costBasis} onChange={(e) => upd({ costBasis: e.target.value as CostBasis })}>
              {(Object.keys(COST_BASIS_LABEL) as CostBasis[]).map((b) => (
                <option key={b} value={b}>
                  {COST_BASIS_LABEL[b]}
                </option>
              ))}
            </Select>
          </label>
          <label className="grid gap-1 text-xs font-semibold text-muted-foreground">
            SL
            <Input
              className="min-h-10 w-full"
              type="number"
              min={1}
              max={1000}
              defaultValue={item.quantity}
              onBlur={(e) => {
                const n = Math.max(1, Math.min(1000, Number(e.target.value) || 1));
                if (n !== item.quantity) upd({ quantity: n });
              }}
            />
          </label>
        </div>
      )}
    </div>
  );
}
