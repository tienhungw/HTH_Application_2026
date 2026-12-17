import { formatNumber } from '@/utils/format';
import type {
  ClubEventStatus,
  ClubEventType,
  ClubFilter,
  ClubRole,
  EventLeaderboardEntry,
  MembershipStatus,
} from './types';

export type LabelTone = 'primary' | 'warning' | 'success' | 'muted' | 'danger' | 'gold' | 'primarySoft';
export function eventTypeLabel(type: ClubEventType): { label: string; tone: LabelTone; translationKey: string } {
  return type === 'DISTANCE_CHALLENGE'
    ? { label: 'Tích lũy km', tone: 'primary', translationKey: 'club.labels.event.distance' }
    : { label: 'Thi đấu cự ly', tone: 'warning', translationKey: 'club.labels.event.fastest' };
}

export function eventStatusLabel(
  status: ClubEventStatus,
  startAt: string,
  endAt: string,
  now = Date.now(),
): { label: string; tone: LabelTone; translationKey: string } {
  if (status === 'PENDING_APPROVAL')
    return { label: 'Chờ duyệt', tone: 'gold', translationKey: 'club.labels.event.pending' };
  if (status === 'REJECTED')
    return { label: 'Bị từ chối', tone: 'danger', translationKey: 'club.labels.event.rejected' };
  if (status === 'CANCELLED') return { label: 'Đã hủy', tone: 'muted', translationKey: 'club.labels.event.cancelled' };
  if (status === 'EXPIRED') return { label: 'Đã kết thúc', tone: 'muted', translationKey: 'club.labels.event.ended' };
  const start = new Date(startAt).getTime();
  const end = new Date(endAt).getTime();
  if (now < start) return { label: 'Sắp diễn ra', tone: 'primarySoft', translationKey: 'club.labels.event.upcoming' };
  if (now <= end) return { label: 'Đang diễn ra', tone: 'success', translationKey: 'club.labels.event.ongoing' };
  return { label: 'Đã kết thúc', tone: 'muted', translationKey: 'club.labels.event.ended' };
}

export function roleLabel(role: ClubRole): { label: string; tone: LabelTone; translationKey: string } {
  if (role === 'LEADER') return { label: 'Trưởng nhóm', tone: 'gold', translationKey: 'club.labels.role.leader' };
  if (role === 'COLLABORATOR')
    return { label: 'Phó nhóm', tone: 'primarySoft', translationKey: 'club.labels.role.collaborator' };
  return { label: 'Thành viên', tone: 'muted', translationKey: 'club.labels.role.member' };
}

export type ClubAction =
  | 'VIEW'
  | 'LEAVE'
  | 'JOIN_EVENT'
  | 'REVIEW_JOIN_REQUEST'
  | 'INVITE'
  | 'CREATE_EVENT'
  | 'REVIEW_FLAGGED_RUN'
  | 'MANAGE_POSTS'
  | 'MANAGE_SCHEDULES'
  | 'MANAGE_MEMBERS'
  | 'UPDATE_CLUB'
  | 'DELETE_CLUB'
  | 'APPROVE_EVENT'
  | 'CANCEL_EVENT'
  | 'EDIT_EVENT';
const COLLABORATOR_ACTIONS: readonly ClubAction[] = [
  'VIEW',
  'LEAVE',
  'JOIN_EVENT',
  'REVIEW_JOIN_REQUEST',
  'INVITE',
  'CREATE_EVENT',
  'REVIEW_FLAGGED_RUN',
  'MANAGE_POSTS',
  'MANAGE_SCHEDULES',
  'MANAGE_MEMBERS',
  'CANCEL_EVENT',
  'EDIT_EVENT',
];
const MEMBER_ACTIONS: readonly ClubAction[] = ['VIEW', 'LEAVE', 'JOIN_EVENT'];
export function can(myRole: ClubRole | MembershipStatus | null | undefined, action: ClubAction): boolean {
  if (myRole === 'LEADER') return true;
  if (myRole === 'COLLABORATOR') return COLLABORATOR_ACTIONS.includes(action);
  if (myRole === 'MEMBER') return MEMBER_ACTIONS.includes(action);
  return false;
}

export function clampRange(low: number, high: number, handle: 'low' | 'high', value: number) {
  const next = Math.max(0, Math.round(value));
  return handle === 'low' ? { min: Math.min(next, high), max: high } : { min: low, max: Math.max(next, low) };
}

export function clubFilterToSearchParams(
  min: number,
  max: number,
  visibility: 'ALL' | 'PUBLIC' | 'PRIVATE',
  sortBy: ClubFilter['sortBy'],
  direction: ClubFilter['direction'],
): Partial<ClubFilter> {
  return {
    minMembers: min || undefined,
    maxMembers: max < 5000 ? max : undefined,
    visibility: visibility === 'ALL' ? undefined : visibility,
    sortBy,
    direction,
  };
}

export const resetClubFilter = (): Partial<ClubFilter> => ({ sortBy: 'memberCount', direction: 'desc' });
export const clubNameMatches = (typedName: string, clubName: string) => typedName === clubName;
export function confirmClubDelete(typedName: string, clubName: string, onDelete: (name: string) => void) {
  if (!clubNameMatches(typedName, clubName)) return false;
  onDelete(typedName);
  return true;
}

export function memberActionFlags(actorRole: ClubRole | null | undefined, memberRole: ClubRole) {
  return {
    promote: actorRole === 'LEADER' && memberRole === 'MEMBER',
    demote: actorRole === 'LEADER' && memberRole === 'COLLABORATOR',
    transfer: actorRole === 'LEADER' && memberRole !== 'LEADER',
    remove: can(actorRole, 'MANAGE_MEMBERS') && actorRole !== memberRole && memberRole !== 'LEADER',
  };
}

export function eventLeaderboardRows(
  entries: EventLeaderboardEntry[],
  me: EventLeaderboardEntry | null | undefined,
  myUserId?: string,
) {
  const mine = me ?? entries.find((entry) => entry.user.userId === myUserId);
  return mine && !entries.some((entry) => entry.user.userId === mine.user.userId) ? [...entries, mine] : entries;
}

export function eventLeaderboardMetric(type: ClubEventType, entry: EventLeaderboardEntry) {
  return type === 'DISTANCE_CHALLENGE'
    ? `${formatNumber(entry.totalDistanceMeters / 1000, 1)} km`
    : formatDuration(entry.bestTimeSeconds);
}

export function eventInputToPayload(
  input: {
    name: string;
    description: string;
    type: ClubEventType;
    targetKm: string;
    startAt: string;
    endAt: string;
    maxParticipants: string;
    coverPublicId?: string;
    coverUrl?: string;
  },
  now = Date.now(),
) {
  const name = input.name.trim();
  const start = new Date(input.startAt).getTime();
  const end = new Date(input.endAt).getTime();
  const km = Number(input.targetKm);
  const errors: Record<string, string> = {};
  if (!name) errors.name = 'required';
  if (
    !Number.isFinite(start) ||
    !Number.isFinite(end) ||
    end <= start ||
    start <= now ||
    start > now + 180 * 24 * 60 * 60 * 1000 ||
    end - start < 60 * 60 * 1000 ||
    end - start > 90 * 24 * 60 * 60 * 1000
  )
    errors.time = 'invalid';
  if (input.type === 'FASTEST_TIME' && (!Number.isFinite(km) || km < 1 || km > 100)) errors.targetKm = 'required';
  if (Object.keys(errors).length) return { errors, payload: null };
  const max = input.maxParticipants.trim() ? Number(input.maxParticipants) : undefined;
  return {
    errors,
    payload: {
      name,
      description: input.description.trim(),
      type: input.type,
      targetDistanceMeters: input.type === 'FASTEST_TIME' ? Math.round(km * 1000) : null,
      startAt: new Date(start).toISOString(),
      endAt: new Date(end).toISOString(),
      maxParticipants: Number.isFinite(max) ? max : null,
      coverPublicId: input.coverPublicId ?? null,
      coverUrl: input.coverUrl ?? null,
    },
  };
}

export function formatDuration(seconds?: number | null) {
  if (seconds == null || !Number.isFinite(seconds)) return '—';
  const total = Math.max(0, Math.floor(seconds));
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor((total % 3600) / 60);
  const secs = total % 60;
  return hours
    ? `${hours}:${String(minutes).padStart(2, '0')}:${String(secs).padStart(2, '0')}`
    : `${minutes}:${String(secs).padStart(2, '0')}`;
}
