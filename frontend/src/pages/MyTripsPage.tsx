import { useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { CalendarDays, Clock, Compass, ExternalLink, Info, Link2, Luggage, MapPin, Pencil, Plus, Trash2, Users } from 'lucide-react';
import { AppHeader, Attribution } from '@/components/AppHeader';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { api } from '@/services/api';
import { storage } from '@/lib/storage';
import { addDays, formatTimeHm, viDate, viDateLong } from '@/lib/format';

const TONES = [
  'bg-emerald-50 text-emerald-700 ring-1 ring-inset ring-emerald-700/10 dark:bg-emerald-950/60 dark:text-emerald-300',
  'bg-orange-50 text-orange-700 ring-1 ring-inset ring-orange-600/10 dark:bg-orange-950/60 dark:text-orange-300',
  'bg-amber-50 text-amber-800 ring-1 ring-inset ring-amber-600/15 dark:bg-amber-950/60 dark:text-amber-300',
  'bg-teal-50 text-teal-700 ring-1 ring-inset ring-teal-700/10 dark:bg-teal-950/60 dark:text-teal-300',
];

async function copyLink(token: string) {
  const url = api.shareUrl(token);
  try {
    await navigator.clipboard.writeText(url);
    toast.success('Đã sao chép link chuyến đi');
  } catch {
    toast.error('Trình duyệt không cho sao chép, hãy chép thủ công: ' + url);
  }
}

/** Danh sách chuyến đi đã mở trên trình duyệt này (lưu ở localStorage, không cần tài khoản). */
export default function MyTripsPage() {
  const [trips, setTrips] = useState(storage.trips);
  return (
    <>
      <AppHeader />
      <main className="container grid gap-6 py-8 md:py-10">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div className="grid gap-2">
            <h1 className="text-[1.75rem] font-bold leading-tight tracking-tight md:text-display-md">Chuyến đi của tôi</h1>
            <p className="inline-flex w-fit items-center gap-1.5 rounded-full border border-black/[0.07] bg-card px-3.5 py-1.5 text-xs text-muted-foreground shadow-sm dark:border-white/[0.09]">
              <Info className="size-3.5 text-primary" aria-hidden /> Danh sách và bản xem ngoại tuyến lưu trên trình duyệt này.
            </p>
          </div>
          <Button variant="accent" size="lg" asChild>
            <Link to="/"><Plus /> Tạo chuyến đi mới</Link>
          </Button>
        </div>

        {trips.length === 0 ? (
          <div className="mx-auto flex w-full max-w-2xl flex-col items-center gap-4 rounded-2xl border border-dashed border-black/[0.12] bg-card/70 px-6 py-14 text-center shadow-sm dark:border-white/[0.14]">
            <span className="inline-flex size-16 items-center justify-center rounded-2xl bg-secondary text-primary ring-1 ring-inset ring-primary/15" aria-hidden>
              <Luggage className="size-7" />
            </span>
            <div className="grid gap-1">
              <p className="text-title-lg text-foreground">Chưa có chuyến đi nào được lưu</p>
              <p className="max-w-md text-pretty text-sm text-muted-foreground">
                Tìm điểm đến yêu thích và bấm "Lưu vào chuyến" để bắt đầu lập lịch cùng hội bạn.
              </p>
            </div>
            <Button size="lg" asChild>
              <Link to="/"><Compass /> Tìm điểm đến</Link>
            </Button>
          </div>
        ) : (
          <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 lg:gap-5">
            {trips.map((t, i) => {
              const snap = storage.getSnapshot(t.token);
              const snapTrip = snap?.trip;
              const dateRange = snapTrip
                ? `${viDate(t.startDate)} → ${viDate(addDays(t.startDate, snapTrip.nights))} (${snapTrip.nights} đêm)`
                : `Bắt đầu ${viDateLong(t.startDate)}`;
              return (
                <li key={t.token}>
                  <Card className="flex h-full flex-col gap-4 p-5 sm:hover:-translate-y-0.5 sm:hover:shadow-md">
                    <div className="flex items-start justify-between gap-2">
                      <span className={`inline-flex size-11 shrink-0 items-center justify-center rounded-xl ${TONES[i % TONES.length]}`} aria-hidden>
                        <Luggage className="size-5" />
                      </span>
                      <div className="flex flex-wrap justify-end gap-1.5">
                        {t.editCode && (
                          <Badge>
                            <Pencil className="size-3" /> Quyền sửa
                          </Badge>
                        )}
                        {snapTrip && <Badge variant="outline">Có bản offline</Badge>}
                      </div>
                    </div>

                    <div className="grid gap-1">
                      <Link
                        to={`/t/${t.token}`}
                        className="line-clamp-2 text-title-lg leading-snug text-foreground underline-offset-4 hover:text-primary hover:underline"
                      >
                        {t.name}
                      </Link>
                      <p className="inline-flex items-center gap-1.5 text-sm font-semibold text-primary">
                        <MapPin className="size-4 shrink-0" aria-hidden />
                        <span className="truncate">{t.destinationName}</span>
                      </p>
                    </div>

                    <div className="grid gap-1.5 border-y border-black/[0.06] py-3 text-xs text-muted-foreground tabular-nums dark:border-white/[0.08]">
                      <p className="inline-flex items-center gap-2">
                        <CalendarDays className="size-3.5 shrink-0 text-primary" aria-hidden />
                        <span>{dateRange}</span>
                      </p>
                      {snapTrip && (
                        <p className="inline-flex items-center gap-2">
                          <Users className="size-3.5 shrink-0 text-primary" aria-hidden />
                          <span>{snapTrip.people} người · {snapTrip.items.length} mục lịch trình</span>
                        </p>
                      )}
                      <p className="inline-flex items-center gap-2">
                        <Clock className="size-3.5 shrink-0" aria-hidden />
                        <span>
                          {snap?.lastSyncedAt
                            ? `Đồng bộ lúc ${formatTimeHm(snap.lastSyncedAt)}`
                            : `Lưu gần nhất ${formatTimeHm(t.savedAt)}`}
                        </span>
                      </p>
                    </div>

                    <div className="mt-auto grid gap-2">
                      <div className="grid grid-cols-2 gap-2">
                        <Button size="sm" className="min-h-10" asChild>
                          <Link to={`/t/${t.token}`}><ExternalLink /> Mở chuyến</Link>
                        </Button>
                        <Button size="sm" variant="outline" className="min-h-10" onClick={() => copyLink(t.token)}>
                          <Link2 /> Sao chép link
                        </Button>
                      </div>
                      <Button
                        size="sm"
                        variant="ghost"
                        className="text-muted-foreground hover:text-destructive"
                        onClick={() => {
                          storage.removeTrip(t.token);
                          setTrips(storage.trips());
                        }}
                      >
                        <Trash2 /> Xóa khỏi danh sách
                      </Button>
                    </div>
                  </Card>
                </li>
              );
            })}
          </ul>
        )}
      </main>
      <Attribution />
    </>
  );
}
