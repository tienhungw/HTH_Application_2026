import type { components } from '@/types/api/route';

type S = components['schemas'];

/** DTO route-service (app/schemas/requests.py, responses.py; src/types/api/route.ts). */
export type SuggestionRequest = S['SuggestionRequest'];
export type SuggestionResponse = S['SuggestionResponse'];
export type RouteFeature = S['RouteFeature'];
export type RouteProperties = S['RouteProperties'];
export type WeatherSnapshot = S['WeatherSnapshot'];
export type ComponentScore = S['ComponentScore'];

export type GoalType = SuggestionRequest['goalType'];

/** Mục tiêu trên màn: DISTANCE tính km (bước 0,5), CALORIES tính kcal (bước 50). Gửi server thì đổi km → mét. */
export type Goal = { type: GoalType; value: number };

export type StartPoint = { lat: number; lng: number };

/** Tham số route E3 (/run/suggestions): goalValue đã theo đơn vị API (mét / kcal); hoặc requestId để mở lại. */
export type SuggestionsParams = {
  goalType?: string;
  goalValue?: string;
  latitude?: string;
  longitude?: string;
  requestId?: string;
  /** Chọn tuyến để mời bạn chạy (userId người được mời) */
  invite?: string;
};

/** Mã lỗi route-service (app/core/errors.py). */
export const RouteError = {
  OUT_OF_COVERAGE: 8001,
  NO_ROUTE_FOUND: 8002,
  GOAL_OUT_OF_RANGE: 8003,
  BODY_METRICS_REQUIRED: 8004,
  SUGGESTION_NOT_FOUND: 8005,
  ROUTE_NOT_FOUND: 8006,
  GENERATION_BUSY: 8008,
} as const;

/** Gợi ý mất ~4–5 giây, lần đầu có thể lâu hơn: timeout riêng 30 giây (mặc định api-client 20 giây). */
export const SUGGESTION_TIMEOUT_MS = 30_000;
