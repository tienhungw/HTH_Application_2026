import i18n from '@/lib/i18n';
import { getErrorMessage, isApiError } from '@/lib/errors';
import { DeviceError, type DeviceReadiness, type LatestTelemetry, type MyDevice } from './types';

/**
 * Mã thiết bị hth-<MAC> (D17), cùng regex với PairDeviceRequest (không phân biệt hoa thường, cho phép : - hoặc
 * khoảng trắng giữa các byte MAC). App bỏ khoảng trắng hai đầu và chuyển chữ thường trước khi kiểm tra / gửi.
 */
const DEVICE_CODE = /^hth-([0-9a-f]{2}[:\- ]?){5}[0-9a-f]{2}$/i;
export const DEVICE_CODE_MAX = 32; // PairDeviceRequest @Size(max = 32)

export const normalizeDeviceCode = (raw: string): string => raw.trim().toLowerCase();

export const isValidDeviceCode = (raw: string): boolean => {
  const code = normalizeDeviceCode(raw);
  return code.length <= DEVICE_CODE_MAX && DEVICE_CODE.test(code);
};

/** Câu báo lỗi khi ghép (APP_SPEC D1): 6001, 6005, 6007, 6008 có câu riêng; 6015 và lỗi khác dùng message server. */
export function pairErrorMessage(e: unknown): string {
  if (isApiError(e)) {
    switch (e.code) {
      case DeviceError.DEVICE_NOT_FOUND:
        return i18n.t('device.errors.notFound');
      case DeviceError.USER_ALREADY_HAS_DEVICE:
        return i18n.t('device.errors.alreadyHasDevice');
      case DeviceError.DEVICE_DISABLED:
        return i18n.t('device.errors.disabled');
      case DeviceError.PAIRING_TOO_MANY_ATTEMPTS:
        return i18n.t('device.errors.tooManyAttempts');
      default:
        break;
    }
  }
  return getErrorMessage(e);
}

/**
 * U1: 'ready' khi đã ghép, connectionStatus ONLINE và bản tin gần nhất có gpsReady = true; còn lại 'notConnected'.
 * Đang tải lần đầu (chưa biết có thiết bị hay không) → 'loading'.
 */
export function deviceReadiness(
  device: MyDevice | null | undefined,
  latest: LatestTelemetry | null | undefined,
  loading: boolean,
): DeviceReadiness {
  if (device === undefined && loading) {
    return 'loading';
  }
  if (!device || device.connectionStatus !== 'ONLINE') {
    return 'notConnected';
  }
  if (latest === undefined && loading) {
    return 'loading';
  }
  return latest?.gpsReady === true ? 'ready' : 'notConnected';
}
