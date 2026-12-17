import type { components as ClubApi } from '@/types/api/club';
import type { components as SocialApi } from '@/types/api/social';
import type { components as UserApi } from '@/types/api/user';

type S = SocialApi['schemas'];

/** DTO social-service / user-service / club-service (src/types/api). */
export type UserSummary = S['UserSummaryResponse'];
export type Friend = S['FriendResponse'];
export type FriendRequest = S['FriendRequestResponse'];
export type FriendPage = S['PageResponseFriendResponse'];
export type FriendRequestPage = S['PageResponseFriendRequestResponse'];
export type UserSearchItem = S['UserSearchItemResponse'];
export type UserSearchPage = S['PageResponseUserSearchItemResponse'];
export type Relationship = S['RelationshipResponse'];
export type RelationshipStatus = NonNullable<UserSearchItem['relationship']>;
export type Conversation = S['ConversationResponse'];
export type ConversationPage = S['PageResponseConversationResponse'];
export type ChatMessage = S['MessageResponse'];
export type MessagePage = S['CursorPageResponseMessageResponse'];
export type SendMessageRequest = S['SendMessageRequest'];
export type MessageType = NonNullable<ChatMessage['type']>;
export type RunInvitation = S['RunInvitationResponse'];
export type RunInvitationPage = S['PageResponseRunInvitationResponse'];
export type InvitationStatus = NonNullable<RunInvitation['status']>;
export type CreateReportRequest = S['CreateReportRequest'];
export type ReportResponse = S['ReportResponse'];
export type ReportPage = S['PageResponseReportResponse'];
export type PublicProfile = UserApi['schemas']['PublicProfileResponse'];
export type UserClubStats = ClubApi['schemas']['UserClubStatsResponse'];

/** Khung realtime /user/queue/* (Dto/Realtime của social-service). */
export type RealtimeMessageEvent = {
  eventType?: 'MESSAGE_CREATED' | 'MESSAGE_RECALLED' | string;
  message?: ChatMessage;
  conversationId?: string;
};
export type ReadReceiptEvent = { conversationId?: string; readerId?: string; readSeq?: number; readAt?: string };
export type TypingEvent = { conversationId?: string; userId?: string; typing?: boolean };
/** SEND /app/chats.typing (ChatStompController, TypingRequest). Server giới hạn 1 lần / giây / người. */
export type TypingRequest = { conversationId: string; typing: boolean };

/** Mã lỗi social-service (SocialErrorCode). */
export const SocialError = {
  USER_NOT_FOUND: 4001,
  ALREADY_FRIENDS: 4003,
  FRIEND_REQUEST_ALREADY_SENT: 4004,
  FRIEND_REQUEST_NOT_FOUND: 4005,
  NOT_FRIENDS: 4006,
  FRIEND_LIMIT_EXCEEDED: 4007,
  PENDING_REQUEST_LIMIT_EXCEEDED: 4008,
  USER_NOT_AVAILABLE: 4009,
  RUN_INVITATION_ALREADY_PENDING: 4011,
  RUN_INVITATION_NOT_PENDING: 4012,
  INVALID_SCHEDULE_TIME: 4013,
  MESSAGE_RECALL_NOT_ALLOWED: 4016,
  MESSAGE_RECALL_EXPIRED: 4017,
  MESSAGE_ALREADY_RECALLED: 4018,
  REPORT_LIMIT_EXCEEDED: 4033,
  /** user-service USER_NOT_FOUND */
  PROFILE_NOT_FOUND: 3014,
} as const;

/** Giới hạn theo DTO / cấu hình social-service. */
export const SOCIAL_LIMITS = {
  invitationMessageMax: 200, // CreateRunInvitationRequest
  scheduleMinAheadMinutes: 5, // run-invitation-min-schedule-ahead
  scheduleMaxAheadDays: 7, // run-invitation-max-schedule-ahead
  messageMax: 2000, // message-max-length
  voiceMaxSeconds: 60, // voice-max-seconds
  voiceMinSeconds: 1,
  reportTitleMin: 5,
  reportTitleMax: 150,
  reportContentMin: 10,
  reportContentMax: 2000,
  startBeforeMinutes: 15, // U10: nút "Bắt đầu" mở trước 15 phút
  recentKeywords: 10,
} as const;
