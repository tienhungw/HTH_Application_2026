import { addDays, vnDateString, vnDayMonth, vnDayMonthYear, vnHourMinute, vnParts, VN_OFFSET_MS } from '@/utils/vnTime';
import { SOCIAL_LIMITS, type ChatMessage, type RunInvitation } from './types';

/**
 * Hàm thuần của bạn bè / chat / lời mời chạy (giai đoạn 7). Giờ theo Việt Nam, gửi server dạng UTC.
 */

// ---------- Hội thoại ----------

export type PreviewKind = 'text' | 'image' | 'voice' | 'route' | 'invite' | 'recalled' | 'empty';

/** Xem trước tin cuối ở danh sách hội thoại; tin của mình có tiền tố "Bạn: ". */
export function lastMessagePreview(
  message: ChatMessage | null | undefined,
  myId: string | null | undefined,
  label: (kind: Exclude<PreviewKind, 'text' | 'empty'> | 'you') => string,
): string {
  if (!message) {
    return '';
  }
  let body: string;
  if (message.recalled) {
    body = label('recalled');
  } else if (message.type === 'IMAGE') {
    body = label('image');
  } else if (message.type === 'VOICE') {
    body = label('voice');
  } else if (message.type === 'ROUTE') {
    body = label('route');
  } else if (message.type === 'INVITE') {
    body = label('invite');
  } else {
    body = (message.content ?? '').replace(/\s+/g, ' ').trim();
  }
  return myId && message.senderId === myId ? `${label('you')}${body}` : body;
}

export type TimeLabel = { kind: 'time' | 'date'; text: string } | { kind: 'yesterday' };

/** Giờ ở danh sách hội thoại: hôm nay HH:mm, hôm qua "Hôm qua", cũ hơn dd/MM (giờ VN). */
export function conversationTime(iso: string, now: number): TimeLabel {
  const day = vnDateString(iso);
  const today = vnDateString(now);
  if (day === today) {
    return { kind: 'time', text: vnHourMinute(iso) };
  }
  if (day === addDays(today, -1)) {
    return { kind: 'yesterday' };
  }
  return { kind: 'date', text: vnDayMonth(iso) };
}

export type DayKey = { kind: 'today' | 'yesterday' } | { kind: 'date'; text: string };

/** Nhãn dải ngày trong F3: "Hôm nay", "Hôm qua", dd/MM/yyyy. */
export function dayLabel(iso: string, now: number): DayKey {
  const day = vnDateString(iso);
  const today = vnDateString(now);
  if (day === today) {
    return { kind: 'today' };
  }
  if (day === addDays(today, -1)) {
    return { kind: 'yesterday' };
  }
  return { kind: 'date', text: vnDayMonthYear(iso) };
}

export type ChatRow =
  { kind: 'message'; key: string; message: ChatMessage } | { kind: 'day'; key: string; day: DayKey };

/**
 * Danh sách cho FlatList inverted (mới nhất ở đầu mảng): chèn dải ngày SAU tin cuối cùng của mỗi ngày trong mảng
 * (nghĩa là phía trên nhóm khi hiển thị).
 */
export function chatRows(messagesNewestFirst: readonly ChatMessage[], now: number): ChatRow[] {
  const rows: ChatRow[] = [];
  messagesNewestFirst.forEach((m, i) => {
    rows.push({ kind: 'message', key: m.id ?? m.clientMessageId ?? `m${i}`, message: m });
    const next = messagesNewestFirst[i + 1];
    const day = m.createdAt ? vnDateString(m.createdAt) : '';
    const nextDay = next?.createdAt ? vnDateString(next.createdAt) : null;
    if (m.createdAt && day !== nextDay) {
      rows.push({ kind: 'day', key: `day-${day}`, day: dayLabel(m.createdAt, now) });
    }
  });
  return rows;
}

/** "Đã xem": tin cuối của mình (seq lớn nhất) có seq ≤ otherReadSeq. Trả id tin để gắn nhãn. */
export function seenMessageId(messages: readonly ChatMessage[], myId: string, otherReadSeq: number): string | null {
  const mine = messages.filter((m) => m.senderId === myId && typeof m.seq === 'number' && m.seq > 0);
  if (mine.length === 0) {
    return null;
  }
  const last = mine.reduce((a, b) => ((b.seq ?? 0) > (a.seq ?? 0) ? b : a));
  return (last.seq ?? 0) <= otherReadSeq ? (last.id ?? null) : null;
}

// ---------- Lời mời chạy (F6, U10) ----------

export type InvitationBuckets = {
  upcoming: RunInvitation[];
  pendingReceived: RunInvitation[];
  pendingSent: RunInvitation[];
  past: RunInvitation[];
};

const time = (iso: string | undefined) => (iso ? Date.parse(iso) : NaN);

/**
 * Gộp lời mời đã nhận + đã gửi (bỏ trùng id) rồi chia tab:
 * Sắp tới = ACCEPTED ở tương lai (gần nhất trước); Lời mời = PENDING (đã nhận / đã gửi);
 * Đã qua = ACCEPTED đã qua giờ + DECLINED / CANCELLED / EXPIRED (mới nhất trước).
 */
export function classifyInvitations(
  received: readonly RunInvitation[],
  sent: readonly RunInvitation[],
  now: number,
): InvitationBuckets {
  const seen = new Set<number>();
  const all: { inv: RunInvitation; mine: boolean }[] = [];
  for (const [list, mine] of [
    [received, false],
    [sent, true],
  ] as const) {
    for (const inv of list) {
      if (inv.id === undefined || seen.has(inv.id)) {
        continue;
      }
      seen.add(inv.id);
      all.push({ inv, mine });
    }
  }
  const out: InvitationBuckets = { upcoming: [], pendingReceived: [], pendingSent: [], past: [] };
  for (const { inv, mine } of all) {
    const at = time(inv.scheduledAt);
    if (inv.status === 'ACCEPTED' && at > now) {
      out.upcoming.push(inv);
    } else if (inv.status === 'PENDING' && (Number.isNaN(at) || at > now)) {
      (mine ? out.pendingSent : out.pendingReceived).push(inv);
    } else {
      out.past.push(inv);
    }
  }
  out.upcoming.sort((a, b) => time(a.scheduledAt) - time(b.scheduledAt));
  out.pendingReceived.sort((a, b) => time(a.scheduledAt) - time(b.scheduledAt));
  out.pendingSent.sort((a, b) => time(a.scheduledAt) - time(b.scheduledAt));
  out.past.sort((a, b) => time(b.scheduledAt) - time(a.scheduledAt));
  return out;
}

/** Nút "Bắt đầu" (U10): chỉ bật từ 15 phút trước giờ hẹn tới giờ hẹn. */
export function canStartAppointment(scheduledAt: string | undefined, now: number): boolean {
  const at = time(scheduledAt);
  return Number.isFinite(at) && now >= at - SOCIAL_LIMITS.startBeforeMinutes * 60_000 && now < at;
}

/** "Còn x giờ y phút" tới giờ hẹn. */
export function untilParts(scheduledAt: string | undefined, now: number): { hours: number; minutes: number } | null {
  const at = time(scheduledAt);
  if (!Number.isFinite(at) || at <= now) {
    return null;
  }
  const minutes = Math.ceil((at - now) / 60_000);
  return { hours: Math.floor(minutes / 60), minutes: minutes % 60 };
}

/** "X mời bạn chạy lúc HH:mm, dd/MM/yyyy" (U9): phần giờ, ngày theo giờ VN. */
export const invitationWhen = (iso: string) => ({ time: vnHourMinute(iso), date: vnDayMonthYear(iso) });

// ---------- F5: chọn ngày giờ ----------

/** Ngày "yyyy-MM-dd" + giờ "HH:mm" theo giờ Việt Nam → Instant UTC (ISO). */
export function vnDateTimeToUtc(date: string, hhmm: string): string {
  const [y, m, d] = date.split('-').map(Number);
  const [h, min] = hhmm.split(':').map(Number);
  return new Date(Date.UTC(y ?? 1970, (m ?? 1) - 1, d ?? 1, h ?? 0, min ?? 0) - VN_OFFSET_MS).toISOString();
}

/** Giờ tròn kế tiếp theo giờ VN (mặc định ở F5): 17:20 → 18:00 cùng ngày; 23:40 → 00:00 hôm sau. */
export function nextRoundHour(now: number): { date: string; time: string } {
  const next = new Date(Math.floor(now / 3_600_000) * 3_600_000 + 3_600_000);
  const p = vnParts(next);
  return { date: vnDateString(next), time: `${String(p.hour).padStart(2, '0')}:00` };
}

export type ScheduleCheck = { ok: true; iso: string } | { ok: false; reason: 'past' | 'tooSoon' | 'tooFar' };

/** Giờ hẹn phải ở tương lai, ≥ 5 phút và ≤ 7 ngày (validateSchedule của social-service). */
export function checkSchedule(date: string, hhmm: string, now: number): ScheduleCheck {
  const iso = vnDateTimeToUtc(date, hhmm);
  const at = Date.parse(iso);
  if (at <= now) {
    return { ok: false, reason: 'past' };
  }
  if (at < now + SOCIAL_LIMITS.scheduleMinAheadMinutes * 60_000) {
    return { ok: false, reason: 'tooSoon' };
  }
  if (at > now + SOCIAL_LIMITS.scheduleMaxAheadDays * 86_400_000) {
    return { ok: false, reason: 'tooFar' };
  }
  return { ok: true, iso };
}

// ---------- SOS của bạn bè ----------

/**
 * Thông báo FRIEND_SOS chỉ có nội dung đã dịch "{tên} đang cần trợ giúp khẩn cấp lúc {giờ}. Vị trí: {mapUrl}" (social
 * SosServiceImpl). Lấy link bản đồ và toạ độ từ link https://maps.google.com/?q=lat,lng nếu có.
 */
export function parseSosLocation(body: string | null | undefined): {
  mapUrl: string | null;
  lat: number | null;
  lng: number | null;
} {
  const url = /(https?:\/\/[^\s]+)/.exec(body ?? '')?.[1]?.replace(/[.,)]+$/, '') ?? null;
  const q = url ? /[?&]q=(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)/.exec(url) : null;
  const lat = q ? Number(q[1]) : NaN;
  const lng = q ? Number(q[2]) : NaN;
  const valid = Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
  return { mapUrl: url, lat: valid ? lat : null, lng: valid ? lng : null };
}
