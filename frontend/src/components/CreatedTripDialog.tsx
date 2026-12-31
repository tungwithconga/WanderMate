import { toast } from 'sonner';
import { AlertTriangle, CheckCircle2, Copy, KeyRound, Send } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input, Label } from '@/components/ui/input';
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/sheet';
import { api } from '@/services/api';

export interface CreatedTripInfo {
  name: string;
  token: string;
  code: string;
  destinationName?: string;
  cloned?: boolean;
}

async function copyText(text: string, what: string) {
  try {
    await navigator.clipboard.writeText(text);
    toast.success(`Đã sao chép ${what}`);
  } catch {
    toast.error('Trình duyệt không cho sao chép, hãy chép thủ công: ' + text);
  }
}

/**
 * Modal hiển thị link mời nhóm và mã sửa 6 chữ số (chỉ hiện 1 lần) sau khi tạo hoặc nhân bản chuyến đi.
 * Tách riêng "Sao chép tin nhắn mời nhóm" (chỉ chứa /s/{token}, không lộ mã sửa) và "Sao chép riêng mã sửa".
 */
export function CreatedTripDialog({
  created,
  onClose,
  primaryAction,
}: {
  created: CreatedTripInfo | null;
  onClose: () => void;
  primaryAction?: { label: string; onClick: () => void };
}) {
  const link = created ? api.shareUrl(created.token) : '';
  const inviteMsg = created
    ? `Mời cả nhóm xem lịch trình "${created.name}"${created.destinationName ? ` (${created.destinationName})` : ''} trên WanderMate:\n${link}`
    : '';

  return (
    <Dialog open={!!created} onOpenChange={(o) => !o && onClose()}>
      <DialogContent>
        <div className="flex items-start gap-3 pr-8">
          <span className="inline-flex size-10 shrink-0 items-center justify-center rounded-xl bg-secondary text-secondary-foreground" aria-hidden>
            <CheckCircle2 className="size-5" />
          </span>
          <div className="grid gap-0.5">
            <DialogTitle>{created?.cloned ? 'Đã nhân bản chuyến đi' : 'Đã tạo chuyến đi'}</DialogTitle>
            <DialogDescription>{created?.name}</DialogDescription>
          </div>
        </div>
        {created && (
          <>
            <div className="grid min-w-0 gap-2">
              <Label htmlFor="share-link">Liên kết chia sẻ công khai cho nhóm</Label>
              <div className="flex gap-2">
                <Input id="share-link" readOnly value={link} onFocus={(e) => e.target.select()} />
                <Button variant="outline" onClick={() => copyText(link, 'link')}>
                  <Copy /> Link
                </Button>
              </div>
              <Button variant="soft" className="h-auto min-h-10 w-full whitespace-normal py-2" onClick={() => copyText(inviteMsg, 'tin nhắn mời nhóm')}>
                <Send /> Sao chép tin nhắn mời nhóm (không kèm mã sửa)
              </Button>
            </div>

            <div className="grid gap-3 rounded-2xl border p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-semibold text-muted-foreground">Mã sửa chuyến đi (6 chữ số)</p>
                  <p className="text-[2rem] font-bold leading-10 tracking-[0.15em] tabular-nums">
                    {created.code.slice(0, 3)} {created.code.slice(3)}
                  </p>
                </div>
                <Button onClick={() => copyText(created.code, 'mã sửa')}>
                  <KeyRound /> Sao chép riêng mã sửa
                </Button>
              </div>
            </div>

            <p className="flex items-start gap-2 rounded-xl border border-amber-400/25 bg-amber-500/10 p-3 text-sm text-amber-200">
              <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden />
              <span>
                Mã sửa chỉ hiện <strong>một lần duy nhất</strong> và máy chủ không lưu bản gốc. Hãy lưu lại ngay trước khi đóng hộp thoại này!
              </span>
            </p>

            <div className="flex flex-wrap justify-end gap-2">
              {primaryAction ? (
                <>
                  <Button variant="outline" onClick={onClose}>
                    Đóng
                  </Button>
                  <Button size="lg" onClick={primaryAction.onClick}>
                    {primaryAction.label}
                  </Button>
                </>
              ) : (
                <Button size="lg" className="w-full" onClick={onClose}>
                  Tôi đã lưu mã sửa, tiếp tục
                </Button>
              )}
            </div>
          </>
        )}
      </DialogContent>
    </Dialog>
  );
}
