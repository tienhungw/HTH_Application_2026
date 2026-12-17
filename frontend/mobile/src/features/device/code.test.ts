import '@/lib/i18n';
import { ApiError } from '@/lib/errors';
import { deviceReadiness, isValidDeviceCode, normalizeDeviceCode, pairErrorMessage } from './code';
import type { LatestTelemetry, MyDevice } from './types';

describe('mã thiết bị (PairDeviceRequest)', () => {
  it('"HTH-24:6F:28:AB:CD:EF" hợp lệ, chuyển chữ thường', () => {
    expect(isValidDeviceCode('HTH-24:6F:28:AB:CD:EF')).toBe(true);
    expect(normalizeDeviceCode('  HTH-24:6F:28:AB:CD:EF ')).toBe('hth-24:6f:28:ab:cd:ef');
  });

  it.each(['hth-246f28abcdef', 'hth-24-6f-28-ab-cd-ef', ' hth-24 6f 28 ab cd ef '])('hợp lệ: "%s"', (code) => {
    expect(isValidDeviceCode(code)).toBe(true);
  });

  it.each(['hth-123', 'abc-246f28abcdef', 'hth-246f28abcdeg', ''])('không hợp lệ: "%s"', (code) => {
    expect(isValidDeviceCode(code)).toBe(false);
  });
});

describe('câu báo lỗi khi ghép (D1)', () => {
  const err = (code: number, message = 'server message') => new ApiError({ httpStatus: 409, code, message });

  it.each([
    [6001, 'Không tìm thấy thiết bị, kiểm tra lại mã'],
    [6005, 'Bạn đã kết nối một thiết bị khác, hãy gỡ trước'],
    [6007, 'Thiết bị đã bị vô hiệu hóa'],
    [6008, 'Thử sai quá nhiều lần, thử lại sau'],
  ])('%i → câu tiếng Việt', (code, text) => {
    expect(pairErrorMessage(err(code))).toBe(text);
  });

  it('6015 và lỗi khác → message server', () => {
    expect(pairErrorMessage(err(6015, 'Thiết bị đã đủ 3 tài khoản'))).toBe('Thiết bị đã đủ 3 tài khoản');
    expect(pairErrorMessage(err(6003, 'Ghép thất bại'))).toBe('Ghép thất bại');
  });
});

describe('deviceReadiness (U1)', () => {
  const device = (connectionStatus: 'ONLINE' | 'OFFLINE') =>
    ({
      deviceId: 'd1',
      deviceCode: 'hth-246f28abcdef',
      connectionStatus,
      pairedAccountCount: 1,
      maxPairings: 3,
    }) as MyDevice;
  const latest = (gpsReady: boolean) => ({ gpsReady, heartRateReady: true }) as LatestTelemetry;

  it('result null (chưa ghép) → notConnected', () => {
    expect(deviceReadiness(null, undefined, false)).toBe('notConnected');
  });

  it('offline → notConnected', () => {
    expect(deviceReadiness(device('OFFLINE'), latest(true), false)).toBe('notConnected');
  });

  it('online + gpsReady → ready', () => {
    expect(deviceReadiness(device('ONLINE'), latest(true), false)).toBe('ready');
  });

  it('online nhưng chưa có GPS / chưa có dữ liệu (6009) → notConnected', () => {
    expect(deviceReadiness(device('ONLINE'), latest(false), false)).toBe('notConnected');
    expect(deviceReadiness(device('ONLINE'), null, false)).toBe('notConnected');
  });

  it('đang tải lần đầu → loading', () => {
    expect(deviceReadiness(undefined, undefined, true)).toBe('loading');
  });
});
