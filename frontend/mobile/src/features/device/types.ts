import type { components } from '@/types/api/device';

type S = components['schemas'];

/** DTO device-service (src/types/api/device.ts). */
export type MyDevice = S['MyDeviceResponse'];
export type LatestTelemetry = S['LatestTelemetryResponse'];
export type PairDeviceRequest = S['PairDeviceRequest'];

/** U1: chỉ 2 trạng thái hiển thị (đang tải thì chưa kết luận). */
export type DeviceReadiness = 'ready' | 'notConnected' | 'loading';

/** Mã lỗi device-service (DeviceErrorCode, dải 6xxx) app xử lý riêng. */
export const DeviceError = {
  DEVICE_NOT_FOUND: 6001,
  USER_ALREADY_HAS_DEVICE: 6005,
  NO_DEVICE_PAIRED: 6006,
  DEVICE_DISABLED: 6007,
  PAIRING_TOO_MANY_ATTEMPTS: 6008,
  NO_RECENT_TELEMETRY: 6009,
  DEVICE_PAIRING_LIMIT_REACHED: 6015,
} as const;

/** Làm mới trạng thái thiết bị khi màn đang mở (D1). */
export const DEVICE_POLL_MS = 10_000;
