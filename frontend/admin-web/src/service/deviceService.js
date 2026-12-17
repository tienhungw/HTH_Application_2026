import { authorized } from './httpClient';

export const deviceService = {
  statistics: () => authorized('/admin/devices/statistics'),
  search: (params) => authorized('/admin/devices', { params }),
  detail: (deviceId) => authorized(`/admin/devices/${deviceId}`),
  history: (deviceId, params) => authorized(`/admin/devices/${deviceId}/history`, { params }),
  /** Trả kèm thông tin MQTT; mật khẩu chỉ có trong response này. */
  create: (body) => authorized('/admin/devices', { method: 'POST', body }),
  /** Không có userId: gỡ mọi tài khoản đang ghép. */
  unpair: (deviceId, userId, reason) => authorized(`/admin/devices/${deviceId}/pairings`, { method: 'DELETE', params: { userId }, body: { reason } }),
  /** action = DISABLE (bắt buộc lý do) | ENABLE. */
  changeStatus: (deviceId, action, reason) => authorized(`/admin/devices/${deviceId}/status`, { method: 'PATCH', body: { action, reason } }),
  resetCredentials: (deviceId) => authorized(`/admin/devices/${deviceId}/credentials/reset`, { method: 'POST', body: { resetMqttPassword: true } }),
};
