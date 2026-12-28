import { useEffect, useRef, useState, type ReactNode } from 'react';
import { useMutation } from '@tanstack/react-query';
import { toast } from 'sonner';
import { Bot, Check, Loader2, RotateCcw, Send, Sparkles } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/sheet';
import { api } from '@/services/api';
import { storage } from '@/lib/storage';
import { BUDGET_LABEL, STYLE_LABEL } from '@/lib/labels';
import { cn } from '@/lib/utils';
import type { TasteProfile, TasteQuestion, TasteTurn } from '@/types/api';

/** Thẻ tóm tắt gu đã lưu. */
export function TasteSummary({ profile, onEdit, onClear }: { profile: TasteProfile; onEdit: () => void; onClear: () => void }) {
  return (
    <div className="grid gap-2 rounded-2xl border border-emerald-500/25 bg-emerald-950/45 p-3.5 text-sm shadow-sm sm:p-4">
      <div className="flex items-start justify-between gap-2">
        <p className="flex items-center gap-1.5 text-title-md text-white">
          <Sparkles className="size-4 text-amber-400" /> Gu du lịch của bạn
        </p>
        <div className="flex shrink-0 gap-1">
          <Button size="sm" variant="ghost" className="min-h-8 px-2.5 text-slate-300 hover:text-white" onClick={onEdit}>Hỏi lại</Button>
          <Button size="sm" variant="ghost" className="min-h-8 px-2.5 text-slate-300 hover:text-white" onClick={onClear}>Xóa</Button>
        </div>
      </div>
      <p className="text-pretty leading-relaxed text-slate-200">{profile.summary}</p>
      <div className="flex flex-wrap gap-1.5">
        {profile.styles.map((s) => <Badge key={s}>{STYLE_LABEL[s]}</Badge>)}
        {profile.budgetHint && <Badge variant="outline" className="text-slate-300">Ngân sách: {BUDGET_LABEL[profile.budgetHint]}</Badge>}
        {profile.avoid.map((a) => <Badge key={a} variant="soft">Tránh: {a}</Badge>)}
      </div>
    </div>
  );
}

/**
 * Hỏi vài câu để tìm gu du lịch. Câu đầu cố định, các câu sau AI chọn theo câu trả lời trước
 * (không có AI thì dùng bộ câu có sẵn). Kết quả lưu trên trình duyệt và dùng cho tìm kiếm, lịch trình.
 */
export function TasteChat({ open, onOpenChange, onDone }: {
  open: boolean;
  onOpenChange: (o: boolean) => void;
  onDone: (p: TasteProfile) => void;
}) {
  const [turns, setTurns] = useState<TasteTurn[]>([]);
  const [question, setQuestion] = useState<TasteQuestion | null>(null);
  const [picked, setPicked] = useState<string[]>([]);
  const [free, setFree] = useState('');
  const [profile, setProfile] = useState<TasteProfile | null>(null);
  const [warning, setWarning] = useState<string | null>(null);
  const endRef = useRef<HTMLDivElement>(null);

  const ask = useMutation({
    mutationFn: (answers: TasteTurn[]) => api.tasteChat(answers),
    onSuccess: (r) => {
      if (r.warning) setWarning(r.warning);
      if (r.done && r.profile) {
        setQuestion(null);
        setProfile(r.profile);
      } else if (r.next) setQuestion(r.next);
    },
    onError: (e: Error) => toast.error(e.message),
  });

  const restart = () => {
    setTurns([]);
    setQuestion(null);
    setProfile(null);
    setWarning(null);
    setPicked([]);
    setFree('');
    ask.mutate([]);
  };

  useEffect(() => {
    if (open && !question && !profile && !ask.isPending) restart();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [turns.length, question, profile]);

  const answer = (direct?: string) => {
    if (!question) return;
    const text = direct ?? [...picked, free.trim()].filter(Boolean).join(', ');
    if (!text) return;
    const next = [...turns, { question: question.text, answer: text.slice(0, 300) }];
    setTurns(next);
    setQuestion(null);
    setPicked([]);
    setFree('');
    ask.mutate(next);
  };

  const toggle = (o: string) => {
    if (!question) return;
    if (!question.multi) return answer(o);
    setPicked((p) => (p.includes(o) ? p.filter((x) => x !== o) : [...p, o]));
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90dvh] overflow-y-auto">
        <div className="flex items-start gap-3 pr-8">
          <span className="inline-flex size-10 shrink-0 items-center justify-center rounded-xl bg-secondary text-secondary-foreground" aria-hidden><Sparkles className="size-5" /></span>
          <div className="grid gap-0.5">
            <DialogTitle>Tìm gu du lịch của nhóm</DialogTitle>
            <DialogDescription>Trả lời vài câu ngắn để gợi ý và lịch trình hợp ý cả nhóm hơn. Chỉ lưu trên trình duyệt này.</DialogDescription>
          </div>
        </div>

        <div className="grid gap-3" aria-live="polite">
          {turns.map((t, i) => (
            <div key={i} className="grid gap-2">
              <Bubble from="ai">{t.question}</Bubble>
              <Bubble from="me">{t.answer}</Bubble>
            </div>
          ))}
          {question && (
            <div className="grid gap-3">
              <Bubble from="ai">{question.text}</Bubble>
              <div className="flex flex-wrap gap-2 pl-10">
                {question.options.map((o) => {
                  const on = picked.includes(o);
                  return (
                    <button key={o} type="button" onClick={() => toggle(o)} aria-pressed={question.multi ? on : undefined}
                      className={cn(
                        'inline-flex min-h-10 items-center gap-1.5 rounded-full border px-4 text-sm font-semibold transition-all duration-200 active:scale-[0.97] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
                        on
                          ? 'border-primary bg-primary text-primary-foreground shadow-sm'
                          : 'border-white/15 bg-card text-slate-200 hover:border-primary/40 hover:bg-secondary/60',
                      )}>
                      {on && <Check className="size-4" />} {o}
                    </button>
                  );
                })}
              </div>
              <form className="flex gap-2 pl-10" onSubmit={(e) => { e.preventDefault(); answer(); }}>
                <Input aria-label="Câu trả lời khác" placeholder={question.multi ? 'Thêm ý khác (không bắt buộc)' : 'Hoặc tự gõ câu trả lời'} maxLength={200}
                  value={free} onChange={(e) => setFree(e.target.value)} />
                <Button type="submit" size="icon" aria-label="Gửi câu trả lời" disabled={!picked.length && !free.trim()}><Send /></Button>
              </form>
              {question.multi && <p className="pl-10 text-xs text-muted-foreground">Chọn được nhiều ý, rồi bấm gửi.</p>}
            </div>
          )}
          {ask.isPending && (
            <p role="status" className="flex items-center gap-2 pl-10 text-sm text-muted-foreground"><Loader2 className="size-4 animate-spin" /> Đang nghĩ câu tiếp theo…</p>
          )}
          {warning && <p className="rounded-xl border border-amber-400/25 bg-amber-500/10 px-3 py-2 text-xs text-amber-200">{warning}</p>}
          {profile && (
            <div className="grid gap-3">
              <TasteSummary profile={profile} onEdit={restart} onClear={restart} />
              <div className="flex flex-wrap justify-end gap-2">
                <Button variant="outline" onClick={restart}><RotateCcw /> Trả lời lại</Button>
                <Button onClick={() => { storage.setTaste(profile); onDone(profile); onOpenChange(false); }}>
                  <Check /> Dùng gu này
                </Button>
              </div>
            </div>
          )}
          <div ref={endRef} />
        </div>
      </DialogContent>
    </Dialog>
  );
}

function Bubble({ from, children }: { from: 'ai' | 'me'; children: ReactNode }) {
  if (from === 'me') {
    return (
      <p className="ml-auto max-w-[85%] rounded-2xl rounded-br-sm bg-primary px-4 py-2.5 text-sm leading-relaxed text-primary-foreground shadow-sm">
        {children}
      </p>
    );
  }
  return (
    <div className="flex items-start gap-2.5">
      <span className="inline-flex size-8 shrink-0 items-center justify-center rounded-full bg-secondary text-primary ring-1 ring-inset ring-primary/15" aria-hidden>
        <Bot className="size-4" />
      </span>
      <p className="max-w-[85%] rounded-2xl rounded-tl-sm border border-white/10 bg-muted/70 px-4 py-2.5 text-sm leading-relaxed text-slate-100">
        {children}
      </p>
    </div>
  );
}
