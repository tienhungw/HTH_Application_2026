/**
 * Giờ Việt Nam (Asia/Ho_Chi_Minh, UTC+7, không có giờ mùa hè) bằng phép tính trên UTC: kết quả không phụ thuộc múi giờ
 * của máy (máy để TZ khác, test chạy ở TZ khác vẫn đúng). Server luôn trả / nhận Instant UTC (ISO-8601).
 */
import dayjs from '@/lib/dayjs';

export const VN_OFFSET_MS = 7 * 60 * 60 * 1000;
const DAY_MS = 24 * 60 * 60 * 1000;

const pad = (n: number) => String(n).padStart(2, '0');

/** Các thành phần ngày giờ theo giờ Việt Nam. weekday: 0 = Chủ nhật. */
export function vnParts(input: Date | string | number) {
  const t = new Date(input).getTime() + VN_OFFSET_MS;
  const d = new Date(t);
  return {
    year: d.getUTCFullYear(),
    month: d.getUTCMonth() + 1,
    day: d.getUTCDate(),
    hour: d.getUTCHours(),
    minute: d.getUTCMinutes(),
    weekday: d.getUTCDay(),
  };
}

/** "yyyy-MM-dd" theo giờ Việt Nam. */
export function vnDateString(input: Date | string | number): string {
  const p = vnParts(input);
  return `${p.year}-${pad(p.month)}-${pad(p.day)}`;
}

/** "yyyy-MM" theo giờ Việt Nam (khóa nhóm tháng ở lịch sử). */
export function vnMonthKey(input: Date | string | number): string {
  const p = vnParts(input);
  return `${p.year}-${pad(p.month)}`;
}

/** 00:00 ngày "yyyy-MM-dd" giờ Việt Nam → Instant UTC (ISO). */
export function vnStartOfDayUtc(date: string): string {
  const [y, m, d] = date.split('-').map(Number);
  return new Date(Date.UTC(y ?? 1970, (m ?? 1) - 1, d ?? 1) - VN_OFFSET_MS).toISOString();
}

/** Hết ngày "yyyy-MM-dd" giờ Việt Nam (= 00:00 ngày hôm sau) → Instant UTC (ISO), dùng làm cận trên loại trừ. */
export function vnEndOfDayUtc(date: string): string {
  return new Date(new Date(vnStartOfDayUtc(date)).getTime() + DAY_MS).toISOString();
}

export type DayPeriod = 'morning' | 'noon' | 'afternoon' | 'evening';

/** Lời chào: 04:00–11:59 sáng, 12:00–17:59 chiều, còn lại tối. */
export function greetingPeriod(now: Date | number = Date.now()): DayPeriod {
  const { hour } = vnParts(now);
  if (hour >= 4 && hour < 11) {
    return 'morning';
  }
  if (hour >= 11 && hour < 13) {
    return 'noon';
  }
  if (hour >= 13 && hour < 18) {
    return 'afternoon';
  }
  return 'evening';
}

/** Ngày giờ tại Việt Nam; thứ tự ngày/tháng theo ngôn ngữ đang chọn. */
export function vnDayMonthYear(input: Date | string | number): string {
  const p = vnParts(input);
  return dayjs.locale() === 'en'
    ? `${pad(p.month)}/${pad(p.day)}/${p.year}`
    : `${pad(p.day)}/${pad(p.month)}/${p.year}`;
}
export function vnHourMinute(input: Date | string | number): string {
  const p = vnParts(input);
  return `${pad(p.hour)}:${pad(p.minute)}`;
}
/** "dd/MM/yyyy HH:mm" giờ Việt Nam (không dùng dayjs.tz: Intl múi giờ trên Hermes trả Invalid Date). */
export function vnDateTime(input: Date | string | number): string {
  return `${vnDayMonthYear(input)} ${vnHourMinute(input)}`;
}
export function vnDayMonth(input: Date | string | number): string {
  const p = vnParts(input);
  return dayjs.locale() === 'en' ? `${pad(p.month)}/${pad(p.day)}` : `${pad(p.day)}/${pad(p.month)}`;
}

/** Cộng / trừ ngày trên chuỗi "yyyy-MM-dd". */
export function addDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number);
  const t = new Date(Date.UTC(y ?? 1970, (m ?? 1) - 1, (d ?? 1) + days));
  return `${t.getUTCFullYear()}-${pad(t.getUTCMonth() + 1)}-${pad(t.getUTCDate())}`;
}

/** Cộng / trừ tháng (giữ ngày trong giới hạn của tháng đích). */
export function addMonths(date: string, months: number): string {
  const [y, m, d] = date.split('-').map(Number);
  const target = new Date(Date.UTC(y ?? 1970, (m ?? 1) - 1 + months, 1));
  const last = new Date(Date.UTC(target.getUTCFullYear(), target.getUTCMonth() + 1, 0)).getUTCDate();
  return `${target.getUTCFullYear()}-${pad(target.getUTCMonth() + 1)}-${pad(Math.min(d ?? 1, last))}`;
}

/** Thứ Hai của tuần chứa ngày (tuần Thứ Hai → Chủ nhật, như HomeSummaryResponse). */
export function mondayOf(date: string): string {
  const [y, m, d] = date.split('-').map(Number);
  const weekday = new Date(Date.UTC(y ?? 1970, (m ?? 1) - 1, d ?? 1)).getUTCDay();
  return addDays(date, -((weekday + 6) % 7));
}

/** Thời gian tương đối cho thông báo: < 1 phút "Vừa xong", < 1 giờ "x phút trước", < 1 ngày "x giờ trước", < 7 ngày "x ngày trước", còn lại dd/MM/yyyy. */
export type RelativeTime =
  { kind: 'now' } | { kind: 'minutes' | 'hours' | 'days'; count: number } | { kind: 'date'; text: string };

export function relativeTime(iso: string, now: Date | number = Date.now()): RelativeTime {
  const diff = new Date(now).getTime() - new Date(iso).getTime();
  const minutes = Math.floor(diff / 60000);
  if (minutes < 1) {
    return { kind: 'now' };
  }
  if (minutes < 60) {
    return { kind: 'minutes', count: minutes };
  }
  const hours = Math.floor(minutes / 60);
  if (hours < 24) {
    return { kind: 'hours', count: hours };
  }
  const days = Math.floor(hours / 24);
  if (days < 7) {
    return { kind: 'days', count: days };
  }
  return { kind: 'date', text: vnDayMonthYear(iso) };
}

/**
 * Chuẩn hoá phần lẻ của giây trong chuỗi thời gian ISO về đúng 3 chữ số ("03:18:50.4+07:00" → "03:18:50.400+07:00").
 * Backend (Jackson) bỏ số 0 cuối nên có thể trả 1–9 chữ số; Hermes (JS engine trên máy) không đọc được dạng khác
 * 3 chữ số → new Date / dayjs ra "Invalid Date". Áp dụng trên chuỗi JSON thô trước khi parse.
 */
const ISO_FRACTION = /("\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})\.(\d{1,9})(?=(?:Z|[+-]\d{2}:\d{2})?")/g;
export function normalizeIsoFractions(json: string): string {
  return json.replace(ISO_FRACTION, (_m, head: string, frac: string) => `${head}.${frac.padEnd(3, '0').slice(0, 3)}`);
}

const ISO_WITH_FRACTION = /^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})\.(\d{1,9})(Z|[+-]\d{2}:\d{2})?$/;

/** Như normalizeIsoFractions nhưng trên dữ liệu đã parse (đi qua mọi object / mảng, trả bản mới). */
export function normalizeIsoDeep<T>(value: T): T {
  if (typeof value === 'string') {
    const m = ISO_WITH_FRACTION.exec(value);
    return (m ? `${m[1]}.${(m[2] ?? '').padEnd(3, '0').slice(0, 3)}${m[3] ?? ''}` : value) as T;
  }
  if (Array.isArray(value)) return value.map((v) => normalizeIsoDeep(v)) as T;
  if (value && typeof value === 'object') {
    const out: Record<string, unknown> = {};
    for (const [k, v] of Object.entries(value as Record<string, unknown>)) out[k] = normalizeIsoDeep(v);
    return out as T;
  }
  return value;
}
