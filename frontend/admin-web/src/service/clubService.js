import { authorized } from './httpClient';

export const clubService = {
  statistics: () => authorized('/admin/clubs/statistics'),
  search: (params) => authorized('/admin/clubs', { params }),
  events: (params) => authorized('/admin/clubs/events', { params }),
  requests: (params) => authorized('/admin/clubs/requests', { params }),
  detail: (clubId) => authorized(`/admin/clubs/${clubId}`),
  /** action = SUSPEND (bắt buộc lý do) | REACTIVATE. */
  changeStatus: (clubId, action, reason) => authorized(`/admin/clubs/${clubId}/status`, { method: 'PATCH', body: { action, reason } }),
  remove: (clubId, reason) => authorized(`/admin/clubs/${clubId}`, { method: 'DELETE', body: { reason } }),
  cancelEvent: (eventId, reason) => authorized(`/admin/clubs/events/${eventId}/cancel`, { method: 'POST', body: { reason } }),
  requestDetail: (requestId) => authorized(`/admin/clubs/requests/${requestId}`),
  /** action = APPROVE | REJECT (bắt buộc lý do). */
  reviewRequest: (requestId, action, reason) => authorized(`/admin/clubs/requests/${requestId}`, { method: 'PATCH', body: { action, reason } }),
};
