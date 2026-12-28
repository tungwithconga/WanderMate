import { useEffect, useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { toast } from 'sonner';
import {
  ArrowRight, CheckSquare, ExternalLink, Link2, ListChecks, Loader2, Plus, QrCode, Receipt, Sparkles, Trash2, UserPlus, Users, Video, X,
} from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Input, Label } from '@/components/ui/input';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { CAT_TILE } from '@/components/category';
import { FundSummaryCard } from '@/components/FundSummaryCard';
import { VietQrModal } from '@/components/VietQrModal';
import { useGroup, useGroupAction } from '@/hooks/useGroup';
import { api } from '@/services/api';
import { storage } from '@/lib/storage';
import { CATEGORY_TO_ITEM } from '@/lib/labels';
import { vnd } from '@/lib/format';
import { cn } from '@/lib/utils';
import type { AddItemRequest, ExpenseType, GroupTransfer, GroupView, TikTokResolveResponse, TripView } from '@/types/api';

type Act = ReturnType<typeof useGroupAction>;

export interface ExpenseDraft {
  title: string;
  amountVnd?: number;
  splitAmong: string[];
  tripItemId?: string;
  nonce: number;
}

/** Thẻ tính năng nhóm trên trang chuyến đi: chi phí nhóm, đồ cần mang, lưu địa điểm từ TikTok. */
export function GroupPanel({
  trip,
  code,
  canEdit,
  onAddItem,
  expenseDraft,
  onClearExpenseDraft,
}: {
  trip: TripView;
  code?: string;
  canEdit: boolean;
  onAddItem: (r: AddItemRequest) => void;
  expenseDraft?: ExpenseDraft | null;
  onClearExpenseDraft?: () => void;
}) {
  const { data: g } = useGroup(trip.shareToken);
  const act = useGroupAction(trip.shareToken, code);
  const [tab, setTab] = useState('money');

  useEffect(() => {
    if (expenseDraft) setTab('money');
  }, [expenseDraft]);

  return (
    <Card id="group-panel" className="no-print w-full min-w-0 scroll-mt-24 overflow-hidden p-4 sm:p-6">
      <h2 className="flex items-center gap-2 text-headline-md"><Users className="size-5 text-primary" /> Cả nhóm cùng lo</h2>
      <Tabs value={tab} onValueChange={setTab} className="mt-4">
        <TabsList>
          <TabsTrigger value="money"><Receipt /> Ai trả – ai nợ</TabsTrigger>
          <TabsTrigger value="pack"><ListChecks /> Đồ cần mang</TabsTrigger>
          <TabsTrigger value="tiktok"><Video /> Lưu từ TikTok</TabsTrigger>
        </TabsList>
        <TabsContent value="money">
          {g ? (
            <MoneyTab
              g={g}
              trip={trip}
              canEdit={canEdit}
              act={act}
              expenseDraft={expenseDraft}
              onClearExpenseDraft={onClearExpenseDraft}
            />
          ) : (
            <Loading />
          )}
        </TabsContent>
        <TabsContent value="pack">{g ? <PackTab g={g} canEdit={canEdit} act={act} token={trip.shareToken} code={code} /> : <Loading />}</TabsContent>
        <TabsContent value="tiktok"><TikTokTab trip={trip} canEdit={canEdit} onAddItem={onAddItem} /></TabsContent>
      </Tabs>
    </Card>
  );
}

function Loading() {
  return <p className="flex items-center gap-2 text-sm text-muted-foreground"><Loader2 className="size-4 animate-spin" /> Đang tải…</p>;
}

function NeedCode() {
  return <p className="text-sm text-muted-foreground">Nhập mã sửa ở đầu trang để thêm hoặc sửa.</p>;
}

// ---------- Ai trả – ai nợ ----------

const EXPENSE_TYPES: { value: ExpenseType; label: string }[] = [
  { value: 'EXPENSE', label: 'Cá nhân ứng' },
  { value: 'FUND_CONTRIBUTION', label: 'Đóng quỹ chung' },
  { value: 'FUND_EXPENSE', label: 'Chi từ quỹ chung' },
];

function MoneyTab({
  g,
  trip,
  canEdit,
  act,
  expenseDraft,
  onClearExpenseDraft,
}: {
  g: GroupView;
  trip: TripView;
  canEdit: boolean;
  act: Act;
  expenseDraft?: ExpenseDraft | null;
  onClearExpenseDraft?: () => void;
}) {
  const [member, setMember] = useState('');
  const [expenseType, setExpenseType] = useState<ExpenseType>('EXPENSE');
  const [title, setTitle] = useState('');
  const [amount, setAmount] = useState('');
  const [payer, setPayer] = useState('');
  const [treasurer, setTreasurer] = useState('');
  const [split, setSplit] = useState<string[] | null>(null); // null = cả nhóm
  const [linkedItemId, setLinkedItemId] = useState<string | undefined>(undefined);
  const [qrTransfer, setQrTransfer] = useState<GroupTransfer | null>(null);

  const names = g.members.map((m) => m.name);
  const payerName = names.includes(payer) ? payer : names[0] ?? '';
  const treasurerName = names.includes(treasurer) ? treasurer : names[0] ?? '';
  const chosen = split ?? names;

  useEffect(() => {
    if (!expenseDraft) return;
    setExpenseType('EXPENSE');
    setTitle(expenseDraft.title);
    setAmount(expenseDraft.amountVnd ? String(expenseDraft.amountVnd) : '');
    setLinkedItemId(expenseDraft.tripItemId);
    const matched = expenseDraft.splitAmong
      .map((s) => g.members.find((m) => m.name.toLowerCase() === s.toLowerCase())?.name)
      .filter((x): x is string => !!x);
    setSplit(matched.length > 0 ? matched : null);
    if (!g.members.length) {
      toast.info('Thêm ít nhất 1 thành viên trước rồi bấm "Ghi khoản chi".');
    }
  }, [expenseDraft, g.members]);

  const addMember = () => {
    const n = member.trim();
    if (!n) return;
    act.mutate((t, c) => api.addMember(t, c, n), { onSuccess: () => setMember('') });
  };
  const addExpense = () => {
    const v = Math.round(Number(amount.replace(/[^\d]/g, '')));
    const cleanTitle = title.trim() || (expenseType === 'FUND_CONTRIBUTION' ? `Đóng quỹ chung (${payerName})` : '');
    if (!cleanTitle || !v) return toast.error('Nhập nội dung và số tiền');
    if (expenseType !== 'FUND_CONTRIBUTION' && !chosen.length) return toast.error('Chọn ít nhất một người cùng chia');
    const splitPayload = expenseType === 'FUND_CONTRIBUTION' ? [treasurerName] : split ?? [];
    act.mutate(
      (t, c) =>
        api.addExpense(t, c, {
          title: cleanTitle,
          amountVnd: v,
          paidBy: payerName,
          splitAmong: splitPayload,
          expenseType,
          tripItemId: expenseType === 'FUND_CONTRIBUTION' ? undefined : linkedItemId,
        }),
      {
        onSuccess: () => {
          setTitle('');
          setAmount('');
          setSplit(null);
          setLinkedItemId(undefined);
          onClearExpenseDraft?.();
        },
      },
    );
  };

  return (
    <div className="grid gap-6">
      <FundSummaryCard estimatedTotal={trip.cost.total} actualSpent={g.totalSpent} fund={g.fund} />

      <section className="grid gap-3">
        <p className="text-title-md">Thành viên ({g.members.length})</p>
        <div className="flex flex-wrap gap-2">
          {g.members.map((m) => (
            <span key={m.id} className="inline-flex min-h-9 items-center gap-1 rounded-full border bg-card pl-3 pr-1 text-sm font-semibold">
              {m.name}
              {canEdit && (
                <button type="button" aria-label={`Xóa ${m.name}`} className="inline-flex size-7 items-center justify-center rounded-full text-muted-foreground hover:bg-muted"
                  onClick={() => act.mutate((t, c) => api.removeMember(t, c, m.id))}><X className="size-3.5" /></button>
              )}
            </span>
          ))}
          {!g.members.length && <p className="text-sm text-muted-foreground">Chưa có thành viên nào.</p>}
        </div>
        {canEdit ? (
          <form className="flex max-w-md gap-2" onSubmit={(e) => { e.preventDefault(); addMember(); }}>
            <Input aria-label="Tên thành viên" placeholder="Tên thành viên" maxLength={40} value={member} onChange={(e) => setMember(e.target.value)} />
            <Button type="submit" variant="soft" disabled={!member.trim() || act.isPending}><UserPlus /> Thêm</Button>
          </form>
        ) : <NeedCode />}
      </section>

      {canEdit && g.members.length > 0 && (
        <form className="grid gap-3 rounded-2xl border bg-background p-4" onSubmit={(e) => { e.preventDefault(); addExpense(); }}>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-title-md">Ghi nhận giao dịch</p>
            {linkedItemId && (
              <span className="inline-flex items-center gap-1 rounded-full border border-primary/20 bg-secondary px-2.5 py-0.5 text-xs font-semibold text-secondary-foreground">
                Gắn với mục lịch trình
                <button type="button" aria-label="Bỏ gắn mục" onClick={() => { setLinkedItemId(undefined); onClearExpenseDraft?.(); }}>
                  <X className="size-3" />
                </button>
              </span>
            )}
          </div>
          <div className="flex flex-wrap gap-1.5" role="group" aria-label="Loại giao dịch">
            {EXPENSE_TYPES.map((et) => (
              <button
                key={et.value}
                type="button"
                aria-pressed={expenseType === et.value}
                onClick={() => setExpenseType(et.value)}
                className={cn(
                  'inline-flex min-h-9 items-center rounded-full border px-3 text-xs font-semibold transition-colors',
                  expenseType === et.value
                    ? 'border-primary bg-secondary text-secondary-foreground'
                    : 'bg-card text-muted-foreground hover:bg-muted',
                )}
              >
                {et.label}
              </button>
            ))}
          </div>
          <div className="grid gap-3 sm:grid-cols-3">
            <div className="grid gap-1">
              <Label htmlFor="ex-title">Nội dung</Label>
              <Input
                id="ex-title"
                placeholder={expenseType === 'FUND_CONTRIBUTION' ? 'Đóng quỹ đợt 1…' : 'Tiền phòng, ăn tối…'}
                maxLength={120}
                value={title}
                onChange={(e) => setTitle(e.target.value)}
              />
            </div>
            <div className="grid gap-1">
              <Label htmlFor="ex-amount">Số tiền (đ)</Label>
              <Input id="ex-amount" inputMode="numeric" placeholder="1500000" value={amount} onChange={(e) => setAmount(e.target.value)} />
            </div>
            <div className="grid gap-1">
              <Label htmlFor="ex-payer">
                {expenseType === 'FUND_CONTRIBUTION' ? 'Người nộp quỹ' : expenseType === 'FUND_EXPENSE' ? 'Thủ quỹ chi' : 'Ai trả'}
              </Label>
              <select id="ex-payer" className="min-h-11 rounded-xl border bg-card px-3 text-base" value={payerName} onChange={(e) => setPayer(e.target.value)}>
                {names.map((n) => <option key={n} value={n}>{n}</option>)}
              </select>
            </div>
          </div>

          {expenseType === 'FUND_CONTRIBUTION' ? (
            <div className="grid max-w-xs gap-1">
              <Label htmlFor="ex-treasurer">Thủ quỹ giữ tiền</Label>
              <select id="ex-treasurer" className="min-h-11 rounded-xl border bg-card px-3 text-base" value={treasurerName} onChange={(e) => setTreasurer(e.target.value)}>
                {names.map((n) => <option key={n} value={n}>{n}</option>)}
              </select>
            </div>
          ) : (
            <fieldset className="grid gap-2">
              <legend className="mb-1 text-sm font-semibold">Chia cho</legend>
              <div className="flex flex-wrap gap-2">
                {names.map((n) => {
                  const on = chosen.includes(n);
                  return (
                    <button key={n} type="button" aria-pressed={on}
                      onClick={() => setSplit(on ? chosen.filter((x) => x !== n) : [...chosen, n])}
                      className={cn('inline-flex min-h-9 items-center rounded-full border px-3 text-sm font-semibold transition-colors',
                        on ? 'border-primary bg-secondary text-secondary-foreground' : 'bg-card text-muted-foreground hover:bg-muted')}>
                      {n}
                    </button>
                  );
                })}
                {split !== null && <Button type="button" size="sm" variant="ghost" onClick={() => setSplit(null)}>Cả nhóm</Button>}
              </div>
            </fieldset>
          )}
          <div className="flex justify-end">
            <Button type="submit" variant="accent" disabled={act.isPending}>
              <Plus /> {expenseType === 'FUND_CONTRIBUTION' ? 'Ghi đóng quỹ' : expenseType === 'FUND_EXPENSE' ? 'Ghi chi từ quỹ' : 'Ghi khoản chi'}
            </Button>
          </div>
        </form>
      )}

      {g.expenses.length > 0 && (
        <section className="grid min-w-0 gap-2">
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <p className="text-title-md">Lịch sử thu chi ({g.expenses.length})</p>
            <p className="text-sm font-semibold tabular-nums">Tổng thực chi {vnd(g.totalSpent)}</p>
          </div>
          <div className="overflow-x-auto">
            <ul className="grid min-w-[260px] divide-y divide-white/10 rounded-2xl border border-white/10">
            {g.expenses.map((e) => {
              const et = e.expenseType ?? 'EXPENSE';
              return (
                <li key={e.id} className="flex items-start justify-between gap-3 px-4 py-3 text-sm">
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-1.5">
                      <p className="font-semibold">{e.title}</p>
                      {et === 'FUND_CONTRIBUTION' && <Badge variant="soft">Đóng quỹ</Badge>}
                      {et === 'FUND_EXPENSE' && <Badge variant="outline">Chi từ quỹ</Badge>}
                    </div>
                    <p className="text-xs text-muted-foreground">
                      {et === 'FUND_CONTRIBUTION'
                        ? `${e.paidBy} nộp cho thủ quỹ ${e.splitAmong[0] ?? ''}`
                        : `${e.paidBy} ${et === 'FUND_EXPENSE' ? 'chi từ quỹ' : 'trả'} · chia ${e.splitAmong.length === g.members.length ? 'cả nhóm' : e.splitAmong.join(', ')}`}
                    </p>
                  </div>
                  <div className="flex items-center gap-1">
                    <span className="whitespace-nowrap font-semibold tabular-nums">{vnd(e.amountVnd)}</span>
                    {canEdit && <Button size="icon" variant="ghost" aria-label={`Xóa khoản ${e.title}`} onClick={() => act.mutate((t, c) => api.removeExpense(t, c, e.id))}><Trash2 /></Button>}
                  </div>
                </li>
              );
            })}
            </ul>
          </div>
        </section>
      )}

      {g.expenses.length > 0 && (
        <section className="grid min-w-0 gap-3 sm:grid-cols-2">
          <div className="grid min-w-0 content-start gap-2">
            <p className="text-title-md">Mỗi người</p>
            <div className="overflow-x-auto">
              <ul className="grid min-w-[240px] divide-y divide-white/10 rounded-2xl border border-white/10 text-sm">
                {g.balances.map((b) => (
                  <li key={b.name} className="flex justify-between gap-2 px-4 py-2.5">
                    <span>
                      {b.name}{' '}
                      <span className="text-xs text-slate-400">
                        {b.paid >= 0 ? `đã chi ${vnd(b.paid)}` : `đang giữ quỹ ${vnd(-b.paid)}`}
                      </span>
                    </span>
                    <span className={cn('font-semibold tabular-nums', b.net > 0 ? 'text-emerald-400' : b.net < 0 ? 'text-destructive' : 'text-slate-400')}>
                      {b.net > 0 ? `+${vnd(b.net)}` : b.net < 0 ? `−${vnd(-b.net)}` : 'Hòa'}
                    </span>
                  </li>
                ))}
              </ul>
            </div>
          </div>
          <div className="grid min-w-0 content-start gap-2">
            <p className="text-title-md">Cần chuyển</p>
            {g.transfers.length ? (
              <div className="overflow-x-auto">
                <ul className="grid min-w-[240px] gap-2.5">
                  {g.transfers.map((t, i) => (
                    <li key={i} className="flex flex-wrap items-center justify-between gap-2.5 rounded-2xl border border-emerald-500/25 bg-emerald-950/45 px-4 py-3 text-sm shadow-sm">
                      <span className="flex items-center gap-1.5 font-semibold text-white">
                        <span>{t.from}</span>
                        <ArrowRight className="size-4 text-primary" aria-label="chuyển cho" />
                        <span>{t.to}</span>
                      </span>
                      <div className="flex items-center gap-2.5">
                        <span className="font-display text-base font-bold text-primary tabular-nums">{vnd(t.amount)}</span>
                        <Button type="button" size="sm" variant="accent" className="min-h-9 px-3 text-xs" onClick={() => setQrTransfer(t)}>
                          <QrCode className="size-3.5" /> VietQR
                        </Button>
                      </div>
                    </li>
                  ))}
                </ul>
              </div>
            ) : <p className="rounded-2xl border border-white/10 bg-background px-4 py-3 text-sm text-slate-400">Mọi người đã hòa, không ai nợ ai.</p>}
            <p className="text-xs text-muted-foreground">Đã bù trừ quỹ chung và khoản ứng cá nhân. Số lần chuyển đã được rút gọn.</p>
          </div>
        </section>
      )}

      <VietQrModal transfer={qrTransfer} onClose={() => setQrTransfer(null)} />
    </div>
  );
}

// ---------- Đồ cần mang ----------

function PackTab({ g, canEdit, act, token, code }: { g: GroupView; canEdit: boolean; act: Act; token: string; code?: string }) {
  const [text, setText] = useState('');
  const [ideas, setIdeas] = useState<string[]>([]);
  const suggest = useMutation({
    mutationFn: () => api.suggestChecklist(token, code ?? ''),
    onSuccess: (r) => {
      setIdeas(r.items);
      if (r.warning) toast.info(r.warning);
      if (!r.items.length) toast.info('Danh sách đã đủ các món gợi ý.');
    },
    onError: (e: Error) => toast.error(e.message),
  });
  const add = (t: string) => act.mutate((tk, c) => api.addChecklist(tk, c, { text: t }), {
    onSuccess: () => setIdeas((l) => l.filter((x) => x !== t)),
  });
  const addAll = async () => {
    for (const t of ideas) await act.mutateAsync((tk, c) => api.addChecklist(tk, c, { text: t }));
    setIdeas([]);
  };
  const done = g.checklist.filter((c) => c.done).length;
  const names = g.members.map((m) => m.name);

  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-title-md">Danh sách ({done}/{g.checklist.length} đã xong)</p>
        {canEdit && (
          <Button variant="soft" onClick={() => suggest.mutate()} disabled={suggest.isPending}>
            {suggest.isPending ? <Loader2 className="animate-spin" /> : <Sparkles />} Gợi ý đồ cần mang
          </Button>
        )}
      </div>

      {ideas.length > 0 && (
        <div className="grid gap-2.5 rounded-2xl border border-primary/20 bg-secondary/60 p-4">
          <div className="flex items-center justify-between gap-2">
            <p className="text-sm font-semibold text-secondary-foreground">Gợi ý (chạm để thêm)</p>
            <Button size="sm" variant="ghost" onClick={() => { addAll().catch(() => undefined); }} disabled={act.isPending}>Thêm tất cả</Button>
          </div>
          <div className="flex flex-wrap gap-2">
            {ideas.map((t) => (
              <button key={t} type="button" onClick={() => add(t)} className="inline-flex min-h-9 items-center gap-1 rounded-full border border-white/15 bg-card px-3.5 text-sm font-semibold shadow-sm transition-all duration-200 hover:border-primary/40 hover:bg-muted active:scale-[0.97]">
                <Plus className="size-3.5 text-primary" /> {t}
              </button>
            ))}
          </div>
        </div>
      )}

      {g.checklist.length ? (
        <ul className="grid divide-y divide-white/10 overflow-hidden rounded-2xl border border-white/10 bg-background">
          {g.checklist.map((c) => (
            <li key={c.id} className="flex flex-wrap items-center gap-2.5 px-4 py-2 transition-colors hover:bg-muted/40">
              <label className="flex min-h-11 flex-1 cursor-pointer items-center gap-3">
                <input type="checkbox" className="size-5 shrink-0 rounded accent-[hsl(var(--primary))]" checked={c.done} disabled={!canEdit}
                  onChange={(e) => act.mutate((t, k) => api.updateChecklist(t, k, c.id, { done: e.target.checked }))} />
                <span className={cn('text-sm font-medium', c.done && 'text-muted-foreground line-through')}>{c.text}</span>
              </label>
              {canEdit ? (
                <select aria-label={`Ai lo ${c.text}`} className="min-h-9 rounded-full border border-white/15 bg-card px-3 text-xs font-semibold" value={c.assignee ?? ''}
                  onChange={(e) => act.mutate((t, k) => api.updateChecklist(t, k, c.id, { assignee: e.target.value }))}>
                  <option value="">Chưa giao</option>
                  {names.map((n) => <option key={n} value={n}>{n}</option>)}
                </select>
              ) : c.assignee && <Badge variant="outline">{c.assignee}</Badge>}
              {canEdit && <Button size="icon" variant="ghost" aria-label={`Xóa ${c.text}`} onClick={() => act.mutate((t, k) => api.removeChecklist(t, k, c.id))}><Trash2 /></Button>}
            </li>
          ))}
        </ul>
      ) : <p className="flex items-center gap-2 text-sm text-muted-foreground"><CheckSquare className="size-4" /> Chưa có món nào.</p>}

      {canEdit ? (
        <form className="flex max-w-md gap-2" onSubmit={(e) => { e.preventDefault(); if (text.trim()) act.mutate((t, k) => api.addChecklist(t, k, { text: text.trim() }), { onSuccess: () => setText('') }); }}>
          <Input aria-label="Thêm món cần mang" placeholder="Thêm món hoặc việc cần làm" maxLength={120} value={text} onChange={(e) => setText(e.target.value)} />
          <Button type="submit" variant="soft" disabled={!text.trim() || act.isPending}><Plus /> Thêm</Button>
        </form>
      ) : <NeedCode />}
    </div>
  );
}

// ---------- Lưu từ TikTok ----------

function TikTokTab({ trip, canEdit, onAddItem }: { trip: TripView; canEdit: boolean; onAddItem: (r: AddItemRequest) => void }) {
  const [url, setUrl] = useState('');
  const [typed, setTyped] = useState('');
  const [res, setRes] = useState<TikTokResolveResponse | null>(null);
  const [added, setAdded] = useState<string[]>([]);
  const resolve = useMutation({
    mutationFn: (names?: string[]) => api.tiktokResolve({ url: url.trim(), destinationKey: trip.destinationKey, names }),
    onSuccess: (r) => { setRes(r); setAdded([]); },
    onError: (e: Error) => toast.error(e.message),
  });
  if (!canEdit) return <NeedCode />;

  const from = res?.author ? `Từ TikTok @${res.author}` : 'Từ video TikTok';
  return (
    <div className="grid gap-4">
      <p className="text-sm text-muted-foreground">
        Dán link video TikTok về {trip.destinationName}. WanderMate đọc phần mô tả video, tìm tên địa điểm và so với dữ liệu bản đồ để bạn lưu vào chuyến. Không tải video.
      </p>
      <form className="flex flex-col gap-2 sm:flex-row" onSubmit={(e) => { e.preventDefault(); if (url.trim()) resolve.mutate(undefined); }}>
        <div className="relative flex-1">
          <Link2 className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" aria-hidden />
          <Input aria-label="Link video TikTok" className="pl-9" placeholder="https://www.tiktok.com/@ten/video/..." value={url} onChange={(e) => setUrl(e.target.value)} />
        </div>
        <Button type="submit" disabled={!url.trim() || resolve.isPending}>
          {resolve.isPending ? <Loader2 className="animate-spin" /> : <Video />} Đọc video
        </Button>
      </form>

      {res && (
        <div className="grid gap-4">
          <div className="flex gap-3 rounded-2xl border bg-background p-3">
            {res.thumbnailUrl && <img src={res.thumbnailUrl} alt="" className="h-24 w-16 shrink-0 rounded-xl object-cover" />}
            <div className="min-w-0 text-sm">
              {res.author && <p className="font-semibold">@{res.author}</p>}
              <p className="line-clamp-4 text-muted-foreground">{res.caption || 'Video không có mô tả.'}</p>
            </div>
          </div>
          {res.warning && <p className="rounded-xl border border-amber-400/25 bg-amber-500/10 px-3 py-2 text-sm text-amber-200">{res.warning}</p>}

          {res.candidates.length > 0 && (
            <ul className="grid gap-2">
              {res.candidates.map((c) => {
                const p = c.match;
                const look = p ? CAT_TILE[p.category] : null;
                const Icon = look?.icon;
                const done = added.includes(c.name);
                return (
                  <li key={c.name} className="flex flex-wrap items-center gap-3 rounded-2xl border p-3">
                    {look && Icon
                      ? <span className={`inline-flex size-10 shrink-0 items-center justify-center rounded-xl ${look.tile}`} aria-hidden><Icon className="size-5" /></span>
                      : <span className="inline-flex size-10 shrink-0 items-center justify-center rounded-xl bg-white/10 text-slate-300" aria-hidden><Video className="size-5" /></span>}
                    <div className="min-w-0 flex-1 basis-40">
                      <p className="text-title-md">{p?.name ?? c.name}</p>
                      <p className="text-xs text-muted-foreground">{p ? `Có trong dữ liệu bản đồ · ${p.distanceToCenterKm} km tới trung tâm` : 'Chưa tìm thấy trong dữ liệu, sẽ lưu thành mục tự nhập'}</p>
                    </div>
                    <Button variant="outline" size="sm" asChild><a href={c.mapsUrl} target="_blank" rel="noopener noreferrer"><ExternalLink /> Google Maps</a></Button>
                    <Button size="sm" variant={done ? 'soft' : 'accent'} disabled={done} onClick={() => {
                      onAddItem(p
                        ? { itemType: CATEGORY_TO_ITEM[p.category], placeId: p.id, name: p.name, lat: p.lat, lon: p.lon, note: from, addedBy: storage.displayName() || undefined }
                        : { itemType: 'CUSTOM', name: c.name.slice(0, 200), note: from, addedBy: storage.displayName() || undefined });
                      setAdded((a) => [...a, c.name]);
                    }}>
                      {done ? 'Đã thêm' : <><Plus /> Thêm vào chuyến</>}
                    </Button>
                  </li>
                );
              })}
            </ul>
          )}

          <form className="grid gap-1.5" onSubmit={(e) => {
            e.preventDefault();
            const names = typed.split(/[,;\n]/).map((s) => s.trim()).filter(Boolean).slice(0, 5);
            if (names.length) resolve.mutate(names);
          }}>
            <Label htmlFor="tt-names">Thấy địa điểm khác trong video? Gõ tên (cách nhau bằng dấu phẩy)</Label>
            <div className="flex gap-2">
              <Input id="tt-names" placeholder="Bánh căn Nhà Chung, Cafe Túi Mơ To" maxLength={300} value={typed} onChange={(e) => setTyped(e.target.value)} />
              <Button type="submit" variant="soft" disabled={!typed.trim() || resolve.isPending}>Tìm</Button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
