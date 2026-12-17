import {
  canStartAppointment,
  chatRows,
  checkSchedule,
  classifyInvitations,
  conversationTime,
  lastMessagePreview,
  nextRoundHour,
  parseSosLocation,
  seenMessageId,
  untilParts,
  vnDateTimeToUtc,
} from './logic';
import type { ChatMessage, RunInvitation } from './types';

const LABEL = {
  recalled: 'Tin nhắn đã thu hồi',
  image: '[Hình ảnh]',
  voice: '[Tin nhắn thoại]',
  route: '[Buổi chạy]',
  invite: '[Lời mời chạy]',
  you: 'Bạn: ',
} as const;
const label = (k: keyof typeof LABEL) => LABEL[k];

// 10:00 ngày 23/11/2026 giờ Việt Nam
const NOW = Date.parse('2026-11-23T10:00:00+07:00');
const MIN = 60_000;

describe('lastMessagePreview', () => {
  const msg = (extra: Partial<ChatMessage>): ChatMessage => ({ id: 'm', senderId: 'other', type: 'TEXT', ...extra });

  it.each([
    [msg({ content: 'Chạy  sáng\nmai nhé' }), 'Chạy sáng mai nhé'],
    [msg({ type: 'IMAGE', mediaUrl: 'x' }), '[Hình ảnh]'],
    [msg({ type: 'VOICE', mediaUrl: 'x' }), '[Tin nhắn thoại]'],
    [msg({ type: 'ROUTE' }), '[Buổi chạy]'],
    [msg({ type: 'INVITE', content: 'Chạy nhé' }), '[Lời mời chạy]'],
    [msg({ content: 'xin chào', recalled: true }), 'Tin nhắn đã thu hồi'],
  ])('%j → %s', (m, text) => {
    expect(lastMessagePreview(m, 'me', label)).toBe(text);
  });

  it('tin của mình có tiền tố "Bạn: "', () => {
    expect(lastMessagePreview(msg({ senderId: 'me', content: 'ok' }), 'me', label)).toBe('Bạn: ok');
    expect(lastMessagePreview(msg({ senderId: 'me', type: 'IMAGE' }), 'me', label)).toBe('Bạn: [Hình ảnh]');
    expect(lastMessagePreview(msg({ senderId: 'me', recalled: true }), 'me', label)).toBe('Bạn: Tin nhắn đã thu hồi');
  });

  it('chưa có tin → chuỗi rỗng', () => {
    expect(lastMessagePreview(null, 'me', label)).toBe('');
  });
});

describe('conversationTime (giờ VN)', () => {
  it('hôm nay → HH:mm', () => {
    expect(conversationTime('2026-11-23T01:05:00Z', NOW)).toEqual({ kind: 'time', text: '08:05' });
    // 00:30 giờ VN hôm nay = 17:30Z hôm trước
    expect(conversationTime('2026-11-22T17:30:00Z', NOW)).toEqual({ kind: 'time', text: '00:30' });
  });

  it('hôm qua → "Hôm qua"', () => {
    expect(conversationTime('2026-11-22T16:59:00Z', NOW)).toEqual({ kind: 'yesterday' }); // 23:59 22/11 VN
  });

  it('cũ hơn → dd/MM', () => {
    expect(conversationTime('2026-11-20T03:00:00Z', NOW)).toEqual({ kind: 'date', text: '20/11' });
  });
});

describe('chatRows: nhóm tin theo ngày (FlatList inverted)', () => {
  it('chèn dải ngày phía trên mỗi nhóm, theo giờ VN', () => {
    const messages: ChatMessage[] = [
      { id: 'c', seq: 3, createdAt: '2026-11-23T02:00:00Z' }, // hôm nay 09:00
      { id: 'b', seq: 2, createdAt: '2026-11-22T17:10:00Z' }, // hôm nay 00:10
      { id: 'a', seq: 1, createdAt: '2026-11-22T16:50:00Z' }, // hôm qua 23:50
      { id: 'z', seq: 0, createdAt: '2026-11-18T05:00:00Z' },
    ];
    const rows = chatRows(messages, NOW).map((r) => (r.kind === 'message' ? r.key : r.day));
    expect(rows).toEqual([
      'c',
      'b',
      { kind: 'today' },
      'a',
      { kind: 'yesterday' },
      'z',
      { kind: 'date', text: '18/11/2026' },
    ]);
  });
});

describe('seenMessageId ("Đã xem")', () => {
  const messages: ChatMessage[] = [
    { id: 'm4', seq: 4, senderId: 'other' },
    { id: 'm3', seq: 3, senderId: 'me' },
    { id: 'm2', seq: 2, senderId: 'me' },
  ];

  it('tin cuối của mình có seq ≤ otherReadSeq → gắn nhãn tin đó', () => {
    expect(seenMessageId(messages, 'me', 3)).toBe('m3');
    expect(seenMessageId(messages, 'me', 10)).toBe('m3');
  });

  it('bên kia chưa đọc tới tin cuối của mình → không hiện', () => {
    expect(seenMessageId(messages, 'me', 2)).toBeNull();
    expect(seenMessageId(messages, 'me', 0)).toBeNull();
  });

  it('tin pending (seq 0) không tính', () => {
    expect(seenMessageId([{ clientMessageId: 'p', seq: 0, senderId: 'me' }, ...messages], 'me', 3)).toBe('m3');
  });
});

describe('F6: classifyInvitations và nút "Bắt đầu"', () => {
  const inv = (
    id: number,
    status: RunInvitation['status'],
    minutesFromNow: number,
    inviter = 'other',
  ): RunInvitation => ({
    id,
    status,
    inviter: { userId: inviter },
    invitee: { userId: inviter === 'me' ? 'other' : 'me' },
    scheduledAt: new Date(NOW + minutesFromNow * MIN).toISOString(),
  });

  it('chia Sắp tới / Lời mời (nhận, gửi) / Đã qua, bỏ trùng id', () => {
    const received = [
      inv(1, 'ACCEPTED', 120),
      inv(2, 'PENDING', 60),
      inv(3, 'ACCEPTED', -30),
      inv(4, 'DECLINED', 90),
      inv(7, 'ACCEPTED', 20),
    ];
    const sent = [
      inv(5, 'PENDING', 45, 'me'),
      inv(6, 'CANCELLED', 30, 'me'),
      inv(8, 'EXPIRED', -600, 'me'),
      inv(1, 'ACCEPTED', 120),
    ];
    const b = classifyInvitations(received, sent, NOW);
    expect(b.upcoming.map((i) => i.id)).toEqual([7, 1]); // gần nhất trước
    expect(b.pendingReceived.map((i) => i.id)).toEqual([2]);
    expect(b.pendingSent.map((i) => i.id)).toEqual([5]);
    expect(b.past.map((i) => i.id)).toEqual([4, 6, 3, 8]); // mới nhất trước
  });

  it('PENDING đã quá giờ hẹn → Đã qua', () => {
    const b = classifyInvitations([inv(9, 'PENDING', -5)], [], NOW);
    expect(b.pendingReceived).toHaveLength(0);
    expect(b.past.map((i) => i.id)).toEqual([9]);
  });

  it('"Bắt đầu" chỉ bật trong 15 phút trước giờ hẹn', () => {
    const at = new Date(NOW + 30 * MIN).toISOString();
    expect(canStartAppointment(at, NOW)).toBe(false); // còn 30 phút
    expect(canStartAppointment(at, NOW + 14 * MIN)).toBe(false); // còn 16 phút
    expect(canStartAppointment(at, NOW + 15 * MIN)).toBe(true); // còn đúng 15 phút
    expect(canStartAppointment(at, NOW + 29 * MIN)).toBe(true);
    expect(canStartAppointment(at, NOW + 30 * MIN)).toBe(false); // đã tới giờ → sang Đã qua
    expect(canStartAppointment(undefined, NOW)).toBe(false);
  });

  it('"còn x giờ y phút"', () => {
    expect(untilParts(new Date(NOW + 95 * MIN).toISOString(), NOW)).toEqual({ hours: 1, minutes: 35 });
    expect(untilParts(new Date(NOW - MIN).toISOString(), NOW)).toBeNull();
  });
});

describe('F5: giờ hẹn', () => {
  it('giờ VN → UTC đúng (kể cả qua ngày)', () => {
    expect(vnDateTimeToUtc('2026-11-23', '18:30')).toBe('2026-11-23T11:30:00.000Z');
    expect(vnDateTimeToUtc('2026-11-24', '05:00')).toBe('2026-11-23T22:00:00.000Z');
    expect(vnDateTimeToUtc('2026-12-01', '00:00')).toBe('2026-11-30T17:00:00.000Z');
  });

  it('mặc định giờ tròn kế tiếp theo giờ VN', () => {
    expect(nextRoundHour(Date.parse('2026-11-23T17:20:00+07:00'))).toEqual({ date: '2026-11-23', time: '18:00' });
    expect(nextRoundHour(Date.parse('2026-11-23T23:40:00+07:00'))).toEqual({ date: '2026-11-24', time: '00:00' });
  });

  it('chặn giờ đã qua, < 5 phút, > 7 ngày', () => {
    expect(checkSchedule('2026-11-23', '09:30', NOW)).toEqual({ ok: false, reason: 'past' });
    expect(checkSchedule('2026-11-23', '10:00', NOW)).toEqual({ ok: false, reason: 'past' });
    expect(checkSchedule('2026-11-23', '10:03', NOW)).toEqual({ ok: false, reason: 'tooSoon' });
    expect(checkSchedule('2026-11-30', '10:05', NOW)).toEqual({ ok: false, reason: 'tooFar' });
    expect(checkSchedule('2026-11-23', '10:30', NOW)).toEqual({ ok: true, iso: '2026-11-23T03:30:00.000Z' });
    expect(checkSchedule('2026-11-30', '10:00', NOW)).toEqual({ ok: true, iso: '2026-11-30T03:00:00.000Z' });
  });
});

describe('parseSosLocation (FRIEND_SOS)', () => {
  it('lấy link bản đồ và toạ độ trong nội dung', () => {
    const body = 'An đang cần trợ giúp khẩn cấp lúc 06:12. Vị trí: https://maps.google.com/?q=21.028511,105.804817';
    expect(parseSosLocation(body)).toEqual({
      mapUrl: 'https://maps.google.com/?q=21.028511,105.804817',
      lat: 21.028511,
      lng: 105.804817,
    });
  });

  it('không có vị trí → null', () => {
    expect(parseSosLocation('An đang cần trợ giúp khẩn cấp lúc 06:12. Vị trí: không xác định')).toEqual({
      mapUrl: null,
      lat: null,
      lng: null,
    });
  });
});
