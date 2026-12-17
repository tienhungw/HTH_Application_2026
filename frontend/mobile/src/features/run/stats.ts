import { addDays, addMonths, mondayOf, vnEndOfDayUtc, vnMonthKey, vnStartOfDayUtc } from '@/utils/vnTime';
import type { RunSummary } from './types';

/**
 * Hàm thuần cho E8 (từng km, nhịp tim), E9 (lịch sử theo tháng), E10 (kỳ thống kê). Ngày giờ theo giờ Việt Nam.
 */

// ---------- Lịch sử ----------

export type MonthGroup = { key: string; year: number; month: number; totalMeters: number; data: RunSummary[] };

/** Nhóm theo tháng (giờ VN) theo thứ tự đã tải (mới nhất trước), tổng km tính từ các dòng đã tải; bỏ buổi đã hủy. */
export function groupRunsByMonth(runs: readonly RunSummary[]): MonthGroup[] {
  const groups: MonthGroup[] = [];
  const byKey = new Map<string, MonthGroup>();
  for (const run of runs) {
    if (run.status === 'DISCARDED' || !run.startedAt) {
      continue;
    }
    const key = vnMonthKey(run.startedAt);
    let group = byKey.get(key);
    if (!group) {
      const [y, m] = key.split('-').map(Number);
      group = { key, year: y ?? 0, month: m ?? 0, totalMeters: 0, data: [] };
      byKey.set(key, group);
      groups.push(group);
    }
    group.data.push(run);
    group.totalMeters += run.distanceMeters ?? 0;
  }
  return groups;
}

/** Khoảng ngày giờ VN [fromDate, toDate] (cả hai ngày) → from / to UTC của RunHistoryQuery. */
export function historyRangeUtc(fromDate?: string, toDate?: string): { from?: string; to?: string } {
  return {
    ...(fromDate ? { from: vnStartOfDayUtc(fromDate) } : {}),
    ...(toDate ? { to: vnEndOfDayUtc(toDate) } : {}),
  };
}

// ---------- Kỳ thống kê ----------

export const PERIODS = ['WEEK', 'MONTH', 'YEAR', 'ALL'] as const;
export type StatsPeriod = (typeof PERIODS)[number];

/** Ngày đại diện đầu kỳ chứa `date` (Thứ Hai / ngày 1 / 01-01). */
export function periodStart(period: StatsPeriod, date: string): string {
  switch (period) {
    case 'WEEK':
      return mondayOf(date);
    case 'MONTH':
      return `${date.slice(0, 7)}-01`;
    case 'YEAR':
      return `${date.slice(0, 4)}-01-01`;
    default:
      return date;
  }
}

/**
 * Kỳ trước / sau: trả "yyyy-MM-dd" (tham số date của GET /runs/statistics), hoặc null nếu không đi được
 * (ALL không có mũi tên; kỳ sau bắt đầu sau hôm nay = tương lai).
 */
export function shiftPeriod(period: StatsPeriod, date: string, direction: -1 | 1, today: string): string | null {
  if (period === 'ALL') {
    return null;
  }
  const start = periodStart(period, date);
  const next =
    period === 'WEEK'
      ? addDays(start, 7 * direction)
      : period === 'MONTH'
        ? addMonths(start, direction)
        : addMonths(start, 12 * direction);
  if (direction === 1 && next > today) {
    return null;
  }
  return next;
}

// ---------- Từng km ----------

export type SplitRow = { kmIndex: number; durationSeconds: number; averageHeartRate?: number | null };

/**
 * Km nhanh / chậm nhất (theo thời gian chạy km đó), chỉ xét km đủ 1000 m. Km cuối lẻ = km có kmIndex lớn nhất khi
 * tổng quãng đường không tròn km (partialMeters > 0).
 */
export function splitInsights(splits: readonly SplitRow[], totalMeters: number) {
  const sorted = [...splits].sort((a, b) => a.kmIndex - b.kmIndex);
  const fullKm = Math.floor(totalMeters / 1000);
  const last = sorted[sorted.length - 1];
  const partialIndex = last && last.kmIndex > fullKm ? last.kmIndex : null;
  const full = sorted.filter((s) => s.kmIndex !== partialIndex && s.durationSeconds > 0);
  let fastest: number | null = null;
  let slowest: number | null = null;
  if (full.length >= 2) {
    fastest = full.reduce((a, b) => (b.durationSeconds < a.durationSeconds ? b : a)).kmIndex;
    slowest = full.reduce((a, b) => (b.durationSeconds > a.durationSeconds ? b : a)).kmIndex;
  }
  const partialMeters = partialIndex !== null ? Math.round(totalMeters - fullKm * 1000) : 0;
  return { rows: sorted, fastest, slowest, partialIndex, partialMeters };
}

// ---------- Nhịp tim ----------

export type HrSample = { t: number; bpm: number };
export const MAX_CHART_POINTS = 300;

/** Giảm mẫu còn tối đa `max` điểm (trung bình theo nhóm liên tiếp; giữ điểm đầu, điểm cuối). */
export function downsampleSamples(samples: readonly HrSample[], max = MAX_CHART_POINTS): HrSample[] {
  if (samples.length <= max) {
    return [...samples];
  }
  const size = samples.length / max;
  const out: HrSample[] = [];
  for (let i = 0; i < max; i += 1) {
    const chunk = samples.slice(Math.floor(i * size), Math.floor((i + 1) * size));
    if (chunk.length > 0) {
      out.push({
        t: chunk[Math.floor(chunk.length / 2)]?.t ?? 0,
        bpm: Math.round(chunk.reduce((s, c) => s + c.bpm, 0) / chunk.length),
      });
    }
  }
  return out;
}

/**
 * Dải cảnh báo trên trục thời gian (giây kể từ lúc bắt đầu chạy): bắt đầu tại startedAt của cảnh báo, kết thúc khi nhịp
 * tim xuống dưới ngưỡng ở mẫu sau đó (hoặc mẫu cuối). HeartRateAlertSummary không có thời điểm kết thúc.
 */
export function alertBands(
  alerts: readonly { startedAt?: string }[],
  runStartedAt: string | null | undefined,
  samples: readonly HrSample[],
  threshold: number,
): { start: number; end: number }[] {
  const runStart = runStartedAt ? Date.parse(runStartedAt) : NaN;
  if (!Number.isFinite(runStart) || samples.length === 0) {
    return [];
  }
  const lastT = samples[samples.length - 1]?.t ?? 0;
  return alerts.flatMap((a) => {
    const at = a.startedAt ? Date.parse(a.startedAt) : NaN;
    if (!Number.isFinite(at)) {
      return [];
    }
    const start = Math.max(0, Math.round((at - runStart) / 1000));
    if (start > lastT) {
      return [];
    }
    const below = samples.find((s) => s.t > start && s.bpm < threshold);
    return [{ start, end: below ? below.t : lastT }];
  });
}
