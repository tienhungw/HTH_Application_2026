import { api } from '@/lib/api-client';
import type { AppNotification, ChatUnreadCount, NotificationPage, UnreadNotificationCount } from './types';

const BASE = '/api/v1/notifications';

export const notificationsApi = {
  /** GET /notifications?unreadOnly&page&size (mới nhất trước). */
  list: (page: number, size: number, unreadOnly = false) =>
    api.get<NotificationPage>(BASE, { params: { unreadOnly, page, size } }),
  /** GET /notifications/unread-count */
  unreadCount: () => api.get<UnreadNotificationCount>(`${BASE}/unread-count`),
  /** PATCH /notifications/{id}/read */
  markRead: (id: number) => api.patch<AppNotification>(`${BASE}/${id}/read`),
  /** PATCH /notifications/read-all */
  markAllRead: () => api.patch<{ updatedCount?: number }>(`${BASE}/read-all`),
  /** DELETE /notifications/{id} */
  remove: (id: number) => api.delete<void>(`${BASE}/${id}`),
  /** GET /chats/unread-count (badge icon chat ở Trang chủ; màn chat làm ở giai đoạn 7). */
  chatUnreadCount: () => api.get<ChatUnreadCount>('/api/v1/chats/unread-count'),
};
