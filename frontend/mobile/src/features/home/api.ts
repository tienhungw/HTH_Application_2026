import { api } from '@/lib/api-client';
import type { ClubEvent, HomeSummary } from './types';

export const homeApi = {
  /** GET /runs/home: tổng km, số buổi, km tuần này (tuần từ Thứ Hai, giờ VN), lần chạy gần nhất. */
  summary: () => api.get<HomeSummary>('/api/v1/runs/home'),
  /** GET /clubs/events/highlights?limit: sự kiện nổi bật (đang diễn ra trước, rồi sắp diễn ra). */
  highlights: (limit = 5) => api.get<ClubEvent[]>('/api/v1/clubs/events/highlights', { params: { limit } }),
};
