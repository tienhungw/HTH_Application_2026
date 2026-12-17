import type { components } from '@/types/api/social';

type S = components['schemas'];

/** DTO social-service (src/types/api/social.ts). */
export type AppNotification = S['NotificationResponse'];
export type NotificationPage = S['PageResponseNotificationResponse'];
export type NotificationType = NonNullable<AppNotification['type']>;
export type UnreadNotificationCount = S['UnreadNotificationCountResponse'];
export type ChatUnreadCount = S['UnreadCountResponse'];

/** Khung STOMP /user/queue/notifications (RealtimeNotificationEvent): notification null = chỉ cập nhật số chưa đọc. */
export type RealtimeNotificationEvent = { notification?: AppNotification | null; unreadCount?: number };

/** Dữ liệu trong push (PushServiceImpl / NotificationServiceImpl.deliver): không có id thông báo, không có actor. */
export type PushData = { type?: string; referenceType?: string; referenceId?: string; body?: string | null };

/** Mọi giá trị NotificationType.java (social-service). */
export const NOTIFICATION_TYPES = [
  'FRIEND_REQUEST_RECEIVED',
  'FRIEND_REQUEST_ACCEPTED',
  'RUN_INVITATION_RECEIVED',
  'RUN_INVITATION_ACCEPTED',
  'RUN_INVITATION_DECLINED',
  'CLUB_REQUEST_SUBMITTED',
  'CLUB_REQUEST_APPROVED',
  'CLUB_REQUEST_REJECTED',
  'CLUB_MEMBER_INVITED',
  'CLUB_EVENT_SUBMITTED',
  'CLUB_EVENT_PUBLISHED',
  'HEALTH_ALERT',
  'FRIEND_SOS',
  'FRIEND_SOS_RESOLVED',
  'REPORT_STATUS_UPDATED',
  'RUN_INTEGRITY_CLEARED',
  'RUN_INTEGRITY_CONFIRMED',
  'CLUB_JOIN_REQUEST_SUBMITTED',
  'CLUB_JOIN_REQUEST_APPROVED',
  'CLUB_JOIN_REQUEST_REJECTED',
  'CLUB_ROLE_CHANGED',
  'CLUB_MEMBER_REMOVED',
  'CLUB_LEADERSHIP_TRANSFERRED',
  'CLUB_CLUB_DELETED',
  'CLUB_EVENT_APPROVED',
  'CLUB_EVENT_REJECTED',
  'CLUB_EVENT_CANCELLED',
  'CLUB_EVENT_PAUSED',
  'CLUB_EVENT_RESUMED',
  'CLUB_NEW_POST',
  'CLUB_CLUB_SUSPENDED',
  'CLUB_CLUB_REACTIVATED',
  'CLUB_EVENT_RUN_FLAGGED',
  'CLUB_EVENT_RUN_DISQUALIFIED',
] as const satisfies readonly NotificationType[];

/** referenceType trong social-service (FriendServiceImpl, SosServiceImpl, RunInvitationServiceImpl, ...). */
export const REFERENCE = {
  USER: 'USER',
  SOS: 'SOS',
  RUN: 'RUN',
  RUN_INVITATION: 'RUN_INVITATION',
  CLUB: 'CLUB',
  CLUB_REQUEST: 'CLUB_REQUEST',
  CLUB_EVENT: 'CLUB_EVENT',
  CLUB_POST: 'CLUB_POST',
  REPORT: 'REPORT',
  CONVERSATION: 'CONVERSATION',
} as const;

/** Push tin nhắn mới (MessageServiceImpl.PUSH_TYPE_CHAT): không phải NotificationType. */
export const PUSH_TYPE_CHAT = 'CHAT_MESSAGE';
