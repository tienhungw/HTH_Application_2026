import { NotificationFeedbackType, notificationAsync } from 'expo-haptics';
import { useQueryClient } from '@tanstack/react-query';
import {
  NOTIFICATIONS_QUEUE,
  resolveNotificationTarget,
  useSocialSubscription,
  type RealtimeNotificationEvent,
} from '@/features/notifications';
import { useMyProfile } from '@/features/profile';
import { useSession } from '@/stores/session';
import { useSocialSheets } from '@/stores/socialSheets';
import { applyIncomingMessage, applyReadReceipt, invalidateRelations, socialKeys } from '../hooks';
import type { ReadReceiptEvent, RealtimeMessageEvent } from '../types';
import { FriendSosSheet } from './FriendSosSheet';
import { RunInvitationSheet } from './Invitations';

/**
 * Đặt MỘT lần trong src/app/_layout.tsx, bên trong SocialSocketProvider (cùng kết nối /ws/social, không mở kết nối thứ
 * hai). Nhận:
 * - /user/queue/messages: tin mới / thu hồi → cache tin, danh sách hội thoại (lên đầu, unread), badge chat Trang chủ;
 * - /user/queue/read-receipts: người kia đã xem tới seq → "Đã xem";
 * - /user/queue/notifications: FRIEND_REQUEST_* → làm mới bạn bè / lời mời; RUN_INVITATION_* → làm mới F6;
 *   FRIEND_SOS khi app đang mở → hiện ngay Sheet SOS + rung mạnh; FRIEND_SOS_RESOLVED → "Đã an toàn".
 * Vẽ luôn hai Sheet toàn cục: lời mời chạy C4 và SOS của bạn bè.
 */
export const MESSAGES_QUEUE = '/user/queue/messages';
export const READ_RECEIPTS_QUEUE = '/user/queue/read-receipts';
export const TYPING_QUEUE = '/user/queue/typing';

export function ChatRealtime() {
  const client = useQueryClient();
  const signedIn = useSession((s) => s.status === 'signedIn');
  const accountId = useSession((s) => s.account?.id ?? null);
  const profile = useMyProfile({ enabled: signedIn });
  const myId = profile.data?.userId ?? accountId;

  useSocialSubscription(MESSAGES_QUEUE, (body) => {
    const event = (body ?? {}) as RealtimeMessageEvent;
    if (event.message) {
      applyIncomingMessage(
        client,
        { ...event.message, conversationId: event.message.conversationId ?? event.conversationId },
        myId,
        event.eventType === 'MESSAGE_RECALLED',
      );
    }
  });

  useSocialSubscription(READ_RECEIPTS_QUEUE, (body) => {
    const event = (body ?? {}) as ReadReceiptEvent;
    if (event.conversationId && typeof event.readSeq === 'number') {
      applyReadReceipt(client, event.conversationId, event.readSeq);
    }
  });

  useSocialSubscription(NOTIFICATIONS_QUEUE, (body) => {
    const n = ((body ?? {}) as RealtimeNotificationEvent).notification;
    const type = n?.type ?? '';
    if (type.startsWith('FRIEND_REQUEST_')) {
      invalidateRelations(client);
    } else if (type.startsWith('RUN_INVITATION_')) {
      void client.invalidateQueries({ queryKey: socialKeys.invitationsAll });
    } else if (type === 'FRIEND_SOS' && n) {
      const target = resolveNotificationTarget(n);
      if (target?.kind === 'friendSos') {
        useSocialSheets.getState().openFriendSos(target.sos);
        void notificationAsync(NotificationFeedbackType.Error).catch(() => undefined);
      }
    } else if (type === 'FRIEND_SOS_RESOLVED' && n?.referenceId) {
      useSocialSheets.getState().markSosResolved(n.referenceId);
    }
  });

  return (
    <>
      <RunInvitationSheet />
      <FriendSosSheet />
    </>
  );
}
