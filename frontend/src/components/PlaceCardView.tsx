import type { ReactNode } from 'react';
import {
  Award,
  Banknote,
  BookmarkPlus,
  Check,
  Clock,
  Globe,
  Info,
  Map as MapIcon,
  MapPin,
  Navigation,
  Sparkles,
  Sunrise,
  Ticket,
  Utensils,
  type LucideIcon,
} from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { useTripCart } from '@/components/TripCart';
import { CAT_TILE } from '@/components/category';
import { CATEGORY_TO_ITEM, FACILITY_LABEL, subLabel } from '@/lib/labels';
import { hm, priceRange, reviewsUrl, safeUrl } from '@/lib/format';
import type { AddItemRequest, FoodNote, GoldenHour, PlaceCard } from '@/types/api';

function Missing() {
  return <span className="italic text-muted-foreground/80">chưa có thông tin</span>;
}

function MetaRow({ icon: Icon, label, children }: { icon: LucideIcon; label: string; children: ReactNode }) {
  return (
    <div className="flex items-start justify-between gap-3 text-sm">
      <dt className="inline-flex shrink-0 items-center gap-1.5 text-xs font-medium text-muted-foreground">
        <Icon className="size-3.5 shrink-0 text-muted-foreground/80" aria-hidden />
        {label}
      </dt>
      <dd className="min-w-0 text-right text-xs leading-relaxed text-foreground sm:text-sm">{children}</dd>
    </div>
  );
}

/** Đổi một thẻ thành mục lưu vào chuyến đi, kèm giá gợi ý (nếu có) để nhóm tự sửa. */
export function toTripItem(card: PlaceCard, note: FoodNote | undefined, people: number): AddItemRequest {
  const p = card.place;
  const base: AddItemRequest = {
    itemType: CATEGORY_TO_ITEM[p.category],
    placeId: p.id,
    name: p.name,
    lat: p.lat,
    lon: p.lon,
    phone: p.phone,
    snapshot: { place: p, priceRange: card.priceRange, mustTryDish: note?.mustTryDish ?? card.mustTryDish },
  };
  if (p.category === 'STAY' && card.priceRange) {
    return {
      ...base,
      estCostVnd: Math.round((card.priceRange.min + card.priceRange.max) / 2 / 1000) * 1000,
      costBasis: 'PER_NIGHT',
      quantity: Math.max(1, Math.ceil(people / 2)),
    };
  }
  if ((p.category === 'FOOD' || p.category === 'CAFE') && note?.pricePerPersonMin != null) {
    const max = note.pricePerPersonMax ?? note.pricePerPersonMin;
    return {
      ...base,
      estCostVnd: Math.round((note.pricePerPersonMin + max) / 2 / 1000) * 1000,
      costBasis: 'PER_PERSON',
      note: note.mustTryDish ? `Món nên thử: ${note.mustTryDish}` : undefined,
    };
  }
  return { ...base, costBasis: p.category === 'FOOD' || p.category === 'CAFE' ? 'PER_PERSON' : 'PER_GROUP' };
}

/**
 * Thẻ địa điểm phong cách editorial: tôn trọng dữ liệu OSM (không khung ảnh giả, không sao bịa).
 */
export function PlaceCardView({
  card,
  note,
  golden,
  people,
}: {
  card: PlaceCard;
  note?: FoodNote;
  golden?: GoldenHour;
  people: number;
}) {
  const { save, isSaved } = useTripCart();
  const p = card.place;
  const cat = CAT_TILE[p.category];
  const Icon = cat.icon;
  const saved = isSaved(p.id);
  const ai = !!note || card.aiGenerated;
  const dish = note?.mustTryDish ?? card.mustTryDish;
  const site = safeUrl(p.website);
  const booking = safeUrl(card.bookingUrl);
  const sub = subLabel(p.subCategory);

  const mapLink = (
    <Button variant="outline" size="sm" className="min-h-10 w-full" asChild>
      <a href={reviewsUrl(p.name, p.lat, p.lon)} target="_blank" rel="noopener noreferrer" title="Xem vị trí, ảnh và điểm đánh giá trên Google Maps">
        <MapIcon /> Xem đánh giá
      </a>
    </Button>
  );

  return (
    <Card className="flex h-full flex-col gap-3.5 p-4 sm:p-5 sm:hover:-translate-y-0.5 sm:hover:shadow-md">
      {/* Header gọn không ảnh giả: icon danh mục pastel góc trái + tiêu đề 2 dòng + khoảng cách */}
      <div className="flex items-start gap-3">
        <span className={`inline-flex size-12 shrink-0 items-center justify-center rounded-xl ${cat.tile}`} aria-hidden>
          <Icon className="size-5" />
        </span>
        <div className="min-w-0 flex-1">
          <h3 className="line-clamp-2 text-title-md leading-snug text-foreground" title={p.name}>
            {p.name}
          </h3>
          <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-muted-foreground">
            {sub && <span className="font-medium text-foreground/80">{sub}</span>}
            {sub && <span aria-hidden>·</span>}
            <span className="inline-flex items-center gap-1 whitespace-nowrap font-medium tabular-nums">
              <Navigation className="size-3 text-primary" aria-hidden /> {p.distanceToCenterKm} km tới trung tâm
            </span>
          </div>
        </div>
      </div>

      {(p.source === 'demo' || ai || p.wikidata) && (
        <div className="flex flex-wrap gap-1.5">
          {p.wikidata && (
            <Badge variant="soft" title="Có trang Wikipedia/Wikidata: nơi được nhiều người biết. Đây không phải điểm đánh giá sao.">
              <Award className="size-3" /> Nổi bật
            </Badge>
          )}
          {p.source === 'demo' && <Badge variant="warn">Chế độ demo</Badge>}
          {ai && (
            <Badge variant="ai">
              <Sparkles className="size-3" /> AI gợi ý
            </Badge>
          )}
        </div>
      )}

      <dl className="grid gap-2 border-t border-black/[0.06] pt-3 dark:border-white/[0.08]">
        {p.category === 'STAY' && (
          <>
            <MetaRow icon={Banknote} label="Giá/đêm">
              {card.priceRange ? (
                <span className="font-semibold tabular-nums">
                  {priceRange(card.priceRange.min, card.priceRange.max, card.priceRange.unit)}{' '}
                  <span className="font-normal text-muted-foreground">(tham khảo)</span>
                </span>
              ) : (
                <Missing />
              )}
            </MetaRow>
            <MetaRow icon={Info} label="Tiện ích">
              {p.facilities.length ? p.facilities.map((f) => FACILITY_LABEL[f] ?? f).join(', ') : <Missing />}
            </MetaRow>
          </>
        )}
        {(p.category === 'FOOD' || p.category === 'CAFE') && (
          <>
            <MetaRow icon={Utensils} label="Món nên thử">
              {dish ?? (p.cuisine ? `Ẩm thực: ${p.cuisine}` : <Missing />)}
            </MetaRow>
            <MetaRow icon={Banknote} label="Giá/người">
              {note?.pricePerPersonMin != null ? (
                <span className="font-semibold tabular-nums">
                  {priceRange(note.pricePerPersonMin, note.pricePerPersonMax)}{' '}
                  <span className="font-normal text-muted-foreground">(tham khảo)</span>
                </span>
              ) : (
                <Missing />
              )}
            </MetaRow>
            <MetaRow icon={Clock} label="Giờ mở cửa">
              <span className="tabular-nums">{p.openingHours ?? <Missing />}</span>
            </MetaRow>
          </>
        )}
        {p.category === 'SPOT' && (
          <>
            <MetaRow icon={Sunrise} label="Giờ ảnh đẹp">
              {golden ? (
                <span className="font-medium text-amber-800 tabular-nums dark:text-amber-300">
                  {hm(golden.morningStart)}–{hm(golden.morningEnd)} · {hm(golden.eveningStart)}–{hm(golden.eveningEnd)}
                  {golden.estimated && <span className="font-normal text-muted-foreground"> (ước tính)</span>}
                </span>
              ) : (
                <Missing />
              )}
            </MetaRow>
            <MetaRow icon={Ticket} label="Giá vé">
              <Missing />
            </MetaRow>
            <MetaRow icon={Clock} label="Giờ mở cửa">
              <span className="tabular-nums">{p.openingHours ?? <Missing />}</span>
            </MetaRow>
          </>
        )}
        {p.category === 'SERVICE' && (
          <MetaRow icon={Clock} label="Giờ mở cửa">
            <span className="tabular-nums">{p.openingHours ?? <Missing />}</span>
          </MetaRow>
        )}
        <MetaRow icon={MapPin} label="Địa chỉ">
          {p.address ?? <Missing />}
        </MetaRow>
        {card.tip && (
          <MetaRow icon={Info} label="Lưu ý">
            {card.tip}
          </MetaRow>
        )}
      </dl>

      <div className="mt-auto grid grid-cols-2 gap-2 border-t border-black/[0.06] pt-3.5 dark:border-white/[0.08]">
        <Button
          size="sm"
          className="min-h-10 w-full"
          variant={saved ? 'soft' : 'accent'}
          disabled={saved}
          onClick={() => save(toTripItem(card, note, people))}
        >
          {saved ? <Check /> : <BookmarkPlus />} {saved ? 'Đã lưu' : 'Lưu vào chuyến'}
        </Button>
        {booking ? (
          <Button size="sm" className="min-h-10 w-full" asChild>
            <a href={booking} target="_blank" rel="noopener noreferrer">
              Xem phòng trống
            </a>
          </Button>
        ) : (
          mapLink
        )}
        {booking && <div className={site ? 'grid' : 'col-span-2 grid'}>{mapLink}</div>}
        {site && (
          <Button variant="outline" size="sm" className={`min-h-10 w-full ${booking ? '' : 'col-span-2'}`} asChild>
            <a href={site} target="_blank" rel="noopener noreferrer">
              <Globe /> Website
            </a>
          </Button>
        )}
      </div>
    </Card>
  );
}
