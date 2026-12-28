import { lazy, Suspense } from 'react';
import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Toaster } from 'sonner';
import { WakeScreen } from '@/components/WakeScreen';
import { ServerWakeContext, useServerWake } from '@/hooks/useServerWake';
import { ApiError } from '@/services/http';
import SearchPage from '@/pages/SearchPage';

const ResultsPage = lazy(() => import('@/pages/ResultsPage'));
const TripPage = lazy(() => import('@/pages/TripPage'));
const MyTripsPage = lazy(() => import('@/pages/MyTripsPage'));
const NotFound = lazy(() => import('@/pages/NotFound'));

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: (n, e) => !(e instanceof ApiError && e.status && e.status < 500) && n < 2,
      refetchOnWindowFocus: false,
    },
  },
});

export default function App() {
  const wake = useServerWake();
  return (
    <QueryClientProvider client={queryClient}>
      <ServerWakeContext.Provider value={wake}>
        <BrowserRouter>
          <div className="min-h-screen w-full overflow-x-hidden">
            <WakeScreen {...wake} />
            <Suspense fallback={<div className="p-8 text-center text-muted-foreground">Đang tải…</div>}>
              <Routes>
                <Route path="/" element={<SearchPage />} />
                <Route path="/d" element={<ResultsPage />} />
                <Route path="/t/:token" element={<TripPage />} />
                <Route path="/chuyen-di" element={<MyTripsPage />} />
                <Route path="*" element={<NotFound />} />
              </Routes>
            </Suspense>
            <Toaster richColors position="top-center" closeButton />
          </div>
        </BrowserRouter>
      </ServerWakeContext.Provider>
    </QueryClientProvider>
  );
}
