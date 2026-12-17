import { api } from '@/lib/api-client';
import type {
  ClubActivity,
  ClubActivityLeaderboard,
  ClubDetail,
  ClubEvent,
  ClubFilter,
  ClubMember,
  ClubPost,
  ClubRequest,
  ClubSchedule,
  ClubStatistics,
  ClubSuggestion,
  ClubSummary,
  EventCreateInput,
  EventLeaderboard,
  EventRun,
  FlaggedEventRun,
  Invitation,
  JoinRequest,
  Page,
  EventBrowseFilter,
} from './types';

const V1 = '/api/v1';
const id = encodeURIComponent;
const paged = (page: number, size = 20) => ({ page, size });

export const clubApi = {
  suggestions: () => api.get<ClubSuggestion[]>(`${V1}/clubs/suggestions`, { params: { limit: 20 } }),
  /** GET /clubs/me?keyword: từ khóa lọc ở database (tên / mã CLB), phân trang đúng. */
  myClubs: (page: number, keyword?: string) =>
    api.get<Page<ClubSummary>>(`${V1}/clubs/me`, { params: { ...paged(page), ...(keyword ? { keyword } : {}) } }),
  /** GET /clubs/search; joined = false: chỉ CLB chưa tham gia (lọc ở database). */
  search: (keyword: string | undefined, filter: Partial<ClubFilter>, page: number, joined?: boolean) =>
    api.get<Page<ClubSummary>>(`${V1}/clubs/search`, {
      params: {
        ...filter,
        ...(keyword ? { keyword } : {}),
        ...(joined === undefined ? {} : { joined }),
        ...paged(page),
      },
    }),
  detail: (clubId: string) => api.get<ClubDetail>(`${V1}/clubs/${id(clubId)}`),
  join: (clubId: string, message?: string) =>
    api.post<unknown>(`${V1}/clubs/${id(clubId)}/join`, message ? { message } : {}),
  cancelJoin: (clubId: string) => api.delete<unknown>(`${V1}/clubs/${id(clubId)}/join-requests/me`),
  leave: (clubId: string) => api.post<void>(`${V1}/clubs/${id(clubId)}/leave`),
  createRequest: (body: {
    name: string;
    description: string;
    visibility: string;
    avatarPublicId?: string;
    avatarUrl?: string;
    /** Bạn bè mời làm cộng tác viên (tối đa 5), nhận lời mời khi CLB được duyệt */
    collaboratorIds?: string[];
  }) => api.post<ClubRequest>(`${V1}/clubs/requests`, body),
  /** Hoạt động: buổi chạy thành viên chia sẻ lên CLB */
  activities: (clubId: string, page: number) =>
    api.get<Page<ClubActivity>>(`${V1}/clubs/${id(clubId)}/activities`, { params: { page, size: 10 } }),
  shareActivity: (clubId: string, runId: string, title?: string) =>
    api.post<ClubActivity>(`${V1}/clubs/${id(clubId)}/activities`, { runId, ...(title ? { title } : {}) }),
  deleteActivity: (clubId: string, activityId: number) =>
    api.delete<void>(`${V1}/clubs/${id(clubId)}/activities/${activityId}`),
  /** Xếp hạng theo tổng km các buổi đã chia sẻ trong tuần / tháng chứa date (yyyy-MM-dd) */
  activityLeaderboard: (clubId: string, period: 'WEEK' | 'MONTH', date: string) =>
    api.get<ClubActivityLeaderboard>(`${V1}/clubs/${id(clubId)}/activities/leaderboard`, { params: { period, date } }),
  myRequests: (page: number) => api.get<Page<ClubRequest>>(`${V1}/clubs/requests/me`, { params: paged(page) }),
  cancelRequest: (requestId: string) => api.delete<ClubRequest>(`${V1}/clubs/requests/${id(requestId)}`),
  receivedInvitations: (page: number) =>
    api.get<Page<Invitation>>(`${V1}/clubs/invitations/received`, { params: paged(page) }),
  respondInvitation: (invitationId: number, action: 'ACCEPT' | 'DECLINE') =>
    api.patch<Invitation>(`${V1}/clubs/invitations/${invitationId}`, { action }),
  statistics: (clubId: string) => api.get<ClubStatistics>(`${V1}/clubs/${id(clubId)}/statistics`),
  updateClub: (
    clubId: string,
    body: Partial<{ name: string; description: string; visibility: string; avatarPublicId: string; avatarUrl: string }>,
  ) => api.patch<ClubDetail>(`${V1}/clubs/${id(clubId)}`, body),
  deleteClub: (clubId: string, confirmName: string) =>
    api.delete<void>(`${V1}/clubs/${id(clubId)}`, { data: { confirmName } }),
  members: (clubId: string, page: number, keyword?: string, size = 20) =>
    api.get<Page<ClubMember>>(`${V1}/clubs/${id(clubId)}/members`, {
      params: { ...paged(page, size), ...(keyword ? { keyword } : {}) },
    }),
  changeRole: (clubId: string, userId: string, role: string) =>
    api.patch<ClubMember>(`${V1}/clubs/${id(clubId)}/members/${id(userId)}/role`, { role }),
  removeMember: (clubId: string, userId: string) => api.delete<void>(`${V1}/clubs/${id(clubId)}/members/${id(userId)}`),
  transferLeadership: (clubId: string, newLeaderId: string) =>
    api.post<ClubDetail>(`${V1}/clubs/${id(clubId)}/transfer-leadership`, { newLeaderId }),
  joinRequests: (clubId: string, page: number) =>
    api.get<Page<JoinRequest>>(`${V1}/clubs/${id(clubId)}/join-requests`, { params: paged(page) }),
  reviewJoinRequest: (clubId: string, requestId: number, action: 'APPROVE' | 'REJECT') =>
    api.patch<JoinRequest>(`${V1}/clubs/${id(clubId)}/join-requests/${requestId}`, { action }),
  invitations: (clubId: string, page: number) =>
    api.get<Page<Invitation>>(`${V1}/clubs/${id(clubId)}/invitations`, { params: paged(page) }),
  invite: (clubId: string, inviteeId: string) =>
    api.post<Invitation>(`${V1}/clubs/${id(clubId)}/invitations`, { inviteeId }),
  revokeInvitation: (clubId: string, invitationId: number) =>
    api.delete<Invitation>(`${V1}/clubs/${id(clubId)}/invitations/${invitationId}`),
  posts: (clubId: string, page: number) =>
    api.get<Page<ClubPost>>(`${V1}/clubs/${id(clubId)}/posts`, { params: paged(page) }),
  createPost: (clubId: string, body: Partial<ClubPost> & { title: string; content: string }) =>
    api.post<ClubPost>(`${V1}/clubs/${id(clubId)}/posts`, body),
  updatePost: (clubId: string, postId: number, body: Partial<ClubPost>) =>
    api.put<ClubPost>(`${V1}/clubs/${id(clubId)}/posts/${postId}`, body),
  deletePost: (clubId: string, postId: number) => api.delete<void>(`${V1}/clubs/${id(clubId)}/posts/${postId}`),
  schedules: (clubId: string) => api.get<ClubSchedule[]>(`${V1}/clubs/${id(clubId)}/schedules`),
  createSchedule: (clubId: string, body: Partial<ClubSchedule>) =>
    api.post<ClubSchedule>(`${V1}/clubs/${id(clubId)}/schedules`, body),
  updateSchedule: (clubId: string, scheduleId: number, body: Partial<ClubSchedule>) =>
    api.put<ClubSchedule>(`${V1}/clubs/${id(clubId)}/schedules/${scheduleId}`, body),
  deleteSchedule: (clubId: string, scheduleId: number) =>
    api.delete<void>(`${V1}/clubs/${id(clubId)}/schedules/${scheduleId}`),
  events: (clubId: string, page: number) =>
    api.get<Page<ClubEvent>>(`${V1}/clubs/${id(clubId)}/events`, { params: paged(page) }),
  highlights: () => api.get<ClubEvent[]>(`${V1}/clubs/events/highlights`, { params: { limit: 10 } }),
  /** GET /clubs/events: sự kiện của CLB công khai hoặc CLB mình ở trong; lọc tham gia, giai đoạn, ngày, tên. */
  browseEvents: (keyword: string, filter: EventBrowseFilter, page: number) =>
    api.get<Page<ClubEvent>>(`${V1}/clubs/events`, {
      params: {
        ...paged(page),
        ...(keyword ? { keyword } : {}),
        ...(filter.joined === null ? {} : { joined: filter.joined }),
        ...(filter.phase ? { phase: filter.phase } : {}),
        ...(filter.from ? { from: filter.from } : {}),
        ...(filter.to ? { to: filter.to } : {}),
      },
    }),
  event: (clubId: string, eventId: string) => api.get<ClubEvent>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}`),
  /** POST .../finish: Leader kết thúc sớm sự kiện đang diễn ra (giữ kết quả). Không đang diễn ra: 5050. */
  finishEvent: (clubId: string, eventId: string) =>
    api.post<ClubEvent>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/finish`),
  /** Leader hoặc Collaborator tạo sự kiện; sự kiện đã đăng chưa kết thúc (5055 / 5056). */
  pauseEvent: (clubId: string, eventId: string) =>
    api.post<ClubEvent>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/pause`),
  resumeEvent: (clubId: string, eventId: string) =>
    api.post<ClubEvent>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/resume`),
  createEvent: (clubId: string, body: EventCreateInput) =>
    api.post<ClubEvent>(`${V1}/clubs/${id(clubId)}/events`, body),
  updateEvent: (clubId: string, eventId: string, body: EventCreateInput) =>
    api.put<ClubEvent>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}`, body),
  approveEvent: (clubId: string, eventId: string, action: 'APPROVE' | 'REJECT', reason?: string) =>
    api.patch<ClubEvent>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/approval`, {
      action,
      ...(reason ? { reason } : {}),
    }),
  cancelEvent: (clubId: string, eventId: string, reason: string) =>
    api.post<ClubEvent>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/cancel`, { reason }),
  joinEvent: (clubId: string, eventId: string) =>
    api.post<ClubEvent>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/join`),
  leaveEvent: (clubId: string, eventId: string) =>
    api.delete<void>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/join`),
  leaderboard: (clubId: string, eventId: string, page: number) =>
    api.get<EventLeaderboard>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/leaderboard`, { params: paged(page) }),
  myEventRuns: (clubId: string, eventId: string) =>
    api.get<EventRun[]>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/leaderboard/me/runs`),
  flaggedRuns: (clubId: string, eventId: string) =>
    api.get<FlaggedEventRun[]>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/flagged-runs`),
  reviewRun: (clubId: string, eventId: string, runId: string, decision: 'ACCEPT' | 'DISQUALIFY', note?: string) =>
    api.patch<FlaggedEventRun>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/runs/${id(runId)}/review`, {
      decision,
      ...(note ? { note } : {}),
    }),
  runTrack: (clubId: string, eventId: string, runId: string) =>
    api.get<unknown>(`${V1}/clubs/${id(clubId)}/events/${id(eventId)}/runs/${id(runId)}/track`),
};
