import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  ArrowRight, ArrowUp, CalendarRange, Compass, FileDown, KeyRound, Landmark, Mountain, Sailboat, Sparkles, TreePine, Wallet, Waves,
} from 'lucide-react';
import { AppHeader, Attribution } from '@/components/AppHeader';
import { SearchForm } from '@/components/SearchForm';
import { TasteChat, TasteSummary } from '@/components/TasteChat';
import { storage } from '@/lib/storage';
import type { BudgetLevel, TasteProfile, TravelStyle } from '@/types/api';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { defaultSearch, fromParams, toParams } from '@/hooks/useSearchCriteria';

// Mô tả ngắn chỉ nói phong cách hợp với nơi đó, không hứa hẹn giá hay chỗ ở cụ thể
const QUICK = [
  { q: 'Đà Lạt', note: 'Săn mây · Ẩm thực', Icon: TreePine, tone: 'from-emerald-600 to-teal-700' },
  { q: 'Sa Pa', note: 'Săn mây · Khám phá', Icon: Mountain, tone: 'from-teal-600 to-emerald-800' },
  { q: 'Phú Quốc', note: 'Nghỉ dưỡng · Ẩm thực', Icon: Waves, tone: 'from-cyan-600 to-teal-700' },
  { q: 'Hội An', note: 'Ẩm thực · Nghỉ dưỡng', Icon: Landmark, tone: 'from-amber-500 to-orange-600' },
  { q: 'Đà Nẵng', note: 'Biển · Ẩm thực', Icon: Compass, tone: 'from-orange-500 to-amber-600' },
  { q: 'Ninh Bình', note: 'Khám phá · Nghỉ dưỡng', Icon: Sailboat, tone: 'from-emerald-700 to-stone-700' },
];

const WAYS = [
  { Icon: Sparkles, title: 'Gợi ý nhanh bằng AI', text: 'Nhập điểm đến, số người và phong cách để nhận ngay lịch trình 4 buổi mỗi ngày kèm ước tính chi phí.', tone: 'bg-emerald-50 text-emerald-700 ring-1 ring-inset ring-emerald-700/10 dark:bg-emerald-950/60 dark:text-emerald-300' },
  { Icon: CalendarRange, title: 'Tự lên lịch từng buổi', text: 'Tự thêm quán ăn, điểm tham quan, chỗ ở vào từng buổi Sáng, Trưa, Chiều, Tối theo ý cả nhóm.', tone: 'bg-orange-50 text-orange-700 ring-1 ring-inset ring-orange-600/10 dark:bg-orange-950/60 dark:text-orange-300' },
  { Icon: KeyRound, title: 'Cùng sửa bằng mã', text: 'Gửi link chuyến đi cho bạn bè cùng xem; ai có mã sửa 6 số thì cùng thêm, bớt, đổi giá mà không cần tài khoản.', tone: 'bg-amber-50 text-amber-800 ring-1 ring-inset ring-amber-600/15 dark:bg-amber-950/60 dark:text-amber-300' },
];

const FEATURES = [
  { Icon: CalendarRange, title: 'Lịch trình theo buổi', text: 'Chia rõ Sáng · Trưa · Chiều · Tối, gom điểm gần nhau vào cùng ngày, kèm khung giờ ảnh đẹp.', tone: 'bg-emerald-50 text-emerald-700 ring-1 ring-inset ring-emerald-700/10 dark:bg-emerald-950/60 dark:text-emerald-300' },
  { Icon: Wallet, title: 'Quỹ chung & VietQR', text: 'Theo dõi dự toán vs. thực chi, quản lý quỹ chung nhóm và sinh mã VietQR quyết toán rút gọn.', tone: 'bg-orange-50 text-orange-700 ring-1 ring-inset ring-orange-600/10 dark:bg-orange-950/60 dark:text-orange-300' },
  { Icon: FileDown, title: 'Xem offline & xuất file', text: 'Mở lại lịch trình ngay cả khi mất sóng, tải lịch .ics, bảng chi phí .csv hoặc in PDF.', tone: 'bg-amber-50 text-amber-800 ring-1 ring-inset ring-amber-600/15 dark:bg-amber-950/60 dark:text-amber-300' },
];

const STEPS = [
  ['Chọn điểm đến & ngày', 'Nhập nơi muốn đi, ngày nhận – trả phòng và số lượng thành viên.'],
  ['Nhận lịch trình gợi ý', 'Xem ngay lịch trình 4 buổi mỗi ngày phù hợp ngân sách và phong cách.'],
  ['Gửi mã cho hội bạn', 'Cả nhóm cùng vào thêm bớt địa điểm, quán ăn và ghi chú chi phí.'],
  ['Xách ba lô lên đường', 'Mở lại lịch trình mọi lúc trên điện thoại và tận hưởng chuyến đi.'],
];

// Chỉ ghi những con số đúng với sản phẩm, không ghi số người dùng hay đánh giá
const FACTS = [
  ['0 đ', 'Chi phí sử dụng'],
  ['1–30', 'Người mỗi chuyến'],
  ['4 buổi', 'Mỗi ngày trong lịch trình'],
];

export default function SearchPage() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const initial = fromParams(params) ?? defaultSearch();
  const [prefill, setPrefill] = useState<{ q?: string; styles?: TravelStyle[]; budget?: BudgetLevel; n: number }>();
  const [taste, setTaste] = useState<TasteProfile | null>(() => storage.taste());
  const [tasteOpen, setTasteOpen] = useState(false);
  const applyTaste = (p: TasteProfile) => {
    setTaste(p);
    setPrefill({ styles: p.styles, budget: p.budgetHint ?? undefined, n: Date.now() });
  };


  return (
    <>
      <AppHeader />
      <main>
        <div className="editorial-hero border-b border-black/[0.05] dark:border-white/[0.06]">
          <section id="tim-kiem" className="container grid scroll-mt-20 items-start gap-8 py-8 md:py-14 lg:grid-cols-[1fr_minmax(0,33rem)] lg:gap-12">
            <div className="grid gap-6 lg:pt-6">
              <Badge className="w-fit">
                <Sparkles className="size-3" aria-hidden /> Lên lịch & vận hành chuyến đi nhóm 1–30 người
              </Badge>
              <div className="grid gap-2">
                <h1 className="text-[1.875rem] font-bold leading-[2.35rem] tracking-tight sm:text-display-md lg:text-display-lg">
                  Đi cùng hội bạn, <span className="text-primary">gọn nhẹ mọi chặng</span>
                </h1>
                <p className="max-w-xl text-pretty text-base text-muted-foreground sm:text-lg">
                  Lên lịch 4 buổi mỗi ngày, chia quỹ chung & quyết toán VietQR, xem được cả khi mất sóng — hoàn toàn miễn phí, không cần tạo tài khoản.
                </p>
              </div>
              <div className="flex flex-wrap gap-3">
                <Button size="lg" onClick={() => document.getElementById('q')?.focus()}>
                  Bắt đầu lên lịch <ArrowRight />
                </Button>
                <Button size="lg" variant="outline" onClick={() => setTasteOpen(true)}>
                  <Sparkles className="text-amber-600 dark:text-amber-400" /> {taste ? 'Hỏi lại gu du lịch' : 'Tìm gu của nhóm (5 câu)'}
                </Button>
              </div>
              {taste && (
                <div className="max-w-xl">
                  <TasteSummary profile={taste} onEdit={() => setTasteOpen(true)} onClear={() => { storage.setTaste(null); setTaste(null); }} />
                </div>
              )}
              <dl className="grid max-w-xl grid-cols-3 gap-3 pt-1">
                {FACTS.map(([n, label]) => (
                  <div key={label} className="grid content-start gap-1 rounded-2xl border border-black/[0.07] bg-card/90 p-3.5 shadow-sm backdrop-blur-sm sm:p-4 dark:border-white/[0.09]">
                    <dt className="order-2 text-xs text-muted-foreground">{label}</dt>
                    <dd className="order-1 font-display text-lg font-bold text-primary tabular-nums sm:text-title-lg">{n}</dd>
                  </div>
                ))}
              </dl>
            </div>
            <SearchForm initial={initial} prefill={prefill} onSubmit={(v) => navigate(`/d?${toParams(v).toString()}`)} />
          </section>
        </div>

        <section className="container grid gap-5 py-12">
          <div className="grid gap-1">
            <h2 className="text-headline-md md:text-headline-lg">Điểm đến nhóm bạn hay chọn</h2>
            <p className="text-sm text-muted-foreground">Chạm 1 lần để điền nhanh điểm đến vào ô tìm kiếm phía trên.</p>
          </div>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {QUICK.map(({ q, note, Icon, tone }, i) => (
              <button key={q} type="button"
                onClick={() => { setPrefill({ q, n: i + Date.now() }); document.getElementById('tim-kiem')?.scrollIntoView({ behavior: 'smooth', block: 'start' }); }}
                className="group flex min-h-16 items-center gap-4 rounded-2xl border border-black/[0.07] bg-card p-4 text-left shadow-sm transition-all duration-200 hover:shadow-md active:scale-[0.98] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring sm:hover:-translate-y-0.5 dark:border-white/[0.09]">
                <span className={`inline-flex size-11 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br text-white shadow-sm ${tone}`} aria-hidden>
                  <Icon className="size-5" />
                </span>
                <span className="grid min-w-0">
                  <span className="text-title-md group-hover:text-primary">{q}</span>
                  <span className="text-xs text-muted-foreground">{note}</span>
                </span>
              </button>
            ))}
          </div>
        </section>

        <section className="container grid gap-5 pb-12">
          <div className="grid gap-1">
            <h2 className="text-headline-md md:text-headline-lg">Ba cách lên kế hoạch</h2>
            <p className="text-sm text-muted-foreground">Linh hoạt chọn cách phù hợp nhất với nhóm của bạn.</p>
          </div>
          <div className="grid gap-4 md:grid-cols-3">
            {WAYS.map(({ Icon, title, text, tone }) => (
              <article key={title} className="flex flex-col gap-3 rounded-2xl border border-black/[0.07] bg-card p-6 shadow-sm transition-all duration-200 sm:hover:-translate-y-0.5 sm:hover:shadow-md dark:border-white/[0.09]">
                <span className={`inline-flex size-11 items-center justify-center rounded-xl ${tone}`}><Icon className="size-5" aria-hidden /></span>
                <h3 className="text-title-lg">{title}</h3>
                <p className="text-pretty text-sm leading-relaxed text-muted-foreground">{text}</p>
              </article>
            ))}
          </div>
        </section>

        <section className="container grid gap-5 pb-12">
          <div className="grid gap-1">
            <h2 className="text-headline-md md:text-headline-lg">Đủ mọi thứ cho chuyến đi của nhóm</h2>
            <p className="text-sm text-muted-foreground">Từ lúc chốt kèo tới lúc chia tiền ngoài thực địa, gom gọn trong một giao diện sạch thoáng.</p>
          </div>
          <div className="grid gap-4 md:grid-cols-3">
            {FEATURES.map(({ Icon, title, text, tone }) => (
              <article key={title} className="flex flex-col gap-3 rounded-2xl border border-black/[0.07] bg-card p-6 shadow-sm transition-all duration-200 sm:hover:-translate-y-0.5 sm:hover:shadow-md dark:border-white/[0.09]">
                <span className={`inline-flex size-11 items-center justify-center rounded-xl ${tone}`}><Icon className="size-5" aria-hidden /></span>
                <h3 className="text-title-lg">{title}</h3>
                <p className="text-pretty text-sm leading-relaxed text-muted-foreground">{text}</p>
              </article>
            ))}
          </div>
        </section>

        <section id="cach-hoat-dong" className="container grid scroll-mt-20 gap-5 pb-12">
          <div className="grid gap-1">
            <h2 className="text-headline-md md:text-headline-lg">Cách hoạt động</h2>
            <p className="text-sm text-muted-foreground">Chỉ 4 bước đơn giản để có ngay lịch trình hoàn chỉnh.</p>
          </div>
          <ol className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {STEPS.map(([title, text], i) => (
              <li key={title} className="flex flex-col gap-3 rounded-2xl border border-black/[0.07] bg-card p-5 shadow-sm dark:border-white/[0.09]">
                <span className="inline-flex size-8 items-center justify-center rounded-full bg-secondary text-sm font-bold text-primary ring-1 ring-inset ring-primary/20 tabular-nums">{i + 1}</span>
                <h3 className="text-title-md">{title}</h3>
                <p className="text-pretty text-sm leading-relaxed text-muted-foreground">{text}</p>
              </li>
            ))}
          </ol>
        </section>

        <section className="container pb-4">
          <div className="flex flex-col items-start justify-between gap-4 rounded-2xl border border-emerald-200/80 bg-gradient-to-br from-emerald-50 via-card to-amber-50/70 p-6 shadow-sm md:flex-row md:items-center md:p-8 dark:border-emerald-900 dark:from-emerald-950/60 dark:via-card dark:to-amber-950/30">
            <div className="grid gap-1">
              <h2 className="text-headline-md md:text-headline-lg">Sẵn sàng chốt kèo cho chuyến đi tiếp theo?</h2>
              <p className="text-sm text-muted-foreground">Tạo lịch trình đầu tiên cho hội bạn ngay bây giờ — hoàn toàn miễn phí.</p>
            </div>
            <Button variant="accent" size="lg" onClick={() => { window.scrollTo({ top: 0, behavior: 'smooth' }); document.getElementById('q')?.focus({ preventScroll: true }); }}>
              Bắt đầu lên lịch <ArrowUp />
            </Button>
          </div>
        </section>
      </main>
      <TasteChat open={tasteOpen} onOpenChange={setTasteOpen} onDone={applyTaste} />
      <Attribution />
    </>
  );
}
