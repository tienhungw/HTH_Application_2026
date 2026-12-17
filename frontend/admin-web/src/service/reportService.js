import { authorized } from './httpClient';

export const reportService = {
  statistics: () => authorized('/admin/reports/statistics'),
  search: (params) => authorized('/admin/reports', { params }),
  detail: (id) => authorized(`/admin/reports/${id}`),
  /** RESOLVED / REJECTED bắt buộc ghi chú; người gửi nhận thông báo. */
  changeStatus: (id, status, adminNote) => authorized(`/admin/reports/${id}/status`, { method: 'PATCH', body: { status, adminNote } }),
};
