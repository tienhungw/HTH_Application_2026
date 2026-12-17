import { createContext, useContext, useEffect, useRef, useState, type ReactNode } from 'react';
import { AppState } from 'react-native';
import { router } from 'expo-router';
import { ImpactFeedbackStyle, impactAsync } from 'expo-haptics';
import { addNotificationResponseReceivedListener, getLastNotificationResponse } from 'expo-notifications';
import { useQueryClient } from '@tanstack/react-query';
import { toast } from '@/components/ui';
import { invalidateClubQueriesForNotification } from './clubInvalidation';
import { registerPushToken, setupPushChannels } from '@/lib/push';
import { createStompConnection, type MessageHandler, type StompConnection } from '@/lib/stomp';
import { useSession } from '@/stores/session';
import { navigateToTarget, notificationKeys, prependNotification, setUnreadCount } from './hooks';
import { resolveNotificationTarget } from './routing';
import type { PushData, RealtimeNotificationEvent } from './types';

/**
 * MỘT kết nối /ws/social cho cả app (APP_SPEC 1.4): mở khi session = signedIn VÀ app ở foreground; vào nền / đăng xuất
 * thì ngắt. Giai đoạn này đăng ký /user/queue/notifications (thông báo mới, số chưa đọc) và /user/queue/errors.
 * Giai đoạn 7 dùng useSocialSubscription('/user/queue/messages' | '/read-receipts' | '/typing', handler) trên CÙNG kết
 * nối này (không mở kết nối thứ hai).
 * Push: tạo kênh Android lúc khởi động; đăng ký token khi đã đăng nhập; bấm push (app nền hoặc mở lạnh) → chờ
 * session signedIn rồi điều hướng theo resolveNotificationTarget (không xác định → màn Thông báo).
 */
export const NOTIFICATIONS_QUEUE = '/user/queue/notifications';
export const ERRORS_QUEUE = '/user/queue/errors';

const SocialSocketContext = createContext<StompConnection | null>(null);

/** data của push + nội dung hiển thị (FRIEND_SOS: link bản đồ nằm trong nội dung). */
function pushDataOf(content: { data?: unknown; body?: string | null }): PushData {
  return { ...((content.data ?? {}) as PushData), body: content.body ?? null };
}

export type SocialSocketProviderProps = {
  children: ReactNode;
  /** Thay kết nối (test). */
  connectionFactory?: typeof createStompConnection;
};

function useForeground(): boolean {
  const [foreground, setForeground] = useState(AppState.currentState === 'active');
  useEffect(() => {
    const sub = AppState.addEventListener('change', (s) => setForeground(s === 'active'));
    return () => sub.remove();
  }, []);
  return foreground;
}

export function SocialSocketProvider({
  children,
  connectionFactory = createStompConnection,
}: SocialSocketProviderProps) {
  const client = useQueryClient();
  const status = useSession((s) => s.status);
  const foreground = useForeground();
  const [connection] = useState(() => connectionFactory('/ws/social'));
  // Mở lạnh bằng push: đọc ngay lúc dựng provider
  const [pendingPush, setPendingPush] = useState<PushData | null>(() => {
    const last = getLastNotificationResponse();
    return last ? pushDataOf(last.notification.request.content) : null;
  });
  const handledPush = useRef<PushData | null>(null);
  const signedIn = status === 'signedIn';

  // Kết nối theo phiên + foreground
  useEffect(() => {
    if (signedIn && foreground) {
      connection.connect();
    } else {
      connection.disconnect();
    }
  }, [connection, signedIn, foreground]);
  useEffect(() => () => connection.disconnect(), [connection]);

  // Thông báo mới: chèn đầu danh sách, cập nhật badge, rung nhẹ, banner trong app
  useEffect(() => {
    const offNotifications = connection.subscribe(NOTIFICATIONS_QUEUE, (body) => {
      const event = (body ?? {}) as RealtimeNotificationEvent;
      if (typeof event.unreadCount === 'number') {
        setUnreadCount(client, event.unreadCount);
      }
      if (event.notification) {
        prependNotification(client, event.notification);
        invalidateClubQueriesForNotification(client, event.notification);
        void impactAsync(ImpactFeedbackStyle.Light).catch(() => undefined);
        if (event.notification.title) {
          toast.show(event.notification.title);
        }
      }
    });
    const offErrors = connection.subscribe(ERRORS_QUEUE, (_body, raw) => {
      if (__DEV__) {
        console.warn('[ws/social] error', raw);
      }
    });
    return () => {
      offNotifications();
      offErrors();
    };
  }, [client, connection]);

  // Push: kênh + đăng ký token sau khi đăng nhập
  useEffect(() => {
    void setupPushChannels();
  }, []);
  useEffect(() => {
    if (signedIn) {
      void registerPushToken();
      void client.invalidateQueries({ queryKey: notificationKeys.unread });
    }
  }, [client, signedIn]);

  // Bấm push khi app đang nền
  useEffect(() => {
    const sub = addNotificationResponseReceivedListener((response) => {
      setPendingPush(pushDataOf(response.notification.request.content));
    });
    return () => sub.remove();
  }, []);
  useEffect(() => {
    if (!pendingPush || !signedIn || handledPush.current === pendingPush) {
      return;
    }
    handledPush.current = pendingPush;
    void navigateToTarget(resolveNotificationTarget(pendingPush)).then((done) => {
      if (!done) {
        router.push('/notifications');
      }
      setPendingPush(null);
    });
  }, [pendingPush, signedIn]);

  return <SocialSocketContext.Provider value={connection}>{children}</SocialSocketContext.Provider>;
}

/** Đăng ký thêm kênh trên kết nối /ws/social dùng chung (giai đoạn 7: messages, read-receipts, typing). */
export function useSocialSubscription(destination: string, handler: MessageHandler) {
  const connection = useContext(SocialSocketContext);
  const ref = useRef(handler);
  useEffect(() => {
    ref.current = handler;
  });
  useEffect(() => {
    if (!connection) {
      return;
    }
    return connection.subscribe(destination, (body, raw) => ref.current(body, raw));
  }, [connection, destination]);
}

/** Gửi khung STOMP trên kết nối /ws/social dùng chung (ví dụ SEND /app/chats.typing). */
export function useSocialPublish(): (destination: string, body: unknown) => void {
  const connection = useContext(SocialSocketContext);
  return (destination, body) => connection?.publish(destination, body);
}
