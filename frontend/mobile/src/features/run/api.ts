import { api } from '@/lib/api-client';
import { isApiError } from '@/lib/errors';
import {
  RunError,
  type HeartRateAlertResponse,
  type HeartRateSeries,
  type RunHistoryPage,
  type RunRating,
  type RunRatingRequest,
  type RunStatistics,
  type RunAction,
  type RunDetail,
  type RunSession,
  type RunSummary,
  type SosAlert,
  type SosAlertPage,
  type SosRequest,
  type SosResponse,
} from './types';

const RUNS = '/api/v1/runs';

/** Của tôi: /runs; của bạn bè: /runs/users/{id} (chỉ bạn bè, không phải bạn: 7016). */
const ownerBase = (owner?: string) => (owner ? `${RUNS}/users/${encodeURIComponent(owner)}` : RUNS);

export const runApi = {
  /** GET /runs/current: không có buổi (7002) → null. */
  current: async (): Promise<RunSession | null> => {
    try {
      return await api.get<RunSession>(`${RUNS}/current`);
    } catch (e) {
      if (isApiError(e) && e.code === RunError.NO_ACTIVE_RUN) {
        return null;
      }
      throw e;
    }
  },

  /** POST /runs {routeId} → RunSessionResponse. */
  start: (routeId: string) => api.post<RunSession>(RUNS, { routeId }),

  /** PATCH /runs/current {action}: PAUSE / RESUME → RunSessionResponse; FINISH / DISCARD → RunSummaryResponse. */
  pauseResume: (action: 'PAUSE' | 'RESUME') => api.patch<RunSession>(`${RUNS}/current`, { action }),
  finish: (action: Extract<RunAction, 'FINISH' | 'DISCARD'>) => api.patch<RunSummary>(`${RUNS}/current`, { action }),

  /** POST /runs/current/heart-rate-alerts/{alertId}/acknowledge. Cảnh báo không còn → 7010. */
  acknowledge: (alertId: string) =>
    api.post<HeartRateAlertResponse>(`${RUNS}/current/heart-rate-alerts/${encodeURIComponent(alertId)}/acknowledge`),

  /** POST /runs/sos: đang chạy server dùng vị trí thiết bị; vị trí điện thoại chỉ là dự phòng. */
  sos: (body: SosRequest) => api.post<SosResponse>(`${RUNS}/sos`, body),

  /** GET /runs/{runId}: E6 mở trực tiếp khi store trống. */
  detail: (runId: string, owner?: string) => api.get<RunDetail>(`${ownerBase(owner)}/${encodeURIComponent(runId)}`),

  /** GET /runs?from&to&page&size: lịch sử (from / to là Instant UTC). */
  /** withTrack=true: mỗi buổi kèm trackPreview (đường đã chạy rút gọn) để vẽ bản đồ nhỏ. */
  history: (params: { from?: string; to?: string; page: number; size: number; withTrack?: boolean }, owner?: string) =>
    api.get<RunHistoryPage>(ownerBase(owner), { params }),

  /** GET /runs/{runId}/heart-rate: tối đa 600 mẫu, ngưỡng, các lần cảnh báo. */
  heartRate: (runId: string, owner?: string) =>
    api.get<HeartRateSeries>(`${ownerBase(owner)}/${encodeURIComponent(runId)}/heart-rate`),

  /** GET /runs/statistics?period&date (date yyyy-MM-dd giờ VN, không ở tương lai). Sai kỳ → 7013. */
  statistics: (period: string, date?: string, owner?: string) =>
    api.get<RunStatistics>(`${ownerBase(owner)}/statistics`, { params: { period, ...(date ? { date } : {}) } }),

  /** PUT /runs/{runId}/rating {rating, tags, comment}. 7011 không đánh giá được, 7012 hết hạn sửa. */
  rate: (runId: string, body: RunRatingRequest) =>
    api.put<RunRating>(`${RUNS}/${encodeURIComponent(runId)}/rating`, body),

  /** social-service: GET /sos/alerts (mới nhất trước). */
  sosAlerts: (page = 0, size = 20) => api.get<SosAlertPage>('/api/v1/sos/alerts', { params: { page, size } }),

  /** social-service: POST /sos/alerts/{id}/resolve "Tôi đã an toàn". */
  resolveSos: (id: string) => api.post<SosAlert>(`/api/v1/sos/alerts/${encodeURIComponent(id)}/resolve`),
};
