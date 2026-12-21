import { useEffect } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { api } from '@/services/api';
import { ApiError } from '@/services/http';
import { storage } from '@/lib/storage';
import { useServerWakeContext } from '@/hooks/useServerWake';
import type { GroupView } from '@/types/api';

export const groupKey = (token: string) => ['group', token] as const;

/** Thành viên, khoản chi, bình chọn, đồ cần mang của một chuyến đi. Hỗ trợ xem từ snapshot khi offline. */
export function useGroup(token?: string) {
  const qc = useQueryClient();
  const wake = useServerWakeContext();

  const q = useQuery({
    queryKey: groupKey(token ?? ''),
    queryFn: async () => {
      const data = await api.getGroup(token!);
      storage.saveGroupSnapshot(token!, data);
      return data;
    },
    enabled: !!token,
    refetchInterval: 30_000,
    refetchOnWindowFocus: true,
    retry: (n, e) => !(e instanceof ApiError && (e.status === 404 || e.status === 429)) && n < 2,
  });

  useEffect(() => {
    if (token && wake.state === 'ready' && wake.online) {
      qc.invalidateQueries({ queryKey: groupKey(token) });
    }
  }, [token, wake.state, wake.online, qc]);

  const is404 = q.isError && q.error instanceof ApiError && q.error.status === 404;
  const cachedGroup = token && !is404 ? storage.getSnapshot(token)?.group : undefined;

  return {
    ...q,
    data: q.data ?? cachedGroup,
  };
}

/** Mọi thao tác nhóm đều trả về GroupView mới; lỗi hiện thông báo của máy chủ. */
export function useGroupAction(token: string | undefined, editCode: string | undefined) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (run: (token: string, code: string) => Promise<GroupView>) => {
      if (!token || !editCode) throw new ApiError('Cần mã sửa để thay đổi chuyến đi này', 403);
      return run(token, editCode);
    },
    onSuccess: (g) => {
      if (token) storage.saveGroupSnapshot(token, g);
      qc.setQueryData(groupKey(token ?? ''), g);
    },
    onError: (e: Error) => toast.error(e.message),
  });
}
