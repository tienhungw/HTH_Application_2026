import { authorized } from './httpClient';

/** route-service (FastAPI): thống kê gợi ý tuyến và bộ xếp hạng AI. */
export const routeService = {
  statistics: (days) => authorized('/admin/routes/statistics', { params: { days } }),
  ranker: () => authorized('/admin/routes/ranker'),
  jobs: (params) => authorized('/admin/routes/ranker/jobs', { params }),
  versions: (params) => authorized('/admin/routes/ranker/versions', { params }),
  /** Chạy job huấn luyện lại ngay (vẫn kiểm tra ngưỡng), chạy nền. */
  runJob: () => authorized('/admin/routes/ranker/jobs', { method: 'POST' }),
  rollback: () => authorized('/admin/routes/ranker/rollback', { method: 'POST' }),
};
