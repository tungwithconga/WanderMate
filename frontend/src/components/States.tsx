import { AlertTriangle, Inbox, Info, RefreshCw } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';

export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div role="alert" className="flex flex-col items-center gap-3.5 rounded-2xl border border-black/[0.07] bg-card p-8 text-center shadow-sm dark:border-white/[0.09]">
      <span className="inline-flex size-14 items-center justify-center rounded-2xl bg-red-50 text-destructive ring-1 ring-inset ring-red-500/15 dark:bg-red-950/60" aria-hidden>
        <AlertTriangle className="size-6" />
      </span>
      <p className="max-w-md text-title-md text-foreground">{message}</p>
      {onRetry && (
        <Button variant="accent" onClick={onRetry}>
          <RefreshCw /> Thử lại
        </Button>
      )}
    </div>
  );
}

export function EmptyState({ title, hint }: { title: string; hint?: string }) {
  return (
    <div className="flex flex-col items-center gap-2.5 rounded-2xl border border-dashed border-black/[0.14] bg-card/60 px-6 py-10 text-center text-muted-foreground dark:border-white/[0.15]">
      <span className="inline-flex size-12 items-center justify-center rounded-2xl bg-muted text-muted-foreground" aria-hidden>
        <Inbox className="size-5" />
      </span>
      <p className="text-title-md text-foreground">{title}</p>
      {hint && <p className="max-w-md text-sm leading-relaxed">{hint}</p>}
    </div>
  );
}

/** Skeleton shimmer khớp bố cục thẻ PlaceCardView (icon danh mục + tiêu đề + 3 dòng thông tin + 2 nút hành động). */
export function CardsSkeleton({ count = 6 }: { count?: number }) {
  return (
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 lg:gap-5" aria-hidden>
      {Array.from({ length: count }, (_, i) => (
        <div key={i} className="flex flex-col gap-3.5 rounded-2xl border border-black/[0.07] bg-card p-4 shadow-sm sm:p-5 dark:border-white/[0.09]">
          <div className="flex items-start gap-3">
            <Skeleton className="size-12 shrink-0 rounded-xl" />
            <div className="grid flex-1 gap-2 pt-0.5">
              <Skeleton className="h-4 w-4/5" />
              <Skeleton className="h-3 w-3/5" />
            </div>
          </div>
          <div className="grid gap-2 border-t border-black/[0.05] pt-3 dark:border-white/[0.07]">
            <Skeleton className="h-3.5 w-full" />
            <Skeleton className="h-3.5 w-5/6" />
            <Skeleton className="h-3.5 w-2/3" />
          </div>
          <div className="mt-auto grid grid-cols-2 gap-2 border-t border-black/[0.05] pt-3 dark:border-white/[0.07]">
            <Skeleton className="h-10 w-full rounded-xl" />
            <Skeleton className="h-10 w-full rounded-xl" />
          </div>
        </div>
      ))}
    </div>
  );
}

export function Warnings({ items }: { items: string[] }) {
  if (!items.length) return null;
  return (
    <div className="flex items-start gap-3 rounded-2xl border border-amber-200/80 bg-amber-50/75 px-4 py-3 text-amber-950 dark:border-amber-900 dark:bg-amber-950/50 dark:text-amber-100">
      <Info className="mt-0.5 size-4 shrink-0 text-amber-600 dark:text-amber-400" aria-hidden />
      <ul className="space-y-1 text-sm">
        {items.map((w) => (
          <li key={w}>{w}</li>
        ))}
      </ul>
    </div>
  );
}
