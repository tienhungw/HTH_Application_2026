import { COVERAGE_MARGIN_DEG, ROUTE_COVERAGE } from '@/constants/map';
import { formatNumber } from '@/utils/format';
import type { Goal, GoalType, StartPoint, SuggestionRequest } from './types';

/**
 * Mục tiêu E1 (APP_SPEC E1, D6: chỉ chạy vòng):
 * - Theo quãng đường 1–30 km, bước 0,5, mặc định 5. Gửi server tính MÉT (GOAL_LIMITS DISTANCE 1000–30000).
 * - Theo calo 50–3000 kcal, bước 50, mặc định 300 (GOAL_LIMITS CALORIES).
 */
export const GOAL_CONFIG = {
  DISTANCE: { min: 1, max: 30, step: 0.5, initial: 5, presets: [3, 5, 8, 10], decimals: 1 },
  CALORIES: { min: 50, max: 3000, step: 50, initial: 300, presets: [200, 300, 500], decimals: 0 },
} as const satisfies Record<
  GoalType,
  { min: number; max: number; step: number; initial: number; presets: number[]; decimals: number }
>;

export const defaultGoal = (type: GoalType): Goal => ({ type, value: GOAL_CONFIG[type].initial });

const roundToStep = (value: number, step: number) => Number((Math.round(value / step) * step).toFixed(2));

/** Kẹp về [min, max] và làm tròn theo bước. clamped = true khi giá trị bị đổi do ngoài khoảng. */
export function clampGoal(type: GoalType, value: number): { value: number; clamped: boolean } {
  const { min, max, step } = GOAL_CONFIG[type];
  const rounded = roundToStep(value, step);
  const clampedValue = Math.min(max, Math.max(min, rounded));
  return { value: clampedValue, clamped: value < min || value > max };
}

/** Nút −/+: một bước, không vượt biên. */
export function stepGoal(type: GoalType, value: number, direction: 1 | -1): number {
  const { step } = GOAL_CONFIG[type];
  return clampGoal(type, roundToStep(value, step) + direction * step).value;
}

/** Nhập tay ("5,5", "12"): sai định dạng → null; ngoài khoảng → kẹp về biên (clamped = true để báo nhẹ). */
export function parseGoalInput(type: GoalType, text: string): { value: number; clamped: boolean } | null {
  const normalized = text.trim().replace(',', '.');
  if (!/^\d+(\.\d+)?$/.test(normalized)) {
    return null;
  }
  return clampGoal(type, Number(normalized));
}

/** "5,0" (km, 1 chữ số thập phân) / "300" (kcal). */
export const formatGoalValue = (type: GoalType, value: number): string =>
  formatNumber(value, GOAL_CONFIG[type].decimals);

export class GoalRangeError extends Error {
  constructor(readonly goal: Goal) {
    super(`Goal out of range: ${goal.type} ${goal.value}`);
    this.name = 'GoalRangeError';
  }
}

/**
 * Body POST /routes/suggestions (camelCase): routeType luôn "LOOP" (D6); DISTANCE đổi km → mét.
 * Mục tiêu ngoài khoảng (ví dụ 0,5 km hoặc 30,5 km) → GoalRangeError, không gửi.
 */
export function buildSuggestionRequest(goal: Goal, start: StartPoint): SuggestionRequest {
  const { min, max } = GOAL_CONFIG[goal.type];
  if (!Number.isFinite(goal.value) || goal.value < min || goal.value > max) {
    throw new GoalRangeError(goal);
  }
  return {
    latitude: start.lat,
    longitude: start.lng,
    routeType: 'LOOP',
    goalType: goal.type,
    goalValue: goal.type === 'DISTANCE' ? Math.round(goal.value * 1000) : goal.value,
  };
}

/** Giá trị API (mét / kcal) → mục tiêu trên màn (km / kcal). */
export const goalFromApi = (type: GoalType, apiValue: number): Goal => ({
  type,
  value: type === 'DISTANCE' ? apiValue / 1000 : apiValue,
});

/** Điểm xuất phát nằm trong vùng route-service có dữ liệu (cùng lề với server, ngoài → 8001). */
export function isInCoverage({ lat, lng }: StartPoint): boolean {
  const m = COVERAGE_MARGIN_DEG;
  return (
    lat >= ROUTE_COVERAGE.south - m &&
    lat <= ROUTE_COVERAGE.north + m &&
    lng >= ROUTE_COVERAGE.west - m &&
    lng <= ROUTE_COVERAGE.east + m
  );
}

/**
 * E2 Xác nhận sức khỏe: thiếu ngày sinh, hoặc mục tiêu calo mà thiếu cân nặng → mở Sheet trước khi tìm tuyến.
 * forceWeight: server trả 8004 (cần cân nặng) → luôn hỏi cân nặng.
 */
export type HealthCheckProfile = {
  dateOfBirth?: string | null;
  health?: { weightKg?: number | null } | null;
};

export function needsHealthConfirm(
  profile: HealthCheckProfile | null | undefined,
  goalType: GoalType,
  forceWeight = false,
): { needDob: boolean; needWeight: boolean; open: boolean } {
  const needDob = !profile?.dateOfBirth;
  const needWeight = forceWeight || (goalType === 'CALORIES' && !profile?.health?.weightKg);
  return { needDob, needWeight, open: needDob || needWeight };
}
