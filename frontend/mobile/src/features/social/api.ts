import { api } from '@/lib/api-client';
import type {
  ChatMessage,
  Conversation,
  ConversationPage,
  CreateReportRequest,
  ReportPage,
  ReportResponse,
  Friend,
  FriendPage,
  FriendRequest,
  FriendRequestPage,
  MessagePage,
  PublicProfile,
  Relationship,
  RunInvitation,
  RunInvitationPage,
  SendMessageRequest,
  UserClubStats,
  UserSearchPage,
} from './types';

const V1 = '/api/v1';
const enc = encodeURIComponent;

/** social-service (bạn bè, tìm kiếm, chat, lời mời chạy, báo cáo), user-service, club-service. */
export const socialApi = {
  // ---- Bạn bè ----
  friends: (page: number, size: number, keyword?: string) =>
    api.get<FriendPage>(`${V1}/friends`, { params: { page, size, ...(keyword ? { keyword } : {}) } }),
  requests: (direction: 'RECEIVED' | 'SENT', page: number, size: number) =>
    api.get<FriendRequestPage>(`${V1}/friends/requests`, { params: { direction, page, size } }),
  sendRequest: (targetUserId: string) => api.post<FriendRequest>(`${V1}/friends/requests`, { targetUserId }),
  respondRequest: (userId: string, action: 'ACCEPT' | 'DECLINE') =>
    api.patch<Friend>(`${V1}/friends/requests/${enc(userId)}`, { action }),
  cancelRequest: (userId: string) => api.delete<void>(`${V1}/friends/requests/${enc(userId)}`),
  unfriend: (userId: string) => api.delete<void>(`${V1}/friends/${enc(userId)}`),
  /** excludeFriends: bỏ người đã là bạn ngay ở server (bộ lọc "Chưa là bạn bè"), phân trang đúng. */
  search: (keyword: string, page: number, size: number, signal?: AbortSignal, excludeFriends = false) =>
    api.get<UserSearchPage>(`${V1}/social/users/search`, {
      params: { keyword, page, size, ...(excludeFriends ? { excludeFriends } : {}) },
      signal,
    }),
  /** GET /social/users/suggestions: người chưa có quan hệ với mình, nhiều bạn chung trước (relationship = NONE). */
  suggestions: (page: number, size: number) =>
    api.get<UserSearchPage>(`${V1}/social/users/suggestions`, { params: { page, size } }),
  relationship: (userId: string) => api.get<Relationship>(`${V1}/social/users/${enc(userId)}/relationship`),

  // ---- Hồ sơ người khác ----
  publicProfile: (userId: string) => api.get<PublicProfile>(`${V1}/users/${enc(userId)}`),
  clubStats: (userId: string) => api.get<UserClubStats>(`${V1}/clubs/users/${enc(userId)}/stats`),

  // ---- Chat ----
  conversations: (page: number, size: number) =>
    api.get<ConversationPage>(`${V1}/chats/conversations`, { params: { page, size } }),
  openConversation: (friendUserId: string) => api.post<Conversation>(`${V1}/chats/conversations`, { friendUserId }),
  conversation: (id: string) => api.get<Conversation>(`${V1}/chats/conversations/${enc(id)}`),
  /** Trang tin theo con trỏ: beforeSeq (cũ hơn seq này), tối đa `limit` tin (backend: mặc định 30, tối đa 50).
   *  Backend trả items cũ → mới; ChatScreen tự sắp lại theo seq. */
  messages: (id: string, beforeSeq: number | undefined, limit: number) =>
    api.get<MessagePage>(`${V1}/chats/conversations/${enc(id)}/messages`, {
      params: { limit, ...(beforeSeq ? { beforeSeq } : {}) },
    }),
  send: (id: string, body: SendMessageRequest) =>
    api.post<ChatMessage>(`${V1}/chats/conversations/${enc(id)}/messages`, body),
  markRead: (id: string, seq: number) => api.post<void>(`${V1}/chats/conversations/${enc(id)}/read`, { seq }),
  recall: (messageId: string) => api.delete<ChatMessage>(`${V1}/chats/messages/${enc(messageId)}`),

  // ---- Lời mời chạy ----
  invitations: (direction: 'RECEIVED' | 'SENT', page: number, size: number, status?: string) =>
    api.get<RunInvitationPage>(`${V1}/run-invitations`, {
      params: { direction, page, size, ...(status ? { status } : {}) },
    }),
  createInvitation: (body: { inviteeId: string; message?: string; scheduledAt: string }) =>
    api.post<RunInvitation>(`${V1}/run-invitations`, body),
  respondInvitation: (id: number, action: 'ACCEPT' | 'DECLINE') =>
    api.patch<RunInvitation>(`${V1}/run-invitations/${id}`, { action }),
  cancelInvitation: (id: number) => api.delete<RunInvitation>(`${V1}/run-invitations/${id}`),

  // ---- Báo cáo ----
  report: (body: CreateReportRequest) => api.post<ReportResponse>(`${V1}/reports`, body),
  myReports: (page = 0, size = 20) => api.get<ReportPage>(`${V1}/reports/me`, { params: { page, size } }),
};
