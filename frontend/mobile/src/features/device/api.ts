import { api } from '@/lib/api-client';
import { isApiError } from '@/lib/errors';
import { DeviceError, type LatestTelemetry, type MyDevice } from './types';

/** device-service: thiết bị của tôi (D1, B4). */
const DEVICES = '/api/v1/devices';

export const deviceApi = {
  /** GET /devices/me: chưa ghép thì result = null. */
  me: async (): Promise<MyDevice | null> => (await api.get<MyDevice | null>(`${DEVICES}/me`)) ?? null,

  /**
   * GET /devices/me/latest: bản tin cảm biến trong 60 giây gần nhất. 6009 (chưa có dữ liệu gần đây) và 6006 (chưa
   * ghép) không phải lỗi với màn hình: trả null để hiện "Chưa nhận dữ liệu từ thiết bị".
   */
  latest: async (): Promise<LatestTelemetry | null> => {
    try {
      return (await api.get<LatestTelemetry | null>(`${DEVICES}/me/latest`)) ?? null;
    } catch (e) {
      if (isApiError(e) && (e.code === DeviceError.NO_RECENT_TELEMETRY || e.code === DeviceError.NO_DEVICE_PAIRED)) {
        return null;
      }
      throw e;
    }
  },

  /** POST /devices/pair {deviceCode} */
  pair: (deviceCode: string) => api.post<MyDevice>(`${DEVICES}/pair`, { deviceCode }),

  /** DELETE /devices/me */
  unpair: () => api.delete<void>(`${DEVICES}/me`),
};
