import { Loader2, RefreshCw, WifiOff } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { formatTimeHm } from '@/lib/format';
import type { WakeState } from '@/hooks/useServerWake';

/**
 * Banner gọn hiển thị khi đang xem bản lưu cục bộ (thiết bị offline hoặc Render đang thức dậy).
 * Không chặn màn hình như WakeScreen; tự biến mất khi đồng bộ lại thành công.
 */
export function OfflineBanner({
  online,
  wakeState,
  lastSyncedAt,
  onRetry,
}: {
  online: boolean;
  wakeState: WakeState;
  lastSyncedAt?: number;
  onRetry: () => void;
}) {
  const timeLabel = lastSyncedAt ? ` lúc ${formatTimeHm(lastSyncedAt)}` : '';
  const failed = online && wakeState === 'failed';

  return (
    <div
      role="status"
      aria-live="polite"
      className="no-print flex flex-wrap items-center justify-between gap-2.5 rounded-2xl border border-amber-300/70 bg-amber-50/90 px-4 py-2.5 text-xs font-medium text-amber-950 shadow-sm backdrop-blur-sm sm:text-sm dark:border-amber-800/80 dark:bg-amber-950/70 dark:text-amber-100"
    >
      <div className="flex min-w-0 items-center gap-2.5">
        <span className="inline-flex size-7 shrink-0 items-center justify-center rounded-full bg-amber-100 text-amber-800 dark:bg-amber-900/70 dark:text-amber-200" aria-hidden>
          {!online || failed ? (
            <WifiOff className="size-3.5" />
          ) : (
            <Loader2 className="size-3.5 animate-spin" />
          )}
        </span>
        <p className="min-w-0 leading-snug">
          {!online
            ? `Đang ngoại tuyến — xem bản lưu${timeLabel} (chỉ đọc).`
            : failed
              ? `Chưa kết nối được máy chủ — đang xem bản lưu${timeLabel} (chỉ đọc).`
              : `Đang xem bản lưu${timeLabel} — đang kết nối lại máy chủ…`}
        </p>
      </div>
      {(failed || !online) && (
        <Button size="sm" variant="outline" className="min-h-8 shrink-0 bg-card text-xs" onClick={onRetry}>
          <RefreshCw className="size-3.5" /> Thử lại
        </Button>
      )}
    </div>
  );
}
