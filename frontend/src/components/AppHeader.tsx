import { Link } from 'react-router-dom';
import { Compass, Luggage } from 'lucide-react';

/** Thanh điều hướng kính mờ theo phong cách Modern Travel Editorial, gọn gàng từ 360px. */
export function AppHeader() {
  return (
    <header className="no-print sticky top-0 z-40 border-b border-black/[0.06] bg-white/80 backdrop-blur-md dark:border-white/[0.08] dark:bg-card/80">
      <div className="container flex min-h-16 items-center justify-between gap-2">
        <Link
          to="/"
          className="group flex min-w-0 items-center gap-2.5 rounded-xl py-1 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
        >
          <span className="inline-flex size-9 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-emerald-700 to-teal-700 text-white shadow-sm transition-transform duration-200 group-hover:scale-[1.03] sm:size-10">
            <Compass className="size-5" aria-hidden />
          </span>
          <span className="flex min-w-0 flex-col leading-none">
            <span className="truncate font-display text-base font-bold tracking-tight text-foreground sm:text-title-lg">
              WanderMate
            </span>
            <span className="hidden text-[11px] font-medium text-muted-foreground sm:block">
              Trợ lý du lịch nhóm
            </span>
          </span>
        </Link>
        <Link
          to="/chuyen-di"
          className="inline-flex min-h-10 shrink-0 items-center gap-1.5 whitespace-nowrap rounded-full border border-primary/15 bg-secondary px-3.5 text-xs font-semibold text-secondary-foreground transition-all duration-200 hover:bg-secondary/80 active:scale-[0.98] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring sm:min-h-11 sm:gap-2 sm:px-4 sm:text-sm"
        >
          <Luggage className="size-4" aria-hidden />
          <span className="hidden sm:inline">Chuyến đi của tôi</span>
          <span className="sm:hidden">Chuyến đi</span>
        </Link>
      </div>
    </header>
  );
}

export function Attribution() {
  return (
    <footer className="mt-12 border-t border-black/[0.06] bg-card/60 dark:border-white/[0.08]">
      <div className="container flex flex-col gap-2 py-7 text-xs text-muted-foreground md:flex-row md:items-center md:justify-between">
        <p>
          Dữ liệu địa điểm ©{' '}
          <a className="font-medium underline-offset-2 hover:text-foreground hover:underline" href="https://www.openstreetmap.org/copyright" target="_blank" rel="noreferrer">
            OpenStreetMap
          </a>
          {' · '}Powered by{' '}
          <a className="font-medium underline-offset-2 hover:text-foreground hover:underline" href="https://www.geoapify.com/" target="_blank" rel="noreferrer">
            Geoapify
          </a>
          {' · '}Thời tiết{' '}
          <a className="font-medium underline-offset-2 hover:text-foreground hover:underline" href="https://open-meteo.com/" target="_blank" rel="noreferrer">
            Open-Meteo
          </a>
          {' · '}Ảnh bìa{' '}
          <a className="font-medium underline-offset-2 hover:text-foreground hover:underline" href="https://unsplash.com/?utm_source=wandermate&utm_medium=referral" target="_blank" rel="noreferrer">
            Unsplash
          </a>
        </p>
        <p>Giá chỉ để tham khảo. Mục có nhãn "AI gợi ý" do AI viết, hãy kiểm tra lại trước khi đi.</p>
      </div>
    </footer>
  );
}
