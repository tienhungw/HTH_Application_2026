import { PUSH_TYPE_CHAT, REFERENCE } from './types';

/**
 * D5: app tự nhóm thông báo theo type thành 3 tab (Bạn bè / CLB / Hệ thống), backend không đổi.
 * TODO(api): U11 (nhắc trước giờ hẹn 15 phút, bỏ lỡ lịch hẹn, buổi chạy được duyệt cho sự kiện) chưa có trong
 * NotificationType: khi backend thêm, loại lạ vẫn vào tab Hệ thống cho tới khi cập nhật bảng dưới.
 */
export type NotificationGroup = 'friends' | 'clubs' | 'system';

const FRIEND_TYPES = new Set<string>(['FRIEND_SOS', 'FRIEND_SOS_RESOLVED']);

export function groupOf(type: string | null | undefined): NotificationGroup {
  if (!type) {
    return 'system';
  }
  if (type.startsWith('FRIEND_REQUEST_') || type.startsWith('RUN_INVITATION_') || FRIEND_TYPES.has(type)) {
    return 'friends';
  }
  if (type.startsWith('CLUB_')) {
    return 'clubs';
  }
  return 'system';
}

/**
 * Nơi mở khi bấm thông báo (trong app hoặc push), theo type + referenceType + referenceId (social-service):
 * - FRIEND_REQUEST_* (USER, id người) → /social/friend/{userId}
 * - RUN_INVITATION_* (RUN_INVITATION, id lời mời; người kia = actor) → đoạn chat với người kia, nơi có thẻ "Lời mời chạy"
 *   (Chấp nhận / Từ chối ngay trên thẻ). Thiếu actor (push cũ): RECEIVED → popup lời mời C4; ACCEPTED / DECLINED →
 *   /social/run-dates
 * - FRIEND_SOS / FRIEND_SOS_RESOLVED (SOS, id cảnh báo; người gửi = actor) → Sheet SOS của bạn bè (dữ liệu từ thông
 *   báo: tên, thời điểm, link bản đồ trong nội dung); RESOLVED → nhãn "Đã an toàn"
 * - HEALTH_ALERT (RUN) → mở E5 nếu còn buổi chạy
 * - RUN_INTEGRITY_* (RUN, runId) → /run/{runId}
 * - CLUB_* có referenceType CLUB_EVENT → /clubs/events/{eventId}; CLUB → /clubs/{clubId}
 * - CHAT_MESSAGE (push, CONVERSATION) → /social/chat
 * - còn lại hoặc thiếu referenceId → null (ở lại danh sách).
 */
export type FriendSosTarget = {
  sosId: string;
  actorId: string | null;
  actorName: string | null;
  actorAvatar: string | null;
  body: string | null;
  createdAt: string | null;
  resolved: boolean;
};

export type NotificationTarget =
  | { kind: 'route'; path: string }
  | { kind: 'liveRun' }
  | { kind: 'invitation'; id: number }
  /** Mở đoạn chat 1-1; không mở được thì popup lời mời (nếu có id). */
  | { kind: 'chatWith'; userId: string; invitationId: number | null }
  | { kind: 'friendSos'; sos: FriendSosTarget };

export type NotificationLike = {
  type?: string | null;
  referenceType?: string | null;
  referenceId?: string | null;
  actor?: { userId?: string | null; displayName?: string | null; avatarUrl?: string | null } | null;
  body?: string | null;
  createdAt?: string | null;
};

const route = (path: string): NotificationTarget => ({ kind: 'route', path });

export function resolveNotificationTarget(n: NotificationLike): NotificationTarget | null {
  const type = n.type ?? '';
  const ref = n.referenceType ?? '';
  const id = n.referenceId ?? '';
  const actorId = n.actor?.userId ?? '';

  if (type === 'HEALTH_ALERT') {
    return { kind: 'liveRun' };
  }
  if (type === PUSH_TYPE_CHAT) {
    return id ? route('/social/chat') : null;
  }
  if (type === 'FRIEND_REQUEST_RECEIVED' || type === 'FRIEND_REQUEST_ACCEPTED') {
    return ref === REFERENCE.USER && id ? route(`/social/friend/${id}`) : null;
  }
  if (type.startsWith('RUN_INVITATION_') && actorId) {
    const invitationId = Number(id);
    return {
      kind: 'chatWith',
      userId: actorId,
      invitationId:
        type === 'RUN_INVITATION_RECEIVED' && Number.isInteger(invitationId) && invitationId > 0 ? invitationId : null,
    };
  }
  if (type === 'RUN_INVITATION_RECEIVED') {
    const invitationId = Number(id);
    return id && Number.isInteger(invitationId) && invitationId > 0 ? { kind: 'invitation', id: invitationId } : null;
  }
  if (type.startsWith('RUN_INVITATION_')) {
    return id ? route('/social/run-dates') : null;
  }
  if (type === 'FRIEND_SOS' || type === 'FRIEND_SOS_RESOLVED') {
    return id
      ? {
          kind: 'friendSos',
          sos: {
            sosId: id,
            actorId: actorId || null,
            actorName: n.actor?.displayName ?? null,
            actorAvatar: n.actor?.avatarUrl ?? null,
            body: n.body ?? null,
            createdAt: n.createdAt ?? null,
            resolved: type === 'FRIEND_SOS_RESOLVED',
          },
        }
      : null;
  }
  if (type.startsWith('RUN_INTEGRITY_')) {
    return ref === REFERENCE.RUN && id ? route(`/run/${id}`) : null;
  }
  if (type.startsWith('CLUB_')) {
    if (ref === REFERENCE.CLUB_EVENT && id) {
      return route(`/clubs/events/${id}`);
    }
    if (ref === REFERENCE.CLUB && id) {
      return route(`/clubs/${id}`);
    }
    return null;
  }
  return null;
}
