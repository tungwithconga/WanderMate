import { useMatch } from 'react-router-dom';
import { Coffee, Loader2, RefreshCw, WifiOff } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { storage } from '@/lib/storage';
import type { WakeState } from '@/hooks/useServerWake';

export function WakeScreen({ state, seconds, retry }: { state: WakeState; seconds: number; retry: () => void }) {
  const tripMatch = useMatch('/t/:token');
  const token = tripMatch?.params.token;
  if (state === 'ready' || state === 'checking') return null;
  // Khi đang mở trang chuyến đi và đã có snapshot cục bộ, không chặn bằng WakeScreen (TripPage sẽ hiện OfflineBanner gọn)
  if (token && storage.hasTripSnapshot(token)) return null;
  const pct = Math.min(95, Math.max(8, (seconds / 65) * 100));
  return (
    <div role="status" aria-live="polite" className="fixed inset-x-0 top-3 z-50 flex justify-center px-3">
      <div className="flex w-full max-w-lg items-start gap-3.5 rounded-2xl border border-black/[0.08] bg-card/95 p-4 shadow-lg backdrop-blur-md sm:p-5 dark:border-white/[0.12]">
        <span
          className={`inline-flex size-10 shrink-0 items-center justify-center rounded-xl ${
            state === 'waking'
              ? 'bg-secondary text-primary'
              : 'bg-amber-50 text-amber-700 dark:bg-amber-950/60 dark:text-amber-300'
          }`}
          aria-hidden
        >
          {state === 'waking' ? <Coffee className="size-5" /> : <WifiOff className="size-5" />}
        </span>
        <div className="min-w-0 flex-1">
          {state === 'waking' ? (
            <>
              <div className="flex items-center justify-between gap-2">
                <p className="flex items-center gap-1.5 text-sm font-semibold text-foreground sm:text-base">
                  <Loader2 className="size-4 animate-spin text-primary" aria-hidden />
                  Đang đánh thức máy chủ…
                </p>
                <span className="text-xs font-semibold text-primary tabular-nums">{seconds}s</span>
              </div>
              <p className="mt-1 text-xs leading-relaxed text-muted-foreground sm:text-sm">
                Máy chủ miễn phí tạm nghỉ khi ít người truy cập — pha tách trà đợi khoảng 30–60 giây, trang sẽ tự mở ngay khi sẵn sàng.
              </p>
              <div className="mt-3 h-2 overflow-hidden rounded-full bg-muted">
                <div
                  className="h-full rounded-full bg-gradient-to-r from-emerald-600 to-teal-500 transition-all duration-500 ease-out"
                  style={{ width: `${pct}%` }}
                />
              </div>
            </>
          ) : (
            <>
              <p className="font-semibold text-foreground">Chưa kết nối được máy chủ</p>
              <p className="mt-0.5 text-sm text-muted-foreground">Kiểm tra kết nối mạng rồi bấm thử lại nhé.</p>
              <Button size="sm" variant="accent" className="mt-3" onClick={retry}>
                <RefreshCw /> Thử kết nối lại
              </Button>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
