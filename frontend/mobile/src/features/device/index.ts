// Những gì route (src/app) và feature khác được dùng từ feature này
export { DeviceScreen } from './screens/DeviceScreen';

// B4 (onboarding) dùng lại form ghép; Trang chủ (gđ 6), Chọn mục tiêu (gđ 5), Cá nhân (gđ 9) dùng trạng thái gọn (U1)
export { DeviceCodeForm, type DeviceCodeFormProps } from './components/DeviceCodeForm';
export { QrScanner, type QrScannerProps } from './components/QrScanner';
export { DeviceStatusCard, type DeviceStatusCardProps } from './components/DeviceStatusCard';
export { DeviceReadyBanner, type DeviceReadyBannerProps } from './components/DeviceReadyBanner';
export {
  deviceKeys,
  useDeviceLatest,
  useDeviceReadiness,
  useMyDevice,
  usePairDevice,
  useScreenPolling,
  useUnpairDevice,
} from './hooks';
export { deviceReadiness, isValidDeviceCode, normalizeDeviceCode, pairErrorMessage } from './code';
export type { DeviceReadiness, LatestTelemetry, MyDevice } from './types';
