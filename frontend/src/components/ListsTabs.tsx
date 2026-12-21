import { useState } from 'react';
import { Award, Bike, Car, Bus, ExternalLink, Flag, Info, MapPin, Ticket, Wrench, type LucideIcon } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { PlaceCardView } from '@/components/PlaceCardView';
import { EmptyState } from '@/components/States';
import { FOOD_GROUP_LABEL } from '@/lib/labels';
import { priceRange, safeUrl } from '@/lib/format';
import type { FoodGroup, FoodNote, SuggestResponse } from '@/types/api';

const grid = 'grid gap-4 sm:grid-cols-2 lg:grid-cols-3 lg:gap-5';

// Icon và màu cho thẻ dịch vụ, chọn theo tên loại dịch vụ backend trả về
function serviceLook(kind: string): [LucideIcon, string] {
  const k = kind.toLowerCase();
  if (k.includes('xe máy')) return [Bike, 'bg-emerald-50 text-emerald-700 ring-1 ring-inset ring-emerald-700/10 dark:bg-emerald-950/60 dark:text-emerald-300'];
  if (k.includes('ô tô') || k.includes('oto')) return [Car, 'bg-indigo-50 text-indigo-700 ring-1 ring-inset ring-indigo-600/10 dark:bg-indigo-950/60 dark:text-indigo-300'];
  if (k.includes('tour')) return [Flag, 'bg-orange-50 text-orange-700 ring-1 ring-inset ring-orange-600/10 dark:bg-orange-950/60 dark:text-orange-300'];
  if (k.includes('vé')) return [Ticket, 'bg-amber-50 text-amber-800 ring-1 ring-inset ring-amber-600/15 dark:bg-amber-950/60 dark:text-amber-300'];
  if (k.includes('đưa đón') || k.includes('sân bay')) return [Bus, 'bg-teal-50 text-teal-700 ring-1 ring-inset ring-teal-700/10 dark:bg-teal-950/60 dark:text-teal-300'];
  return [Wrench, 'bg-stone-100 text-stone-700 ring-1 ring-inset ring-stone-500/10 dark:bg-stone-800 dark:text-stone-300'];
}

/** Lọc nơi "nổi bật": có trang Wikidata/Wikipedia trong dữ liệu bản đồ mở. Không phải điểm đánh giá sao. */
function NotableToggle({ on, onChange, count }: { on: boolean; onChange: (v: boolean) => void; count: number }) {
  return (
    <label className="inline-flex min-h-10 w-fit cursor-pointer items-center gap-2 rounded-full border border-black/[0.08] bg-card px-4 text-sm font-semibold text-muted-foreground shadow-sm transition-all duration-200 active:scale-[0.98] has-[:checked]:border-primary has-[:checked]:bg-secondary has-[:checked]:text-secondary-foreground has-[:focus-visible]:ring-2 has-[:focus-visible]:ring-ring dark:border-white/[0.1]"
      title="Nơi có trang Wikipedia/Wikidata, thường là địa điểm được nhiều người biết. Xem điểm đánh giá thật trên Google Maps.">
      <input type="checkbox" className="sr-only" checked={on} onChange={(e) => onChange(e.target.checked)} />
      <Award className="size-4" aria-hidden /> Chỉ nơi nổi bật ({count})
    </label>
  );
}

function SectionHead({ title, hint, count }: { title: string; hint?: string; count?: number }) {
  return (
    <div className="grid gap-1">
      <h2 className="text-headline-md md:text-headline-lg">{title}{count != null && <span className="ml-1 text-base font-normal text-muted-foreground">({count})</span>}</h2>
      {hint && <p className="flex items-start gap-1.5 text-sm text-muted-foreground"><Info className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden />{hint}</p>}
    </div>
  );
}

export function StaysTab({ data }: { data: SuggestResponse }) {
  const people = data.request.people;
  return (
    <div className="grid gap-10">
      <section className="grid gap-4">
        <div className="flex flex-wrap items-end justify-between gap-3">
          <SectionHead title="Chỗ ở" hint="Giá là khoảng tham khảo theo mức ngân sách bạn chọn, không phải giá thật của từng nơi. Bấm &quot;Xem phòng trống&quot; để xem giá và phòng cho đúng ngày đi." />
          <div className="flex flex-wrap gap-2">
            {[['Booking.com', data.links.booking], ['Agoda', data.links.agoda], ['Google Hotels', data.links.googleHotels]].map(([label, url]) =>
              safeUrl(url) ? (
                <Button key={label} variant="outline" asChild>
                  <a href={url} target="_blank" rel="noopener noreferrer">{label} <ExternalLink /></a>
                </Button>
              ) : null,
            )}
          </div>
        </div>
        {data.stays.length ? (
          <div className={grid}>{data.stays.map((c) => <PlaceCardView key={c.place.id} card={c} people={people} />)}</div>
        ) : <EmptyState title="Chưa có dữ liệu chỗ ở cho nơi này" hint="Dùng các nút Booking.com, Agoda ở trên để tìm trực tiếp." />}
      </section>

      <section className="grid gap-4">
        <SectionHead title="Dịch vụ tại điểm đến" />
        <div className={grid}>
          {data.serviceTips.map((s) => {
            const [Icon, tone] = serviceLook(s.kind);
            return (
              <Card key={s.kind} className="flex flex-col gap-3 p-5">
                <div className="flex items-start gap-3">
                  <span className={`inline-flex size-11 shrink-0 items-center justify-center rounded-xl ${tone}`} aria-hidden><Icon className="size-5" /></span>
                  <div className="grid">
                    <p className="text-title-md">{s.kind}</p>
                    {s.priceRange
                      ? <p className="text-xs font-semibold text-primary">{priceRange(s.priceRange.min, s.priceRange.max, s.priceRange.unit)} (tham khảo)</p>
                      : <p className="text-xs font-semibold text-muted-foreground">Giá: chưa có thông tin</p>}
                  </div>
                </div>
                <p className="text-sm text-muted-foreground">{s.note}</p>
                {safeUrl(s.searchUrl) && (
                  <Button variant="soft" className="mt-auto w-full" asChild>
                    <a href={s.searchUrl} target="_blank" rel="noopener noreferrer"><MapPin /> Tìm trên bản đồ</a>
                  </Button>
                )}
              </Card>
            );
          })}
          {data.services.map((c) => <PlaceCardView key={c.place.id} card={c} people={people} />)}
        </div>
      </section>
    </div>
  );
}

export function FoodTab({ data, notes }: { data: SuggestResponse; notes: Map<string, FoodNote> }) {
  const groups: FoodGroup[] = ['DAC_SAN', 'DIA_PHUONG', 'CAFE_VIEW'];
  // Nếu AI xếp lại nhóm cho một quán thì chuyển quán đó sang nhóm AI chọn
  const [notable, setNotable] = useState(false);
  const everything = groups.flatMap((g) => (data.foods[g] ?? []).map((c) => ({ c, g: notes.get(c.place.id)?.group ?? g })));
  const all = notable ? everything.filter((x) => x.c.place.wikidata) : everything;
  return (
    <div className="grid gap-10">
      <NotableToggle on={notable} onChange={setNotable} count={everything.filter((x) => x.c.place.wikidata).length} />
      {notes.size === 0 && (
        <p className="flex items-start gap-2 rounded-2xl border border-primary/15 bg-secondary/70 px-4 py-3 text-sm text-secondary-foreground">
          <Info className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden />
          Tạo lịch trình ở tab Tổng quan để AI gợi ý món nên thử và giá mỗi người cho các quán trong lịch trình.
        </p>
      )}
      {groups.map((g) => {
        const list = all.filter((x) => x.g === g);
        return (
          <section key={g} className="grid gap-4">
            <SectionHead title={FOOD_GROUP_LABEL[g]} count={list.length} />
            {list.length ? (
              <div className={grid}>
                {list.map(({ c }) => <PlaceCardView key={c.place.id} card={c} note={notes.get(c.place.id)} people={data.request.people} />)}
              </div>
            ) : <EmptyState title="Chưa có quán nào trong nhóm này" />}
          </section>
        );
      })}
    </div>
  );
}

export function SpotsTab({ data }: { data: SuggestResponse }) {
  const golden = data.goldenHours[0];
  const [notable, setNotable] = useState(false);
  const spots = notable ? data.spots.filter((c) => c.place.wikidata) : data.spots;
  return (
    <section className="grid gap-4">
      <SectionHead title="Điểm check-in" hint="Khung giờ ảnh đẹp tính theo giờ mặt trời mọc và lặn của ngày đầu chuyến đi. Giá vé thay đổi theo mùa, hãy xem trang chính thức của từng điểm." />
      <NotableToggle on={notable} onChange={setNotable} count={data.spots.filter((c) => c.place.wikidata).length} />
      {spots.length ? (
        <div className={grid}>{spots.map((c) => <PlaceCardView key={c.place.id} card={c} golden={golden} people={data.request.people} />)}</div>
      ) : <EmptyState title="Chưa có dữ liệu điểm tham quan cho nơi này" />}
    </section>
  );
}
