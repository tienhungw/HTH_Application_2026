import i18n from '@/lib/i18n';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { NEAR_FINISH_M, NEAR_FINISH_MIN_PROGRESS, RunError } from './types';

/**
 * Hàm thuần của luồng chạy (E4 → E5 → E6), tách khỏi màn để test.
 */

// ---------- Nhịp tim ----------

export type HeartRateTone = 'success' | 'orange' | 'danger' | 'ink';

/** Màu nhịp tim theo ngưỡng: < 85% lục; 85% đến dưới 100% cam; ≥ 100% đỏ; không có ngưỡng → mực. null → "--". */
export function heartRateView(heartRate: number | null | undefined, threshold: number | null | undefined) {
  if (typeof heartRate !== 'number' || !Number.isFinite(heartRate)) {
    return { text: '--', tone: 'ink' as HeartRateTone };
  }
  const text = String(Math.round(heartRate));
  if (typeof threshold !== 'number' || threshold <= 0) {
    return { text, tone: 'ink' as HeartRateTone };
  }
  const ratio = heartRate / threshold;
  const tone: HeartRateTone = ratio >= 1 ? 'danger' : ratio >= 0.85 ? 'orange' : 'success';
  return { text, tone };
}

// ---------- Thời gian theo giờ server ----------

/** Giây còn lại tới deadline (giờ server). offsetMs = serverTime − giờ máy ở bản tin gần nhất. Không âm. */
export function secondsUntil(deadlineIso: string, nowMs: number, offsetMs: number): number {
  const deadline = Date.parse(deadlineIso);
  if (!Number.isFinite(deadline)) {
    return 0;
  }
  return Math.max(0, Math.ceil((deadline - (nowMs + offsetMs)) / 1000));
}

/**
 * Thời gian chạy hiển thị: activeDurationSeconds của bản tin + thời gian trôi kể từ serverTime của bản tin đó (chỉ khi
 * RUNNING; PAUSED thì đứng yên). Bản tin mới đến thì tự khớp lại.
 */
export function displayedDuration(
  live: { activeDurationSeconds?: number; serverTime?: string; status?: string } | null | undefined,
  nowMs: number,
  offsetMs: number,
): number {
  const base = live?.activeDurationSeconds ?? 0;
  if (!live || live.status !== 'RUNNING' || !live.serverTime) {
    return base;
  }
  const at = Date.parse(live.serverTime);
  if (!Number.isFinite(at)) {
    return base;
  }
  return base + Math.max(0, Math.floor((nowMs + offsetMs - at) / 1000));
}

// ---------- Lỗi bắt đầu chạy (E4, APP_SPEC bảng lỗi) ----------

export type StartRunAction =
  | { kind: 'openLive' }
  | { kind: 'device'; message: string }
  | { kind: 'openHealth' }
  | { kind: 'routeGone'; message: string }
  | { kind: 'retry'; message: string }
  | { kind: 'message'; message: string };

export function startRunErrorAction(e: unknown): StartRunAction {
  if (!isApiError(e)) {
    return { kind: 'message', message: getErrorMessage(e) };
  }
  switch (e.code) {
    case RunError.RUN_ALREADY_ACTIVE:
      return { kind: 'openLive' };
    case RunError.DEVICE_NOT_PAIRED:
      return { kind: 'device', message: i18n.t('run.start.deviceNotPaired') };
    case RunError.DEVICE_OFFLINE:
      return { kind: 'device', message: i18n.t('run.start.deviceOffline') };
    case RunError.BODY_METRICS_REQUIRED:
      return { kind: 'openHealth' };
    case RunError.ROUTE_NOT_FOUND:
      return { kind: 'routeGone', message: i18n.t('run.start.routeGone') };
    case RunError.DEVICE_IN_USE_BY_ANOTHER_ACCOUNT:
      return { kind: 'message', message: i18n.t('run.start.deviceInUse') };
    case RunError.DEPENDENCY_UNAVAILABLE:
      return { kind: 'retry', message: i18n.t('run.start.busy') };
    default:
      return e.isNetwork
        ? { kind: 'retry', message: getErrorMessage(e) }
        : { kind: 'message', message: getErrorMessage(e) };
  }
}

// ---------- Nút Chạy ----------

/** Nút Chạy giữa thanh tab: có buổi đang chạy → E5; không có (7002) hoặc lỗi mạng → E1. */
export function runEntryPath(hasActiveRun: boolean): '/run/live' | '/run/goal' {
  return hasActiveRun ? '/run/live' : '/run/goal';
}

/** % hoàn thành tuyến từ completionRatio 0–1 (làm tròn). */
export const completionPercent = (ratio: number | null | undefined): number | null =>
  typeof ratio === 'number' && Number.isFinite(ratio) ? Math.round(Math.min(1, Math.max(0, ratio)) * 100) : null;

/**
 * Dòng chữ trên thanh tiến độ E5:
 * - near: đã chạy ≥ 90% và cách đích < 200 m;
 * - toFinish: đã đủ quãng đường của tuyến nhưng còn xa đích (chạy lệch tuyến) → báo khoảng cách tới đích;
 * - remaining: còn lại bao nhiêu km của tuyến.
 */
export type FinishHint = { kind: 'near' } | { kind: 'toFinish' | 'remaining'; meters: number };

export function finishHint(
  live: { progress?: number; remainingMeters?: number; distanceToFinishMeters?: number | null } | null | undefined,
): FinishHint {
  const progress = live?.progress ?? 0;
  const toFinish = live?.distanceToFinishMeters;
  if (typeof toFinish === 'number') {
    if (progress >= NEAR_FINISH_MIN_PROGRESS && toFinish < NEAR_FINISH_M) {
      return { kind: 'near' };
    }
    if (progress >= 1) {
      return { kind: 'toFinish', meters: toFinish };
    }
  }
  return { kind: 'remaining', meters: live?.remainingMeters ?? 0 };
}
