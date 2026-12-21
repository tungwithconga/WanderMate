import { Link } from 'react-router-dom';
import { Home } from 'lucide-react';
import { AppHeader } from '@/components/AppHeader';
import { Button } from '@/components/ui/button';

export default function NotFound() {
  return (
    <>
      <AppHeader />
      <main className="container py-16 md:py-24">
        <div className="mx-auto flex max-w-2xl flex-col items-center gap-5 rounded-2xl border bg-card p-6 text-center shadow-sm sm:flex-row sm:text-left md:p-8">
          <span className="inline-flex h-20 w-24 shrink-0 items-center justify-center rounded-2xl bg-secondary text-[2rem] font-bold text-secondary-foreground tabular-nums">404</span>
          <div className="grid flex-1 gap-1">
            <h1 className="text-headline-lg">Không tìm thấy trang</h1>
            <p className="text-sm text-muted-foreground">Đường dẫn bạn truy cập có thể đã bị thay đổi hoặc không còn tồn tại.</p>
          </div>
          <Button asChild><Link to="/"><Home /> Về trang chủ</Link></Button>
        </div>
      </main>
    </>
  );
}
