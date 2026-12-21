import { useState } from 'react';
import { toast } from 'sonner';
import { Bus, Check, ChevronDown, ChevronUp, Copy, ExternalLink, Images, Pencil } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Input, Label } from '@/components/ui/input';
import { safeExternalUrl } from '@/lib/format';
import type { TransitInfo, TripPlanMeta } from '@/types/api';

function extractMeta(plan: unknown): { transit?: TransitInfo; albumUrl?: string } {
  if (!plan || typeof plan !== 'object') return {};
  const p = plan as TripPlanMeta;
  return { transit: p.transit, albumUrl: typeof p.albumUrl === 'string' ? p.albumUrl : undefined };
}

/**
 * Thẻ gọn hiển thị & cập nhật thông tin di chuyển liên tỉnh và link Album ảnh chung (lưu trong trips.plan JSONB).
 */
export function TripLogisticsCard({
  plan,
  canEdit,
  busy,
  onSave,
}: {
  plan: unknown;
  canEdit: boolean;
  busy?: boolean;
  onSave: (payload: { transit?: TransitInfo; clearTransit?: boolean; albumUrl: string }) => void;
}) {
  const { transit, albumUrl } = extractMeta(plan);
  const albumHref = safeExternalUrl(albumUrl);
  const hasTransit = !!(transit && (transit.mode || transit.carrierOrCode || transit.meetTime || transit.pickupPoint || transit.note));
  const [editing, setEditing] = useState(false);

  const [mode, setMode] = useState(transit?.mode ?? '');
  const [carrier, setCarrier] = useState(transit?.carrierOrCode ?? '');
  const [meetTime, setMeetTime] = useState(transit?.meetTime ?? '');
  const [pickup, setPickup] = useState(transit?.pickupPoint ?? '');
  const [note, setNote] = useState(transit?.note ?? '');
  const [album, setAlbum] = useState(albumUrl ?? '');

  if (!canEdit && !hasTransit && !albumHref) return null;

  const openEditor = () => {
    setMode(transit?.mode ?? '');
    setCarrier(transit?.carrierOrCode ?? '');
    setMeetTime(transit?.meetTime ?? '');
    setPickup(transit?.pickupPoint ?? '');
    setNote(transit?.note ?? '');
    setAlbum(albumUrl ?? '');
    setEditing((v) => !v);
  };

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmedAlbum = album.trim();
    if (trimmedAlbum && !safeExternalUrl(trimmedAlbum)) {
      toast.error('Link album ảnh phải bắt đầu bằng http:// hoặc https://');
      return;
    }
    const hasAnyTransit = !!(mode.trim() || carrier.trim() || meetTime.trim() || pickup.trim() || note.trim());
    onSave({
      transit: hasAnyTransit
        ? {
            mode: mode.trim() || undefined,
            carrierOrCode: carrier.trim() || undefined,
            meetTime: meetTime.trim() || undefined,
            pickupPoint: pickup.trim() || undefined,
            note: note.trim() || undefined,
          }
        : undefined,
      clearTransit: !hasAnyTransit,
      albumUrl: trimmedAlbum,
    });
    setEditing(false);
    toast.success('Đã lưu thông tin di chuyển & album');
  };

  return (
    <Card className="p-4 sm:p-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="flex items-center gap-2 text-title-md">
          <Bus className="size-4 text-primary" aria-hidden /> Di chuyển đi/về & Album ảnh chung
        </h2>
        {canEdit && (
          <Button type="button" size="sm" variant="ghost" className="no-print h-8 text-xs" onClick={openEditor}>
            {editing ? <ChevronUp className="size-3.5" /> : <Pencil className="size-3.5" />}
            {editing ? 'Đóng' : hasTransit || albumHref ? 'Sửa' : 'Thêm thông tin'}
            {!editing && <ChevronDown className="size-3.5" />}
          </Button>
        )}
      </div>

      {!editing && (
        <div className="mt-3 grid gap-3 sm:grid-cols-2">
          <div className="grid gap-1 rounded-xl border bg-background p-3 text-sm">
            <p className="text-xs font-semibold text-muted-foreground">Di chuyển liên tỉnh</p>
            {hasTransit && transit ? (
              <>
                <p className="font-semibold">
                  {[transit.mode, transit.carrierOrCode].filter(Boolean).join(' · ') || 'Đã có thông tin'}
                </p>
                {(transit.meetTime || transit.pickupPoint) && (
                  <p className="text-xs text-muted-foreground">
                    {transit.meetTime ? `Tập trung: ${transit.meetTime}` : ''}
                    {transit.meetTime && transit.pickupPoint ? ' · ' : ''}
                    {transit.pickupPoint ? `Điểm đón: ${transit.pickupPoint}` : ''}
                  </p>
                )}
                {transit.note && <p className="text-xs">{transit.note}</p>}
              </>
            ) : (
              <p className="text-xs text-muted-foreground">Chưa ghi giờ xe/chuyến bay và điểm tập trung.</p>
            )}
          </div>

          <div className="grid content-between gap-2 rounded-xl border bg-background p-3 text-sm">
            <div>
              <p className="text-xs font-semibold text-muted-foreground">Album ảnh chung</p>
              {!albumHref && (
                <p className="mt-1 text-xs text-muted-foreground">Chưa gắn link Google Photos / Drive chung của nhóm.</p>
              )}
            </div>
            {albumHref && (
              <div className="flex flex-wrap gap-2">
                <Button size="sm" variant="soft" asChild>
                  <a href={albumHref} target="_blank" rel="noopener noreferrer">
                    <Images className="size-3.5" /> Mở album ảnh <ExternalLink className="size-3" />
                  </a>
                </Button>
                <Button
                  size="sm"
                  variant="outline"
                  onClick={async () => {
                    try {
                      await navigator.clipboard.writeText(albumHref);
                      toast.success('Đã sao chép link album');
                    } catch {
                      toast.error('Không sao chép được link');
                    }
                  }}
                >
                  <Copy className="size-3.5" /> Sao chép
                </Button>
              </div>
            )}
          </div>
        </div>
      )}

      {editing && (
        <form className="no-print mt-3 grid gap-3 border-t pt-3" onSubmit={handleSave}>
          <div className="grid gap-2 sm:grid-cols-2">
            <div className="grid gap-1">
              <Label htmlFor="tr-mode">Phương tiện</Label>
              <Input id="tr-mode" placeholder="VD: Xe limousine, Máy bay, Tàu hỏa" maxLength={60} value={mode} onChange={(e) => setMode(e.target.value)} />
            </div>
            <div className="grid gap-1">
              <Label htmlFor="tr-carrier">Nhà xe / Mã chuyến</Label>
              <Input id="tr-carrier" placeholder="VD: Thành Bưởi / VN1380" maxLength={80} value={carrier} onChange={(e) => setCarrier(e.target.value)} />
            </div>
            <div className="grid gap-1">
              <Label htmlFor="tr-time">Giờ tập trung</Label>
              <Input id="tr-time" placeholder="VD: 21:30 tối T6" maxLength={60} value={meetTime} onChange={(e) => setMeetTime(e.target.value)} />
            </div>
            <div className="grid gap-1">
              <Label htmlFor="tr-pickup">Điểm đón</Label>
              <Input id="tr-pickup" placeholder="VD: Cổng 2 Bến xe Miền Đông" maxLength={160} value={pickup} onChange={(e) => setPickup(e.target.value)} />
            </div>
            <div className="grid gap-1 sm:col-span-2">
              <Label htmlFor="tr-note">Ghi chú di chuyển</Label>
              <Input id="tr-note" placeholder="VD: Nhớ mang CCCD, tập trung trước 30 phút" maxLength={300} value={note} onChange={(e) => setNote(e.target.value)} />
            </div>
            <div className="grid gap-1 sm:col-span-2">
              <Label htmlFor="tr-album">Link Album ảnh chung (http/https)</Label>
              <Input id="tr-album" type="url" placeholder="https://photos.app.goo.gl/..." maxLength={500} value={album} onChange={(e) => setAlbum(e.target.value)} />
            </div>
          </div>
          <div className="flex justify-end gap-2">
            <Button type="button" size="sm" variant="outline" onClick={() => setEditing(false)}>
              Hủy
            </Button>
            <Button type="submit" size="sm" disabled={busy}>
              <Check className="size-3.5" /> Lưu
            </Button>
          </div>
        </form>
      )}
    </Card>
  );
}
