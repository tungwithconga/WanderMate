import { useCallback, useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { api } from '@/services/api';
import { ApiError } from '@/services/http';
import { storage } from '@/lib/storage';
import { useServerWakeContext } from '@/hooks/useServerWake';
import type { AddItemRequest, TransitInfo, TripView, UpdateItemRequest } from '@/types/api';

export const tripKey = (token: string) => ['trip', token] as const;

/** Mã sửa của chuyến (lưu trong localStorage của trình duyệt này). */
export function useEditCode(token?: string) {
  const [code, setCodeState] = useState<string | undefined>(() => (token ? storage.editCode(token) : undefined));
  const setCode = useCallback(
    (c: string | undefined) => {
      if (token) storage.setEditCode(token, c);
      setCodeState(c);
    },
    [token],
  );
  return [code, setCode] as const;
}

/**
 * Tải chuyến đi; tự làm mới mỗi 30 giây khi đang mở và khi quay lại tab.
 * Lưu snapshot vào localStorage sau mỗi lần tải thành công; khi offline hoặc máy chủ đang ngủ,
 * trả ngay snapshot cục bộ ở chế độ chỉ đọc (isOfflineSnapshot = true) và tự đồng bộ khi có mạng lại.
 */
export function useTrip(token?: string, editCode?: string) {
  const qc = useQueryClient();
  const wake = useServerWakeContext();

  const q = useQuery({
    queryKey: [...tripKey(token ?? ''), editCode ? 'edit' : 'view'],
    queryFn: async () => {
      try {
        const data = await api.getTrip(token!, editCode);
        storage.saveTripSnapshot(token!, data);
        return data;
      } catch (e) {
        if (e instanceof ApiError && e.status === 404) {
          storage.removeSnapshot(token!);
        }
        throw e;
      }
    },
    enabled: !!token,
    refetchInterval: 30_000,
    refetchOnWindowFocus: true,
    retry: (n, e) => !(e instanceof ApiError && (e.status === 404 || e.status === 429)) && n < 2,
  });

  // Tự đồng bộ ngầm khi server thức dậy hoặc thiết bị có mạng trở lại
  useEffect(() => {
    if (token && wake.state === 'ready' && wake.online) {
      qc.invalidateQueries({ queryKey: tripKey(token) });
    }
  }, [token, wake.state, wake.online, qc]);

  const snap = token ? storage.getSnapshot(token) : null;
  const is404 = q.isError && q.error instanceof ApiError && q.error.status === 404;
  const cachedTrip = !is404 ? snap?.trip : undefined;
  const hasLiveData = q.isSuccess && !!q.data;
  const isNetworkBlocked = !wake.online || (q.isError && !is404) || (wake.state !== 'ready' && !hasLiveData);
  const isOfflineSnapshot = !!cachedTrip && (!hasLiveData || !wake.online || (q.isError && !is404));
  const data = hasLiveData ? q.data : isNetworkBlocked || q.isPending ? cachedTrip : undefined;

  return {
    ...q,
    data,
    isOfflineSnapshot,
    lastSyncedAt: snap?.lastSyncedAt,
  };
}

/** Các thao tác sửa chuyến đi. Xung đột (409) thì tải lại và báo cho người dùng. */
export function useTripMutations(token: string | undefined, editCode: string | undefined) {
  const qc = useQueryClient();
  const onDone = (t: TripView) => {
    storage.saveTripSnapshot(t.shareToken, t);
    qc.setQueryData([...tripKey(t.shareToken), 'edit'], t);
    qc.setQueryData([...tripKey(t.shareToken), 'view'], { ...t, canEdit: false });
  };
  const onError = (e: Error) => {
    if (e instanceof ApiError && e.status === 409) {
      toast.info('Có người vừa sửa chuyến đi, đã tải lại dữ liệu mới.');
      qc.invalidateQueries({ queryKey: tripKey(token ?? '') });
    } else {
      toast.error(e.message);
    }
  };
  const need = () => {
    if (!token || !editCode) throw new ApiError('Cần mã sửa để thay đổi chuyến đi này', 403);
    return { token, editCode };
  };
  return {
    add: useMutation({
      mutationFn: (b: AddItemRequest) => {
        const { token: t, editCode: c } = need();
        return api.addItem(t, c, b);
      },
      onSuccess: onDone,
      onError,
    }),
    update: useMutation({
      mutationFn: ({ id, body }: { id: string; body: UpdateItemRequest }) => {
        const { token: t, editCode: c } = need();
        return api.updateItem(t, c, id, body);
      },
      onSuccess: onDone,
      onError,
    }),
    remove: useMutation({
      mutationFn: (id: string) => {
        const { token: t, editCode: c } = need();
        return api.deleteItem(t, c, id);
      },
      onSuccess: onDone,
      onError,
    }),
    rename: useMutation({
      mutationFn: (b: {
        name?: string;
        people?: number;
        transit?: TransitInfo;
        clearTransit?: boolean;
        albumUrl?: string;
        expectedVersion?: number;
      }) => {
        const { token: t, editCode: c } = need();
        return api.renameTrip(t, c, b);
      },
      onSuccess: onDone,
      onError,
    }),
  };
}
