import '@/lib/i18n';
import { ApiError } from '@/lib/errors';
import { routeDetailError, suggestionErrorAction } from './errors';
import { translateScoreBreakdown, weatherSummary } from './scores';

const err = (code: number | 'NETWORK' | 'TIMEOUT', message = 'server', fieldErrors?: Record<string, string>) =>
  new ApiError({ httpStatus: typeof code === 'number' ? 400 : 0, code, message, fieldErrors });

describe('suggestionErrorAction', () => {
  it('8001 → về E1, nút "Chọn lại điểm"', () => {
    expect(suggestionErrorAction(err(8001))).toEqual({
      kind: 'backToGoal',
      code: 8001,
      message: 'Vị trí này nằm ngoài khu vực có bản đồ (Hà Nội)',
      changePoint: true,
    });
  });

  it('8002 → về E1, gợi ý đổi quãng đường', () => {
    expect(suggestionErrorAction(err(8002))).toMatchObject({
      kind: 'backToGoal',
      message: 'Không tìm được tuyến phù hợp, thử đổi quãng đường',
      changePoint: false,
    });
  });

  it('8003 / 1001 → về E1 với message server', () => {
    expect(suggestionErrorAction(err(8003, 'Mục tiêu từ 1 đến 30 km'))).toMatchObject({
      kind: 'backToGoal',
      message: 'Mục tiêu từ 1 đến 30 km',
    });
    expect(suggestionErrorAction(err(1001, 'Dữ liệu sai', { goalValue: 'Quãng đường 1000–30000 m' }))).toMatchObject({
      kind: 'backToGoal',
      message: 'Quãng đường 1000–30000 m',
    });
  });

  it('8004 → mở E2', () => {
    expect(suggestionErrorAction(err(8004))).toEqual({ kind: 'openHealth' });
  });

  it('8005 → xóa requestId, về E1', () => {
    expect(suggestionErrorAction(err(8005, 'Không tìm thấy lần gợi ý'))).toEqual({
      kind: 'expired',
      message: 'Không tìm thấy lần gợi ý',
    });
  });

  it('8008 → thử lại, "Hệ thống đang bận"', () => {
    expect(suggestionErrorAction(err(8008))).toEqual({ kind: 'retry', message: 'Hệ thống đang bận', offline: false });
  });

  it('mất mạng / timeout → thử lại (offline)', () => {
    expect(suggestionErrorAction(err('NETWORK'))).toMatchObject({ kind: 'retry', offline: true });
    expect(suggestionErrorAction(err('TIMEOUT'))).toMatchObject({ kind: 'retry', offline: true });
  });

  it('E4: 8006 → tuyến không còn', () => {
    expect(routeDetailError(err(8006))).toEqual({ notFound: true, message: 'Tuyến không còn tồn tại' });
    expect(routeDetailError(err(1999, 'Lỗi'))).toMatchObject({ notFound: false });
  });
});

describe('translateScoreBreakdown', () => {
  const label = (k: string) =>
    ({
      distanceMatch: 'Sát quãng đường',
      fewTurns: 'Ít rẽ',
      fewIntersections: 'Ít giao lộ',
      fewMajorRoads: 'Ít đường lớn',
      dedicatedPaths: 'Đường đi bộ',
      greenBlue: 'Gần cây xanh, mặt nước',
      roundShape: 'Vòng tròn, gọn',
    })[k] ?? k;

  it('đủ 7 nhãn, sắp theo weight giảm dần, bỏ key lạ', () => {
    const bars = translateScoreBreakdown(
      {
        fewTurns: { score: 0.61, weight: 0.1 },
        distanceMatch: { score: 0.92, weight: 0.3 },
        fewIntersections: { score: 0.55, weight: 0.1 },
        fewMajorRoads: { score: 0.84, weight: 0.2 },
        dedicatedPaths: { score: 0.78, weight: 0.15 },
        roundShape: { score: 0.4, weight: 0.05 },
        greenBlue: { score: 0.66, weight: 0.1 },
        scenicView: { score: 1, weight: 0.9 },
      },
      label,
    );
    expect(bars.map((b) => b.label)).toEqual([
      'Sát quãng đường',
      'Ít đường lớn',
      'Đường đi bộ',
      'Ít rẽ',
      'Ít giao lộ',
      'Gần cây xanh, mặt nước',
      'Vòng tròn, gọn',
    ]);
    expect(bars[0]?.score).toBe(0.92);
  });

  it('rỗng / null → [], score ngoài 0–1 bị kẹp', () => {
    expect(translateScoreBreakdown({}, label)).toEqual([]);
    expect(translateScoreBreakdown(null, label)).toEqual([]);
    expect(translateScoreBreakdown({ fewTurns: { score: 1.4, weight: 1 } }, label)[0]?.score).toBe(1);
  });
});

describe('weatherSummary', () => {
  it('UNAVAILABLE → ẩn', () => {
    expect(weatherSummary({ source: 'UNAVAILABLE' })).toBeNull();
    expect(weatherSummary(null)).toBeNull();
  });

  it('nhiệt độ, AQI ≥ 4 tô cam, mưa, trời tối', () => {
    expect(
      weatherSummary({
        source: 'OPENWEATHER',
        temperatureC: 24.4,
        description: 'trời quang',
        aqi: 4,
        rain1hMm: 1.25,
        isDark: true,
      }),
    ).toEqual({ temperature: '24°C', description: 'trời quang', aqi: 4, aqiWarn: true, rain: '1,3', isDark: true });
    expect(weatherSummary({ source: 'CACHE', aqi: 2, rain1hMm: 0 })).toMatchObject({ aqiWarn: false, rain: null });
  });
});
