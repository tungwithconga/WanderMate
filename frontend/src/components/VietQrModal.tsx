import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { AlertTriangle, Copy, QrCode, ShieldAlert, WifiOff } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input, Label, Select } from '@/components/ui/input';
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/sheet';
import { storage } from '@/lib/storage';
import { vnd } from '@/lib/format';
import type { GroupTransfer } from '@/types/api';

const VN_BANKS = [
  { code: 'VCB', name: 'Vietcombank (VCB)' },
  { code: 'TCB', name: 'Techcombank (TCB)' },
  { code: 'MB', name: 'MBBank (MB)' },
  { code: 'BIDV', name: 'BIDV' },
  { code: 'ICB', name: 'VietinBank (ICB)' },
  { code: 'ACB', name: 'ACB' },
  { code: 'VPB', name: 'VPBank (VPB)' },
  { code: 'TPB', name: 'TPBank (TPB)' },
  { code: 'STB', name: 'Sacombank (STB)' },
  { code: 'VIB', name: 'VIB' },
  { code: 'SHB', name: 'SHB' },
  { code: 'MSB', name: 'MSB' },
  { code: 'OCB', name: 'OCB' },
  { code: 'HDB', name: 'HDBank (HDB)' },
  { code: 'LPB', name: 'LPBank (LPB)' },
  { code: 'CAKE', name: 'CAKE by VPBank' },
  { code: 'TIMO', name: 'Timo by BVBank' },
] as const;

async function copyField(value: string, label: string) {
  try {
    await navigator.clipboard.writeText(value);
    toast.success(`Đã sao chép ${label}`);
  } catch {
    toast.error(`Không sao chép được, hãy chép thủ công: ${value}`);
  }
}

/**
 * Modal sinh mã VietQR cho một dòng quyết toán.
 * STK chỉ lưu cục bộ trong localStorage máy đang thao tác, không gửi lên backend/DB.
 */
export function VietQrModal({
  transfer,
  onClose,
}: {
  transfer: GroupTransfer | null;
  onClose: () => void;
}) {
  const [bankCode, setBankCode] = useState('VCB');
  const [accountNumber, setAccountNumber] = useState('');
  const [rememberLocal, setRememberLocal] = useState(true);
  const [note, setNote] = useState('');
  const [imgError, setImgError] = useState(false);

  useEffect(() => {
    if (!transfer) return;
    const saved = storage.bankAccount(transfer.to);
    setBankCode(saved?.bankCode ?? 'VCB');
    setAccountNumber(saved?.accountNumber ?? '');
    setNote(`WanderMate ${transfer.from} tra ${transfer.to}`.slice(0, 50));
    setImgError(false);
  }, [transfer]);

  if (!transfer) return null;

  const cleanStk = accountNumber.replace(/[^a-zA-Z0-9]/g, '');
  const amountInt = Math.round(transfer.amount);
  const online = typeof navigator === 'undefined' ? true : navigator.onLine;
  const qrUrl =
    cleanStk.length >= 6
      ? `https://img.vietqr.io/image/${encodeURIComponent(bankCode)}-${encodeURIComponent(cleanStk)}-compact2.png?amount=${amountInt}&addInfo=${encodeURIComponent(note.trim())}`
      : '';

  const persistIfNeeded = (nextBank: string, nextStk: string, keep: boolean) => {
    const cleaned = nextStk.replace(/[^a-zA-Z0-9]/g, '');
    if (keep && cleaned.length >= 6) {
      storage.saveBankAccount(transfer.to, { bankCode: nextBank, accountNumber: cleaned });
    } else if (!keep) {
      storage.removeBankAccount(transfer.to);
    }
  };

  return (
    <Dialog open={!!transfer} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[90vh] overflow-y-auto">
        <div className="flex items-start gap-3 pr-8">
          <span className="inline-flex size-10 shrink-0 items-center justify-center rounded-xl bg-secondary text-secondary-foreground" aria-hidden>
            <QrCode className="size-5" />
          </span>
          <div className="grid gap-0.5">
            <DialogTitle>Tạo VietQR quyết toán</DialogTitle>
            <DialogDescription>
              {transfer.from} chuyển cho <strong>{transfer.to}</strong> ·{' '}
              <strong className="tabular-nums">{vnd(amountInt)}</strong>
            </DialogDescription>
          </div>
        </div>

        <div className="grid gap-3">
          <div className="grid gap-2 sm:grid-cols-2">
            <div className="grid gap-1">
              <Label htmlFor="qr-bank">Ngân hàng của {transfer.to}</Label>
              <Select
                id="qr-bank"
                value={bankCode}
                onChange={(e) => {
                  setBankCode(e.target.value);
                  setImgError(false);
                  persistIfNeeded(e.target.value, accountNumber, rememberLocal);
                }}
              >
                {VN_BANKS.map((b) => (
                  <option key={b.code} value={b.code}>
                    {b.name}
                  </option>
                ))}
              </Select>
            </div>
            <div className="grid gap-1">
              <Label htmlFor="qr-stk">Số tài khoản</Label>
              <Input
                id="qr-stk"
                inputMode="numeric"
                placeholder="VD: 1023456789"
                maxLength={25}
                value={accountNumber}
                onChange={(e) => {
                  const val = e.target.value;
                  setAccountNumber(val);
                  setImgError(false);
                  persistIfNeeded(bankCode, val, rememberLocal);
                }}
              />
            </div>
          </div>

          <div className="grid gap-1">
            <Label htmlFor="qr-note">Nội dung chuyển khoản</Label>
            <Input
              id="qr-note"
              maxLength={80}
              value={note}
              onChange={(e) => {
                setNote(e.target.value);
                setImgError(false);
              }}
            />
          </div>

          <label className="flex items-center gap-2 text-xs text-muted-foreground">
            <input
              type="checkbox"
              className="size-4 accent-[hsl(var(--primary))]"
              checked={rememberLocal}
              onChange={(e) => {
                setRememberLocal(e.target.checked);
                persistIfNeeded(bankCode, accountNumber, e.target.checked);
              }}
            />
            Nhớ ngân hàng & STK của {transfer.to} trên thiết bị này (localStorage)
          </label>

          <p className="flex items-start gap-2 rounded-xl border border-sky-200 bg-sky-50 p-2.5 text-xs text-sky-900 dark:border-sky-900 dark:bg-sky-950/60 dark:text-sky-100">
            <ShieldAlert className="mt-0.5 size-4 shrink-0" aria-hidden />
            Thông tin STK chỉ lưu trên máy đang thao tác, không lưu lên máy chủ và không lộ ra link chia sẻ công khai <code className="font-mono">/s/…</code>.
          </p>

          {qrUrl && online && !imgError ? (
            <div className="flex flex-col items-center gap-2 rounded-2xl border bg-white p-3">
              <img
                src={qrUrl}
                alt={`Mã VietQR chuyển ${vnd(amountInt)} cho ${transfer.to}`}
                className="max-h-72 w-auto rounded-lg object-contain"
                onError={() => setImgError(true)}
              />
              <p className="text-xs text-slate-600">Quét bằng ứng dụng ngân hàng để điền sẵn STK và số tiền</p>
            </div>
          ) : cleanStk.length >= 6 ? (
            <div className="flex items-start gap-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900 dark:border-amber-900 dark:bg-amber-950/60 dark:text-amber-100">
              {!online ? <WifiOff className="mt-0.5 size-4 shrink-0" /> : <AlertTriangle className="mt-0.5 size-4 shrink-0" />}
              <span>
                {!online
                  ? 'Thiết bị đang ngoại tuyến nên không tải được ảnh QR. Dùng các nút sao chép nhanh bên dưới.'
                  : 'Không tải được ảnh VietQR (kiểm tra lại mã ngân hàng/STK). Dùng các nút sao chép nhanh bên dưới.'}
              </span>
            </div>
          ) : (
            <p className="rounded-xl border border-dashed p-4 text-center text-sm text-muted-foreground">
              Nhập số tài khoản của <strong>{transfer.to}</strong> (tối thiểu 6 ký tự) để hiện mã VietQR.
            </p>
          )}

          {/* Fallback sao chép nhanh */}
          <div className="grid gap-1.5 rounded-xl border bg-muted/40 p-3 text-xs">
            <p className="font-semibold text-muted-foreground">Sao chép nhanh (dùng khi offline hoặc không quét được QR)</p>
            <div className="flex flex-wrap gap-2">
              <Button
                type="button"
                size="sm"
                variant="outline"
                disabled={!cleanStk}
                onClick={() => copyField(cleanStk, 'STK')}
              >
                <Copy className="size-3.5" /> STK: {cleanStk || '—'}
              </Button>
              <Button type="button" size="sm" variant="outline" onClick={() => copyField(String(amountInt), 'số tiền')}>
                <Copy className="size-3.5" /> {vnd(amountInt)}
              </Button>
              <Button type="button" size="sm" variant="outline" onClick={() => copyField(note.trim(), 'nội dung CK')}>
                <Copy className="size-3.5" /> Nội dung CK
              </Button>
            </div>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
