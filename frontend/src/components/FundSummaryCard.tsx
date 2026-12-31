import { AlertTriangle, PiggyBank, Scale } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { vnd } from '@/lib/format';
import { cn } from '@/lib/utils';
import type { FundSummary } from '@/types/api';

/**
 * Thẻ KPI đối chiếu Dự toán vs. Thực chi và tình trạng Quỹ chung (Group Kitty) kèm thanh tiến độ trực quan.
 */
export function FundSummaryCard({
  estimatedTotal,
  actualSpent,
  fund,
}: {
  estimatedTotal: number;
  actualSpent: number;
  fund?: FundSummary;
}) {
  const hasComparison = estimatedTotal > 0 || actualSpent > 0;
  const hasFund = !!fund && (fund.collected > 0 || fund.spent > 0);
  if (!hasComparison && !hasFund) return null;

  const diff = actualSpent - estimatedTotal;
  const spentPct = estimatedTotal > 0 ? Math.round((actualSpent / estimatedTotal) * 100) : actualSpent > 0 ? 100 : 0;
  const spentBarWidth = Math.min(100, Math.max(actualSpent > 0 ? 4 : 0, spentPct));
  const spentBarTone =
    diff > 0
      ? 'bg-destructive'
      : spentPct >= 85
        ? 'bg-amber-500'
        : 'bg-emerald-600';

  const fundNegative = !!fund && fund.balance < 0;
  const fundLow = !!fund && fund.collected > 0 && fund.balance >= 0 && fund.balance < fund.collected * 0.2;
  const fundRemainPct = fund && fund.collected > 0 ? Math.max(0, Math.min(100, Math.round((fund.balance / fund.collected) * 100))) : 0;
  const fundBarTone = fundNegative ? 'bg-destructive' : fundLow ? 'bg-amber-500' : 'bg-emerald-600';

  return (
    <div className="grid min-w-0 gap-3.5 sm:grid-cols-2">
      {hasComparison && (
        <section className="grid min-w-0 gap-3 overflow-hidden rounded-2xl border border-white/10 bg-background p-4 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="flex items-center gap-1.5 text-sm font-semibold">
              <Scale className="size-4 text-primary" aria-hidden /> Dự toán vs. Thực chi
            </p>
            {estimatedTotal === 0 ? (
              <Badge variant="outline">Chưa có dự toán</Badge>
            ) : diff > 0 ? (
              <Badge variant="warn">Vượt {vnd(diff)}</Badge>
            ) : diff < 0 ? (
              <Badge>Tiết kiệm {vnd(-diff)}</Badge>
            ) : (
              <Badge variant="outline">Khớp dự toán</Badge>
            )}
          </div>
          <div className="overflow-x-auto">
            <div className="grid min-w-[240px] grid-cols-2 gap-2.5 text-sm tabular-nums">
              <div className="rounded-xl border border-white/10 bg-card px-3 py-2.5">
                <p className="text-[11px] font-medium text-slate-400">Dự toán (đã chốt)</p>
                <p className="mt-0.5 font-display text-base font-bold">{vnd(estimatedTotal)}</p>
              </div>
              <div className="rounded-xl border border-white/10 bg-card px-3 py-2.5">
                <p className="text-[11px] font-medium text-slate-400">Thực chi</p>
                <p className={cn('mt-0.5 font-display text-base font-bold', estimatedTotal > 0 && diff > 0 ? 'text-destructive' : 'text-primary')}>
                  {vnd(actualSpent)}
                </p>
              </div>
            </div>
          </div>
          {estimatedTotal > 0 && (
            <div className="grid gap-1">
              <div className="flex justify-between text-[11px] font-medium text-slate-400 tabular-nums">
                <span>Tiến độ chi tiêu</span>
                <span className={cn('font-semibold', diff > 0 && 'text-destructive')}>{spentPct}% dự toán</span>
              </div>
              <div className="h-2 overflow-hidden rounded-full bg-muted">
                <div
                  className={cn('h-full rounded-full transition-all duration-300', spentBarTone)}
                  style={{ width: `${spentBarWidth}%` }}
                />
              </div>
            </div>
          )}
        </section>
      )}

      {hasFund && fund && (
        <section
          className={cn(
            'grid min-w-0 gap-3 overflow-hidden rounded-2xl border p-4 shadow-sm',
            fundNegative
              ? 'border-destructive/40 bg-destructive/10'
              : fundLow
                ? 'border-amber-400/25 bg-amber-500/10'
                : 'border-white/10 bg-background',
          )}
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="flex items-center gap-1.5 text-sm font-semibold">
              <PiggyBank className="size-4 text-primary" aria-hidden /> Quỹ chung nhóm
            </p>
            {fundNegative && <Badge variant="warn">Quỹ âm</Badge>}
            {fundLow && <Badge variant="warn">Quỹ thấp</Badge>}
          </div>
          <div className="overflow-x-auto">
            <div className="grid min-w-[260px] grid-cols-3 gap-2 text-xs tabular-nums">
              <div className="rounded-xl border border-white/10 bg-card px-2.5 py-2">
                <p className="text-[11px] text-slate-400">Đã thu</p>
                <p className="mt-0.5 font-display text-sm font-bold">{vnd(fund.collected)}</p>
              </div>
              <div className="rounded-xl border border-white/10 bg-card px-2.5 py-2">
                <p className="text-[11px] text-slate-400">Đã chi</p>
                <p className="mt-0.5 font-display text-sm font-bold">{vnd(fund.spent)}</p>
              </div>
              <div className="rounded-xl border border-white/10 bg-card px-2.5 py-2">
                <p className="text-[11px] text-slate-400">Còn lại</p>
                <p className={cn('mt-0.5 font-display text-sm font-bold', fundNegative ? 'text-destructive' : 'text-emerald-300')}>
                  {fund.balance < 0 ? `−${vnd(-fund.balance)}` : vnd(fund.balance)}
                </p>
              </div>
            </div>
          </div>
          {fund.collected > 0 && (
            <div className="grid gap-1">
              <div className="flex justify-between text-[11px] font-medium text-slate-400 tabular-nums">
                <span>Số dư quỹ hiện tại</span>
                <span className={cn('font-semibold', fundNegative ? 'text-destructive' : fundLow ? 'text-amber-300' : 'text-primary')}>
                  {fundNegative ? '0% (âm quỹ)' : `${fundRemainPct}% quỹ`}
                </span>
              </div>
              <div className="h-2 overflow-hidden rounded-full bg-muted">
                <div
                  className={cn('h-full rounded-full transition-all duration-300', fundBarTone)}
                  style={{ width: `${fundNegative ? 100 : Math.max(fundRemainPct, 3)}%` }}
                />
              </div>
            </div>
          )}
          {(fundNegative || fundLow) && (
            <p className="flex items-center gap-1.5 text-xs text-amber-200">
              <AlertTriangle className="size-3.5 shrink-0" aria-hidden />
              {fundNegative
                ? 'Quỹ chung đang âm — thủ quỹ đang ứng thêm, sẽ tự bù trừ khi quyết toán.'
                : 'Số dư quỹ dưới 20%, cân nhắc thu thêm quỹ cho chặng tiếp theo.'}
            </p>
          )}
        </section>
      )}
    </div>
  );
}
