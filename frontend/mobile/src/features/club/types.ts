export type ClubRole = 'LEADER' | 'COLLABORATOR' | 'MEMBER';
export type ClubVisibility = 'PUBLIC' | 'PRIVATE';
export type MembershipStatus = 'NONE' | 'MEMBER' | 'JOIN_REQUESTED' | 'INVITED';
export type ClubEventType = 'DISTANCE_CHALLENGE' | 'FASTEST_TIME';
export type ClubEventStatus = 'PENDING_APPROVAL' | 'PUBLISHED' | 'REJECTED' | 'CANCELLED' | 'EXPIRED';
export type EventPhase = 'UPCOMING' | 'ONGOING' | 'ENDED';
/** Bộ lọc "Xem tất cả" sự kiện (GET /clubs/events). null = bỏ điều kiện; ngày yyyy-MM-dd giờ Việt Nam. */
export type EventBrowseFilter = {
  joined: boolean | null;
  phase: EventPhase | null;
  from: string | null;
  to: string | null;
};
export const EMPTY_EVENT_FILTER: EventBrowseFilter = { joined: null, phase: null, from: null, to: null };

export type Page<T> = {
  items: T[];
  page: number;
  size: number;
  /** Tổng số bản ghi (PageResponse.totalElements). */
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
};
export type ClubSummary = {
  id: string;
  clubCode?: string;
  name: string;
  description: string;
  visibility: ClubVisibility;
  avatarUrl?: string | null;
  memberCount: number;
  publishedEventCount: number;
  foundedAt?: string;
  myRole?: ClubRole | null;
  myStatus?: MembershipStatus;
};
export type ClubDetail = ClubSummary & { leader?: UserSummary; member: boolean };
export type ClubSuggestion = {
  id: string;
  name: string;
  avatarUrl?: string | null;
  description: string;
  visibility: ClubVisibility;
  publishedEventCount: number;
  participationRate?: number;
  friendCount: number;
  sampleFriends: UserSummary[];
  reason: string;
};
export type UserSummary = { userId: string; displayName: string; avatarUrl?: string | null };
export type ClubMember = { memberId: number; user: UserSummary; role: ClubRole; joinedAt: string };
export type JoinRequest = {
  id: number;
  clubId: string;
  user: UserSummary;
  message?: string;
  status: string;
  createdAt: string;
};
export type Invitation = {
  id: number;
  club?: ClubSummary;
  inviter?: UserSummary;
  invitee?: UserSummary;
  status: string;
  /** COLLABORATOR: được mời làm cộng tác viên lúc tạo CLB */
  role?: ClubRole;
  expiresAt?: string;
  createdAt: string;
};
/** Buổi chạy thành viên chia sẻ lên CLB (GET /clubs/{id}/activities). polyline: Google encoded. */
export type ClubActivity = {
  id: number;
  clubId: string;
  user?: UserSummary;
  runId: string;
  title: string;
  distanceMeters: number;
  durationSeconds: number;
  averagePaceSecondsPerKm?: number | null;
  startedAt: string;
  polyline?: string | null;
  createdAt: string;
  deletable: boolean;
};
export type ClubActivityLeaderboard = {
  period: 'WEEK' | 'MONTH';
  from: string;
  to: string;
  totalDistanceMeters: number;
  totalDurationSeconds: number;
  totalRuns: number;
  entries: { rank: number; user?: UserSummary; distanceMeters: number; durationSeconds: number; runCount: number }[];
};
export type ClubRequest = {
  id: string;
  name: string;
  description: string;
  visibility: ClubVisibility;
  avatarUrl?: string | null;
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED';
  rejectReason?: string;
  clubId?: string;
  createdAt: string;
};
export type ClubPost = {
  id: number;
  clubId: string;
  author?: UserSummary;
  title: string;
  content: string;
  imagePublicId?: string | null;
  imageUrl?: string | null;
  pinned: boolean;
  createdAt: string;
  editable: boolean;
};
export type ClubSchedule = {
  id: number;
  title: string;
  dayOfWeek: number;
  startTime: string;
  durationMinutes: number;
  locationName: string;
  latitude?: number | null;
  longitude?: number | null;
  note?: string | null;
  active: boolean;
  nextOccurrenceAt?: string;
};
export type ClubStatistics = {
  foundedAt?: string;
  memberCount: number;
  roleCounts: Record<string, number>;
  newMembersLast30Days: number;
  publishedEventCount: number;
  ongoingEventCount: number;
  upcomingEventCount: number;
  participationRate?: number;
  totalEventDistanceMeters: number;
};
export type ClubEvent = {
  id: string;
  clubId: string;
  clubName: string;
  name: string;
  description: string;
  coverUrl?: string | null;
  type: ClubEventType;
  targetDistanceMeters?: number | null;
  startAt: string;
  endAt: string;
  maxParticipants?: number | null;
  participantCount: number;
  status: ClubEventStatus;
  phase?: EventPhase;
  statusReason?: string;
  creator?: UserSummary;
  joined: boolean;
  createdAt: string;
  /** Đang tạm dừng từ lúc này (null = không): buổi chạy kết thúc lúc tạm dừng không được tính, không tham gia mới */
  pausedAt?: string | null;
};
export type EventRun = {
  runId: string;
  distanceMeters: number;
  durationSeconds: number;
  estimatedSeconds?: number;
  startedAt: string;
  endedAt: string;
  flagged: boolean;
  counted: boolean;
};
export type EventLeaderboardEntry = {
  rank: number | null;
  user: UserSummary;
  totalDistanceMeters: number;
  runCount: number;
  bestTimeSeconds?: number | null;
  achievedAt?: string;
  flagged: boolean;
  flagReasons?: string[];
};
export type EventLeaderboard = {
  eventId: string;
  type: ClubEventType;
  targetDistanceMeters?: number | null;
  phase?: EventPhase;
  participantCount: number;
  entries: Page<EventLeaderboardEntry>;
  me?: EventLeaderboardEntry | null;
};
export type FlaggedEventRun = {
  runId: string;
  user: UserSummary;
  distanceMeters: number;
  durationSeconds: number;
  startedAt: string;
  endedAt: string;
  integrityReasons: string[];
  reviewDecision?: 'ACCEPT' | 'DISQUALIFY' | null;
  counted: boolean;
};
export type EventCreateInput = {
  name: string;
  description: string;
  type: ClubEventType;
  targetDistanceMeters?: number | null;
  startAt: string;
  endAt: string;
  maxParticipants?: number | null;
  coverPublicId?: string | null;
  coverUrl?: string | null;
};
export type ClubFilter = {
  minMembers?: number;
  maxMembers?: number;
  visibility?: ClubVisibility;
  sortBy: 'memberCount' | 'foundedAt' | 'name' | 'publishedEventCount';
  direction: 'asc' | 'desc';
};
