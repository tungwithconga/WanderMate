import { useQuery } from '@tanstack/react-query';
import { CloudRain, Loader2, MapPin, Plus, Replace } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/sheet';
import { api } from '@/services/api';
import { storage } from '@/lib/storage';
import { CATEGORY_TO_ITEM } from '@/lib/labels';
import { mapsUrl } from '@/lib/format';
import type { AddItemRequest, PlaceDto, TripItemView } from '@/types/api';

/**
 * Modal gợi ý 3–5 điểm trong nhà / quán cafe gần nhất (~2 km) từ cache (0 credit Geoapify).
 * Cho phép thay thế điểm ngoài trời (chuyển điểm cũ sang SKIPPED) hoặc thêm vào cùng buổi.
 */
export function IndoorAlternativesModal({
  token,
  item,
  onClose,
  onAdd,
  onReplace,
  busy,
}: {
  token: string;
  item: TripItemView | null;
  onClose: () => void;
  onAdd: (req: AddItemRequest) => void;
  onReplace: (oldItem: TripItemView, req: AddItemRequest) => void;
  busy?: boolean;
}) {
  const q = useQuery({
    queryKey: ['indoor-alt', token, item?.id],
    queryFn: () => api.indoorAlternatives(token, item!.lat!, item!.lon!, item!.placeId),
    enabled: !!item && item.lat != null && item.lon != null,
    staleTime: 5 * 60_000,
  });

  if (!item) return null;

  const toAddReq = (p: PlaceDto): AddItemRequest => ({
    itemType: CATEGORY_TO_ITEM[p.category],
    placeId: p.id,
    name: p.name,
    lat: p.lat,
    lon: p.lon,
    dayIndex: item.dayIndex,
    slot: item.slot,
    phone: p.phone,
    note: `Phương án trong nhà gần ${item.name}`,
    addedBy: storage.displayName() || undefined,
    status: 'CONFIRMED',
  });

  return (
    <Dialog open={!!item} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[88vh] overflow-y-auto">
        <div className="flex items-start gap-3 pr-8">
          <span className="inline-flex size-10 shrink-0 items-center justify-center rounded-xl bg-sky-500/15 text-sky-300 ring-1 ring-inset ring-sky-400/25" aria-hidden>
            <CloudRain className="size-5" />
          </span>
          <div className="grid gap-0.5">
            <DialogTitle>Đổi điểm trong nhà gần đây</DialogTitle>
            <DialogDescription>
              Gợi ý quán cafe / điểm trong nhà trong bán kính ~2 km quanh <strong>{item.name}</strong> (dùng dữ liệu đã lưu, không tốn lượt tìm kiếm).
            </DialogDescription>
          </div>
        </div>

        {q.isLoading && (
          <p className="flex items-center gap-2 py-4 text-sm text-muted-foreground">
            <Loader2 className="size-4 animate-spin" /> Đang tìm điểm trong nhà gần đây…
          </p>
        )}

        {q.isError && (
          <p className="rounded-xl border border-destructive/30 bg-destructive/5 p-3 text-sm text-destructive">
            Không tải được gợi ý: {(q.error as Error).message}
          </p>
        )}

        {q.isSuccess && q.data.length === 0 && (
          <p className="rounded-xl border border-dashed p-4 text-sm text-muted-foreground">
            Chưa có điểm trong nhà/quán cafe nào trong bán kính 2 km ở dữ liệu đã cache cho điểm đến này. Bạn có thể mở trang tìm gợi ý để xem thêm.
          </p>
        )}

        {q.isSuccess && q.data.length > 0 && (
          <ul className="grid gap-2.5">
            {q.data.map(({ place, distanceKm }) => (
              <li key={place.id} className="grid gap-2 rounded-2xl border bg-background p-3">
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0">
                    <p className="font-semibold">{place.name}</p>
                    <p className="text-xs text-muted-foreground">
                      {place.category === 'CAFE' ? 'Quán cafe' : place.category === 'FOOD' ? 'Quán ăn' : 'Điểm trong nhà'}
                      {place.address ? ` · ${place.address}` : ''}
                    </p>
                    {place.openingHours && (
                      <p className="mt-0.5 text-xs text-muted-foreground">Giờ mở cửa: {place.openingHours}</p>
                    )}
                  </div>
                  <Badge variant="soft" className="shrink-0 tabular-nums">
                    {distanceKm} km
                  </Badge>
                </div>
                <div className="flex flex-wrap items-center justify-end gap-1.5">
                  <Button size="sm" variant="ghost" asChild>
                    <a href={mapsUrl(place.name, place.lat, place.lon)} target="_blank" rel="noopener noreferrer">
                      <MapPin className="size-3.5" /> Bản đồ
                    </a>
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={busy}
                    onClick={() => {
                      onAdd(toAddReq(place));
                      onClose();
                    }}
                  >
                    <Plus className="size-3.5" /> Thêm vào buổi
                  </Button>
                  <Button
                    size="sm"
                    disabled={busy}
                    onClick={() => {
                      onReplace(item, toAddReq(place));
                      onClose();
                    }}
                  >
                    <Replace className="size-3.5" /> Thay thế điểm này
                  </Button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </DialogContent>
    </Dialog>
  );
}
