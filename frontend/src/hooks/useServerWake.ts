import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { api } from '@/services/api';

export type WakeState = 'checking' | 'waking' | 'ready' | 'failed';

export interface ServerWakeInfo {
  state: WakeState;
  seconds: number;
  online: boolean;
  retry: () => void;
}

export const ServerWakeContext = createContext<ServerWakeInfo>({
  state: 'ready',
  seconds: 0,
  online: true,
  retry: () => undefined,
});

export function useServerWakeContext() {
  return useContext(ServerWakeContext);
}

/**
 * Render Free tắt máy chủ sau 15 phút không dùng; lần đầu mở có thể chờ ~1 phút.
 * Gọi /api/health, quá 3 giây chưa trả lời thì báo "đang đánh thức" và tự thử lại.
 * Theo dõi thêm trạng thái mạng (online/offline) để tự kết nối lại khi có sóng.
 */
export function useServerWake(): ServerWakeInfo {
  const [state, setState] = useState<WakeState>('checking');
  const [seconds, setSeconds] = useState(0);
  const [attempt, setAttempt] = useState(0);
  const [online, setOnline] = useState(() => (typeof navigator === 'undefined' ? true : navigator.onLine));

  const retry = useCallback(() => {
    setState('checking');
    setSeconds(0);
    setAttempt((a) => a + 1);
  }, []);

  useEffect(() => {
    const onOnline = () => {
      setOnline(true);
      setState((prev) => {
        if (prev !== 'ready') {
          setSeconds(0);
          setAttempt((a) => a + 1);
          return 'checking';
        }
        return prev;
      });
    };
    const onOffline = () => setOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  useEffect(() => {
    let cancelled = false;
    const started = Date.now();
    const slow = setTimeout(() => !cancelled && setState((s) => (s === 'checking' ? 'waking' : s)), 3_000);
    const tick = setInterval(() => !cancelled && setSeconds(Math.round((Date.now() - started) / 1000)), 1_000);

    const loop = async () => {
      while (!cancelled && Date.now() - started < 180_000) {
        if (typeof navigator !== 'undefined' && !navigator.onLine) {
          await new Promise((r) => setTimeout(r, 3_000));
          continue;
        }
        try {
          await api.health();
          if (!cancelled) setState('ready');
          return;
        } catch {
          await new Promise((r) => setTimeout(r, 4_000));
        }
      }
      if (!cancelled) setState('failed');
    };
    loop();
    return () => {
      cancelled = true;
      clearTimeout(slow);
      clearInterval(tick);
    };
  }, [attempt]);

  return { state, seconds, online, retry };
}
