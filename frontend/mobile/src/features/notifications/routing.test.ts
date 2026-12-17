import { groupOf, resolveNotificationTarget } from './routing';
import { NOTIFICATION_TYPES } from './types';

const EXPECTED_GROUP: Record<(typeof NOTIFICATION_TYPES)[number], 'friends' | 'clubs' | 'system'> = {
  FRIEND_REQUEST_RECEIVED: 'friends',
  FRIEND_REQUEST_ACCEPTED: 'friends',
  RUN_INVITATION_RECEIVED: 'friends',
  RUN_INVITATION_ACCEPTED: 'friends',
  RUN_INVITATION_DECLINED: 'friends',
  FRIEND_SOS: 'friends',
  FRIEND_SOS_RESOLVED: 'friends',
  CLUB_REQUEST_SUBMITTED: 'clubs',
  CLUB_REQUEST_APPROVED: 'clubs',
  CLUB_REQUEST_REJECTED: 'clubs',
  CLUB_MEMBER_INVITED: 'clubs',
  CLUB_EVENT_SUBMITTED: 'clubs',
  CLUB_EVENT_PUBLISHED: 'clubs',
  CLUB_JOIN_REQUEST_SUBMITTED: 'clubs',
  CLUB_JOIN_REQUEST_APPROVED: 'clubs',
  CLUB_JOIN_REQUEST_REJECTED: 'clubs',
  CLUB_ROLE_CHANGED: 'clubs',
  CLUB_MEMBER_REMOVED: 'clubs',
  CLUB_LEADERSHIP_TRANSFERRED: 'clubs',
  CLUB_CLUB_DELETED: 'clubs',
  CLUB_EVENT_APPROVED: 'clubs',
  CLUB_EVENT_REJECTED: 'clubs',
  CLUB_EVENT_CANCELLED: 'clubs',
  CLUB_EVENT_PAUSED: 'clubs',
  CLUB_EVENT_RESUMED: 'clubs',
  CLUB_NEW_POST: 'clubs',
  CLUB_CLUB_SUSPENDED: 'clubs',
  CLUB_CLUB_REACTIVATED: 'clubs',
  CLUB_EVENT_RUN_FLAGGED: 'clubs',
  CLUB_EVENT_RUN_DISQUALIFIED: 'clubs',
  HEALTH_ALERT: 'system',
  REPORT_STATUS_UPDATED: 'system',
  RUN_INTEGRITY_CLEARED: 'system',
  RUN_INTEGRITY_CONFIRMED: 'system',
};

describe('groupOf (D5)', () => {
  it('bảng kỳ vọng phủ đủ mọi giá trị NotificationType', () => {
    expect(Object.keys(EXPECTED_GROUP).sort()).toEqual([...NOTIFICATION_TYPES].sort());
  });

  it.each(NOTIFICATION_TYPES.map((type) => [type, EXPECTED_GROUP[type]]))('%s → %s', (type, group) => {
    expect(groupOf(type)).toBe(group);
  });

  it('loại lạ (U11 chưa có trong backend) → Hệ thống', () => {
    expect(groupOf('RUN_DATE_REMINDER')).toBe('system');
    expect(groupOf(undefined)).toBe('system');
  });
});

describe('resolveNotificationTarget', () => {
  const route = (path: string) => ({ kind: 'route', path });

  it('lời mời chạy có người gửi → mở đoạn chat với người đó (thẻ "Lời mời chạy")', () => {
    const actor = { userId: 'u9', displayName: 'Linh' };
    expect(
      resolveNotificationTarget({
        type: 'RUN_INVITATION_RECEIVED',
        referenceType: 'RUN_INVITATION',
        referenceId: '42',
        actor,
      }),
    ).toEqual({ kind: 'chatWith', userId: 'u9', invitationId: 42 });
    expect(
      resolveNotificationTarget({
        type: 'RUN_INVITATION_ACCEPTED',
        referenceType: 'RUN_INVITATION',
        referenceId: '42',
        actor,
      }),
    ).toEqual({ kind: 'chatWith', userId: 'u9', invitationId: null });
  });

  it.each([
    [{ type: 'FRIEND_REQUEST_RECEIVED', referenceType: 'USER', referenceId: 'u1' }, route('/social/friend/u1')],
    [{ type: 'FRIEND_REQUEST_ACCEPTED', referenceType: 'USER', referenceId: 'u2' }, route('/social/friend/u2')],
    [
      { type: 'RUN_INVITATION_RECEIVED', referenceType: 'RUN_INVITATION', referenceId: '42' },
      { kind: 'invitation', id: 42 },
    ],
    [
      { type: 'RUN_INVITATION_ACCEPTED', referenceType: 'RUN_INVITATION', referenceId: 'i1' },
      route('/social/run-dates'),
    ],
    [
      { type: 'RUN_INVITATION_DECLINED', referenceType: 'RUN_INVITATION', referenceId: 'i1' },
      route('/social/run-dates'),
    ],
    [
      {
        type: 'FRIEND_SOS',
        referenceType: 'SOS',
        referenceId: 's1',
        actor: { userId: 'u9', displayName: 'An' },
        body: 'An cần trợ giúp. Vị trí: https://maps.google.com/?q=21.000000,105.800000',
        createdAt: '2026-11-23T03:00:00Z',
      },
      {
        kind: 'friendSos',
        sos: {
          sosId: 's1',
          actorId: 'u9',
          actorName: 'An',
          actorAvatar: null,
          body: 'An cần trợ giúp. Vị trí: https://maps.google.com/?q=21.000000,105.800000',
          createdAt: '2026-11-23T03:00:00Z',
          resolved: false,
        },
      },
    ],
    [
      {
        type: 'FRIEND_SOS_RESOLVED',
        referenceType: 'SOS',
        referenceId: 's1',
        actor: { userId: 'u9', displayName: 'An' },
        body: 'An cần trợ giúp. Vị trí: https://maps.google.com/?q=21.000000,105.800000',
        createdAt: '2026-11-23T03:00:00Z',
      },
      {
        kind: 'friendSos',
        sos: {
          sosId: 's1',
          actorId: 'u9',
          actorName: 'An',
          actorAvatar: null,
          body: 'An cần trợ giúp. Vị trí: https://maps.google.com/?q=21.000000,105.800000',
          createdAt: '2026-11-23T03:00:00Z',
          resolved: true,
        },
      },
    ],
    [{ type: 'HEALTH_ALERT', referenceType: 'RUN', referenceId: 'r1' }, { kind: 'liveRun' }],
    [{ type: 'RUN_INTEGRITY_CLEARED', referenceType: 'RUN', referenceId: 'r1' }, route('/run/r1')],
    [{ type: 'RUN_INTEGRITY_CONFIRMED', referenceType: 'RUN', referenceId: 'r2' }, route('/run/r2')],
    [{ type: 'CLUB_EVENT_PUBLISHED', referenceType: 'CLUB_EVENT', referenceId: 'e1' }, route('/clubs/events/e1')],
    [{ type: 'CLUB_EVENT_CANCELLED', referenceType: 'CLUB_EVENT', referenceId: 'e2' }, route('/clubs/events/e2')],
    [{ type: 'CLUB_REQUEST_APPROVED', referenceType: 'CLUB', referenceId: 'c1' }, route('/clubs/c1')],
    [{ type: 'CLUB_MEMBER_INVITED', referenceType: 'CLUB', referenceId: 'c2' }, route('/clubs/c2')],
    [{ type: 'CHAT_MESSAGE', referenceType: 'CONVERSATION', referenceId: 'cv1' }, route('/social/chat')],
  ])('%j', (n, expected) => {
    expect(resolveNotificationTarget(n)).toEqual(expected);
  });

  it('thiếu referenceId → không điều hướng', () => {
    expect(resolveNotificationTarget({ type: 'FRIEND_REQUEST_RECEIVED', referenceType: 'USER' })).toBeNull();
    expect(resolveNotificationTarget({ type: 'RUN_INTEGRITY_CLEARED', referenceType: 'RUN' })).toBeNull();
    expect(resolveNotificationTarget({ type: 'CLUB_EVENT_PUBLISHED', referenceType: 'CLUB_EVENT' })).toBeNull();
    expect(resolveNotificationTarget({ type: 'RUN_INVITATION_RECEIVED' })).toBeNull();
    expect(resolveNotificationTarget({ type: 'RUN_INVITATION_RECEIVED', referenceId: 'abc' })).toBeNull(); // id lời mời là số
  });

  it('không xác định → ở lại danh sách', () => {
    expect(
      resolveNotificationTarget({ type: 'REPORT_STATUS_UPDATED', referenceType: 'REPORT', referenceId: 'p1' }),
    ).toBeNull();
    expect(
      resolveNotificationTarget({ type: 'CLUB_REQUEST_REJECTED', referenceType: 'CLUB_REQUEST', referenceId: 'q1' }),
    ).toBeNull();
    expect(resolveNotificationTarget({ type: 'FRIEND_SOS', referenceType: 'SOS' })).toBeNull(); // thiếu id cảnh báo
    expect(resolveNotificationTarget({ type: 'SOMETHING_NEW', referenceId: 'x' })).toBeNull();
  });
});
