import {
  can,
  clampRange,
  clubFilterToSearchParams,
  confirmClubDelete,
  eventLeaderboardMetric,
  eventLeaderboardRows,
  eventInputToPayload,
  eventStatusLabel,
  eventTypeLabel,
  formatDuration,
  memberActionFlags,
  resetClubFilter,
  roleLabel,
} from './logic';
import { podiumOrder } from '@/features/leaderboard/api';

describe('club labels and permissions', () => {
  it('maps both event types and all event time windows', () => {
    expect(eventTypeLabel('DISTANCE_CHALLENGE')).toEqual({
      label: 'Tích lũy km',
      tone: 'primary',
      translationKey: 'club.labels.event.distance',
    });
    expect(eventTypeLabel('FASTEST_TIME')).toEqual({
      label: 'Thi đấu cự ly',
      tone: 'warning',
      translationKey: 'club.labels.event.fastest',
    });
    const start = '2026-12-01T00:00:00Z';
    const end = '2026-12-02T00:00:00Z';
    expect(eventStatusLabel('PUBLISHED', start, end, Date.parse('2026-11-30T23:59:59Z')).label).toBe('Sắp diễn ra');
    expect(eventStatusLabel('PUBLISHED', start, end, Date.parse(start)).label).toBe('Đang diễn ra');
    expect(eventStatusLabel('PUBLISHED', start, end, Date.parse(end)).label).toBe('Đang diễn ra');
    expect(eventStatusLabel('PUBLISHED', start, end, Date.parse(end) + 1).label).toBe('Đã kết thúc');
    expect(eventStatusLabel('PENDING_APPROVAL', start, end).tone).toBe('gold');
    expect(eventStatusLabel('EXPIRED', start, end).label).toBe('Đã kết thúc');
    expect(eventStatusLabel('CANCELLED', start, end).label).toBe('Đã hủy');
    expect(eventStatusLabel('CANCELLED', start, end).translationKey).toBe('club.labels.event.cancelled');
    expect(eventStatusLabel('REJECTED', start, end).tone).toBe('danger');
  });

  it('maps each role label and backend permission tier', () => {
    expect(roleLabel('LEADER')).toEqual({
      label: 'Trưởng nhóm',
      tone: 'gold',
      translationKey: 'club.labels.role.leader',
    });
    expect(roleLabel('COLLABORATOR')).toEqual({
      label: 'Phó nhóm',
      tone: 'primarySoft',
      translationKey: 'club.labels.role.collaborator',
    });
    expect(roleLabel('MEMBER')).toEqual({
      label: 'Thành viên',
      tone: 'muted',
      translationKey: 'club.labels.role.member',
    });
    expect(can('LEADER', 'DELETE_CLUB')).toBe(true);
    expect(can('COLLABORATOR', 'REVIEW_JOIN_REQUEST')).toBe(true);
    expect(can('COLLABORATOR', 'UPDATE_CLUB')).toBe(false);
    expect(can('COLLABORATOR', 'APPROVE_EVENT')).toBe(false);
    expect(can('MEMBER', 'VIEW')).toBe(true);
    expect(can('MEMBER', 'JOIN_EVENT')).toBe(true);
    expect(can('MEMBER', 'INVITE')).toBe(false);
    expect(can('NONE', 'VIEW')).toBe(false);
  });
});

describe('club utility functions', () => {
  it('clamps slider handles to avoid crossed bounds', () => {
    expect(clampRange(10, 50, 'low', 90)).toEqual({ min: 50, max: 50 });
    expect(clampRange(10, 50, 'high', 0)).toEqual({ min: 10, max: 10 });
  });
  it('builds filter parameters, clears filters on reset, and confirms exact club names', () => {
    expect(clubFilterToSearchParams(50, 300, 'PRIVATE', 'name', 'asc')).toEqual({
      minMembers: 50,
      maxMembers: 300,
      visibility: 'PRIVATE',
      sortBy: 'name',
      direction: 'asc',
    });
    expect(clubFilterToSearchParams(0, 5000, 'ALL', 'memberCount', 'desc')).toEqual({
      minMembers: undefined,
      maxMembers: undefined,
      visibility: undefined,
      sortBy: 'memberCount',
      direction: 'desc',
    });
    expect(resetClubFilter()).toEqual({ sortBy: 'memberCount', direction: 'desc' });
    const onDelete = jest.fn();
    expect(confirmClubDelete('wrong', 'Hồ Tây', onDelete)).toBe(false);
    expect(onDelete).not.toHaveBeenCalled();
    expect(confirmClubDelete('Hồ Tây', 'Hồ Tây', onDelete)).toBe(true);
    expect(onDelete).toHaveBeenCalledWith('Hồ Tây');
  });
  it('keeps member actions within the backend role matrix', () => {
    expect(memberActionFlags('LEADER', 'MEMBER')).toEqual({
      promote: true,
      demote: false,
      transfer: true,
      remove: true,
    });
    expect(memberActionFlags('LEADER', 'COLLABORATOR')).toEqual({
      promote: false,
      demote: true,
      transfer: true,
      remove: true,
    });
    expect(memberActionFlags('COLLABORATOR', 'MEMBER')).toEqual({
      promote: false,
      demote: false,
      transfer: false,
      remove: true,
    });
    expect(memberActionFlags('COLLABORATOR', 'COLLABORATOR').remove).toBe(false);
    expect(memberActionFlags('MEMBER', 'MEMBER')).toEqual({
      promote: false,
      demote: false,
      transfer: false,
      remove: false,
    });
  });
  it('orders the podium, pins the member row, and formats event leaderboard values', () => {
    const row = (userId: string, rank: number, totalDistanceMeters = 5000, bestTimeSeconds?: number) => ({
      rank,
      user: { userId, displayName: userId },
      totalDistanceMeters,
      runCount: 1,
      bestTimeSeconds,
      flagged: userId === 'u2',
    });
    const entries = [row('u1', 1), row('u3', 3)];
    const mine = row('u2', 2, 7000, 125);
    expect(podiumOrder([{ rank: 1 }, { rank: 2 }, { rank: 3 }]).map((item) => item.rank)).toEqual([2, 1, 3]);
    expect(eventLeaderboardRows(entries, mine, 'u2').map((item) => item.user.userId)).toEqual(['u1', 'u3', 'u2']);
    expect(eventLeaderboardRows([mine], null, 'u2')).toEqual([mine]);
    expect(mine.flagged).toBe(true);
    expect(eventLeaderboardMetric('DISTANCE_CHALLENGE', mine)).toBe('7,0 km');
    expect(eventLeaderboardMetric('FASTEST_TIME', mine)).toBe('2:05');
  });
  it('validates event payloads and converts kilometers to meters and UTC', () => {
    const valid = eventInputToPayload(
      {
        name: 'Test',
        description: '',
        type: 'FASTEST_TIME',
        targetKm: '5',
        startAt: '2026-12-01T00:00:00+07:00',
        endAt: '2026-12-02T00:00:00+07:00',
        maxParticipants: '',
      },
      Date.parse('2026-11-23T00:00:00Z'),
    );
    expect(valid.payload?.targetDistanceMeters).toBe(5000);
    expect(valid.payload?.startAt).toBe('2026-11-30T17:00:00.000Z');
    expect(
      eventInputToPayload({
        name: 'X',
        description: '',
        type: 'FASTEST_TIME',
        targetKm: '',
        startAt: '2026-12-02Z',
        endAt: '2026-12-03Z',
        maxParticipants: '',
      }).errors.targetKm,
    ).toBe('required');
    expect(
      eventInputToPayload({
        name: 'X',
        description: '',
        type: 'DISTANCE_CHALLENGE',
        targetKm: '',
        startAt: '2026-12-03T00:00:00Z',
        endAt: '2026-12-02T00:00:00Z',
        maxParticipants: '',
      }).errors.time,
    ).toBe('invalid');
    expect(
      eventInputToPayload(
        {
          name: 'Test',
          description: 'Description',
          type: 'FASTEST_TIME',
          targetKm: '100.1',
          startAt: '2026-12-01T00:00:00+07:00',
          endAt: '2026-12-02T00:00:00+07:00',
          maxParticipants: '',
        },
        Date.parse('2026-11-23T00:00:00Z'),
      ).errors.targetKm,
    ).toBe('required');
    expect(
      eventInputToPayload(
        {
          name: 'Test',
          description: 'Description',
          type: 'DISTANCE_CHALLENGE',
          targetKm: '',
          startAt: '2027-06-01T00:00:00Z',
          endAt: '2027-06-02T00:00:00Z',
          maxParticipants: '',
        },
        Date.parse('2026-11-23T00:00:00Z'),
      ).errors.time,
    ).toBe('invalid');
  });
  it('formats durations', () => {
    expect(formatDuration(3661)).toBe('1:01:01');
    expect(formatDuration(125)).toBe('2:05');
  });
});
