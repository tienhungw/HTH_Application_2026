import type { components as RunningApi } from '@/types/api/running';
import type { components as SocialApi } from '@/types/api/social';

export type { LiveRunUpdate, RunEvent, RunSession, RunStatus, RunSummary, IntegrityStatus } from '@/types/run';

type R = RunningApi['schemas'];
type S = SocialApi['schemas'];

/** DTO running-service / social-service (src/types/api). */
export type RunDetail = R['RunDetailResponse'];
export type RunAction = NonNullable<R['RunActionRequest']['action']>;
export type HeartRateAlertResponse = R['HeartRateAlertResponse'];
export type SosRequest = R['SosRequest'];
export type SosResponse = R['SosResponse'];
export type SosAlert = S['SosAlertResponse'];
export type SosAlertPage = S['PageResponseSosAlertResponse'];
export type RunHistoryPage = R['PageResponseRunSummaryResponse'];
export type HeartRateSeries = R['HeartRateSeriesResponse'];
export type RunStatistics = R['RunStatisticsResponse'];
export type RunRatingRequest = R['RunRatingRequest'];
export type RunRating = R['RunRatingResponse'];
export type Split = R['SplitResponse'];
export type StatusLog = R['StatusLogResponse'];

/** RunRatingTag (running-service): 6 nhãn tích cực, 6 nhãn tiêu cực. */
export const POSITIVE_TAGS = ['SCENIC', 'SAFE', 'QUIET', 'GOOD_SURFACE', 'WELL_LIT', 'SHADY'] as const;
export const NEGATIVE_TAGS = [
  'CROWDED',
  'HEAVY_TRAFFIC',
  'POLLUTED',
  'POOR_SURFACE',
  'DARK',
  'CONFUSING_ROUTE',
] as const;
export type RatingTag = (typeof POSITIVE_TAGS)[number] | (typeof NEGATIVE_TAGS)[number];
/** RunRatingRequest: tối đa 5 nhãn, nhận xét ≤ 500 ký tự. */
export const RATING_LIMITS = { maxTags: 5, commentMax: 500 } as const;

/** Mã lỗi running-service (RunningErrorCode, dải 7xxx). */
export const RunError = {
  NO_ACTIVE_RUN: 7002,
  RUN_ALREADY_ACTIVE: 7003,
  INVALID_RUN_TRANSITION: 7004,
  DEVICE_NOT_PAIRED: 7005,
  DEVICE_OFFLINE: 7006,
  BODY_METRICS_REQUIRED: 7007,
  ROUTE_NOT_FOUND: 7008,
  DEPENDENCY_UNAVAILABLE: 7009,
  ALERT_NOT_ACTIVE: 7010,
  RUN_NOT_FOUND: 7001,
  RUN_NOT_RATEABLE: 7011,
  RATING_LOCKED: 7012,
  INVALID_PERIOD: 7013,
  DEVICE_IN_USE_BY_ANOTHER_ACCOUNT: 7014,
  NOT_FRIEND: 7016,
} as const;

/** Buổi chạy chỉ được tính thành tích khi đủ 100 m và 60 giây (RunSessionServiceImpl). */
export const COUNTED_MIN = { meters: 100, seconds: 60 } as const;

/**
 * Gần đích: hiện "Sắp tới đích". Bắt buộc xét cả quãng đường đã chạy vì tuyến vòng có điểm xuất phát cũng là đích; báo
 * sớm hơn điều kiện tự kết thúc của running-service (cách đích ≤ 10 m và ≥ 95% quãng đường).
 */
export const NEAR_FINISH_M = 200;
export const NEAR_FINISH_MIN_PROGRESS = 0.9;
