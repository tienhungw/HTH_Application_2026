import { router } from 'expo-router';
import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
  type InfiniteData,
  type QueryClient,
} from '@tanstack/react-query';
import { openLiveRunFromNotification } from '@/features/run';
import { openConversationWith } from '@/features/social';
import { useSocialSheets } from '@/stores/socialSheets';
import { notificationsApi } from './api';
import type { NotificationTarget } from './routing';
import type { AppNotification, NotificationPage } from './types';

export const notificationKeys = {
  all: ['notifications'] as const,
  list: ['notifications', 'list'] as const,
  unread: ['notifications', 'unread'] as const,
  chatUnread: ['notifications', 'chat-unread'] as const,
};
export const NOTIFICATION_PAGE_SIZE = 20;

type ListData = InfiniteData<NotificationPage, number>;

// ---------- Truy vấn ----------

/** GET /notifications cuộn vô hạn; tab lọc phía app theo groupOf(type). */
export function useNotificationList() {
  return useInfiniteQuery({
    queryKey: notificationKeys.list,
    queryFn: ({ pageParam }) => notificationsApi.list(pageParam, NOTIFICATION_PAGE_SIZE),
    initialPageParam: 0,
    getNextPageParam: (last, _all, lastParam) => (last.hasNext ? lastParam + 1 : undefined),
  });
}

/** Badge chuông: GET /notifications/unread-count (socket cập nhật ngay khi có thông báo mới). */
export function useUnreadCount(enabled = true) {
  return useQuery({
    queryKey: notificationKeys.unread,
    queryFn: async () => (await notificationsApi.unreadCount()).unreadCount ?? 0,
    enabled,
  });
}

/** Badge chat: GET /chats/unread-count (số tin chưa đọc). */
export function useChatUnreadCount(enabled = true) {
  return useQuery({
    queryKey: notificationKeys.chatUnread,
    queryFn: async () => (await notificationsApi.chatUnreadCount()).totalUnreadMessages ?? 0,
    enabled,
  });
}

// ---------- Cập nhật cache (lạc quan) ----------

const mapItems = (data: ListData | undefined, fn: (items: AppNotification[]) => AppNotification[]) =>
  data ? { ...data, pages: data.pages.map((p) => ({ ...p, items: fn(p.items ?? []) })) } : data;

/** Thông báo mới qua socket: chèn đầu trang 1 (bỏ trùng id). */
export function prependNotification(client: QueryClient, n: AppNotification) {
  client.setQueryData<ListData>(notificationKeys.list, (data) => {
    if (!data || data.pages.length === 0) {
      return data;
    }
    const exists = data.pages.some((p) => (p.items ?? []).some((x) => x.id === n.id));
    if (exists) {
      return data;
    }
    const [first, ...rest] = data.pages;
    return { ...data, pages: [{ ...first, items: [n, ...(first?.items ?? [])] }, ...rest] };
  });
}

export const setUnreadCount = (client: QueryClient, count: number) =>
  client.setQueryData<number>(notificationKeys.unread, Math.max(0, count));

function patchItem(client: QueryClient, id: number, patch: Partial<AppNotification>) {
  client.setQueryData<ListData>(notificationKeys.list, (data) =>
    mapItems(data, (items) => items.map((x) => (x.id === id ? { ...x, ...patch } : x))),
  );
}

/** Bỏ khỏi danh sách (xóa có hoàn tác): trả hàm khôi phục đúng vị trí cũ. */
export function removeFromCache(client: QueryClient, id: number): () => void {
  const before = client.getQueryData<ListData>(notificationKeys.list);
  const removed = before?.pages.flatMap((p) => p.items ?? []).find((x) => x.id === id);
  client.setQueryData<ListData>(notificationKeys.list, (data) =>
    mapItems(data, (items) => items.filter((x) => x.id !== id)),
  );
  if (removed && !removed.read) {
    setUnreadCount(client, (client.getQueryData<number>(notificationKeys.unread) ?? 1) - 1);
  }
  return () => {
    client.setQueryData<ListData>(notificationKeys.list, before);
    if (removed && !removed.read) {
      setUnreadCount(client, (client.getQueryData<number>(notificationKeys.unread) ?? 0) + 1);
    }
  };
}

// ---------- Lệnh ----------

/** PATCH /notifications/{id}/read: đánh dấu ngay trong cache và giảm badge, lỗi thì hoàn lại. */
export function useMarkRead() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (n: AppNotification) => notificationsApi.markRead(n.id as number),
    onMutate: (n) => {
      if (n.read || n.id === undefined) {
        return false;
      }
      patchItem(client, n.id, { read: true });
      setUnreadCount(client, (client.getQueryData<number>(notificationKeys.unread) ?? 1) - 1);
      return true;
    },
    onError: (_e, n, changed) => {
      if (changed && n.id !== undefined) {
        patchItem(client, n.id, { read: false });
        setUnreadCount(client, (client.getQueryData<number>(notificationKeys.unread) ?? 0) + 1);
      }
    },
  });
}

/** PATCH /notifications/read-all */
export function useMarkAllRead() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: notificationsApi.markAllRead,
    onMutate: () => {
      client.setQueryData<ListData>(notificationKeys.list, (data) =>
        mapItems(data, (items) => items.map((x) => ({ ...x, read: true }))),
      );
      setUnreadCount(client, 0);
    },
    onError: () => void client.invalidateQueries({ queryKey: notificationKeys.all }),
  });
}

export const deleteNotification = (id: number) => notificationsApi.remove(id);

// ---------- Điều hướng ----------

/** Thực hiện đích đã tính bởi resolveNotificationTarget. */
export async function navigateToTarget(target: NotificationTarget | null): Promise<boolean> {
  if (!target) {
    return false;
  }
  if (target.kind === 'liveRun') {
    return openLiveRunFromNotification();
  }
  if (target.kind === 'invitation') {
    useSocialSheets.getState().openInvitation(target.id);
    return true;
  }
  if (target.kind === 'chatWith') {
    try {
      await openConversationWith(target.userId);
      return true;
    } catch {
      if (target.invitationId !== null) {
        useSocialSheets.getState().openInvitation(target.invitationId);
        return true;
      }
      return false;
    }
  }
  if (target.kind === 'friendSos') {
    useSocialSheets.getState().openFriendSos(target.sos);
    return true;
  }
  router.push(target.path as never);
  return true;
}
