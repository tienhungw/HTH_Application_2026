import {
  formatDate,
  formatDistance,
  formatDistanceValue,
  formatDuration,
  formatNumber,
  formatPace,
  formatTime,
} from './format';
import { setDayjsLocale } from '@/lib/dayjs';

afterEach(() => setDayjsLocale('vi'));

describe('formatDistance', () => {
  it('mét → km, dấu phẩy thập phân', () => {
    expect(formatDistance(5120)).toBe('5,12 km');
    expect(formatDistance(5126)).toBe('5,13 km');
    expect(formatDistance(999)).toBe('1,00 km');
    expect(formatDistance(42195)).toBe('42,20 km');
  });

  it('số 0, null, không hợp lệ', () => {
    expect(formatDistance(0)).toBe('0,00 km');
    expect(formatDistance(null)).toBe('--');
    expect(formatDistance(undefined)).toBe('--');
    expect(formatDistance(Number.NaN)).toBe('--');
  });

  it('bản không đơn vị, số chữ số tùy chọn', () => {
    expect(formatDistanceValue(5120)).toBe('5,12');
    expect(formatDistanceValue(128500, 1)).toBe('128,5');
    expect(formatDistanceValue(1234567, 1)).toBe('1.234,6');
    expect(formatDistanceValue(null)).toBe('--');
  });
});

describe('formatPace', () => {
  it('giây/km → 6\'11"', () => {
    expect(formatPace(371)).toBe('6:11');
    expect(formatPace(300)).toBe('5:00');
    expect(formatPace(65.4)).toBe('1:05');
    expect(formatPace(359.6)).toBe('6:00'); // làm tròn giây không ra 5:60
  });

  it('null, 0 → --', () => {
    expect(formatPace(null)).toBe('--');
    expect(formatPace(undefined)).toBe('--');
    expect(formatPace(0)).toBe('--');
  });
});

describe('formatDuration', () => {
  it('dưới 1 giờ → mm:ss', () => {
    expect(formatDuration(1902)).toBe('31:42');
    expect(formatDuration(65)).toBe('01:05');
    expect(formatDuration(0)).toBe('00:00');
    expect(formatDuration(59.9)).toBe('00:59');
  });

  it('từ 1 giờ → h:mm:ss', () => {
    expect(formatDuration(3910)).toBe('1:05:10');
    expect(formatDuration(3600)).toBe('1:00:00');
    expect(formatDuration(36000 + 61)).toBe('10:01:01');
  });

  it('null, âm → --', () => {
    expect(formatDuration(null)).toBe('--');
    expect(formatDuration(-5)).toBe('--');
  });
});

describe('formatNumber', () => {
  it('dấu chấm phân cách nghìn, dấu phẩy thập phân', () => {
    expect(formatNumber(8420)).toBe('8.420');
    expect(formatNumber(1234567)).toBe('1.234.567');
    expect(formatNumber(0)).toBe('0');
    expect(formatNumber(12.345, 1)).toBe('12,3');
    expect(formatNumber(-1500)).toBe('-1.500');
    expect(formatNumber(-0.001, 1)).toBe('0,0');
    expect(formatNumber(null)).toBe('--');
  });

  it('uses English separators when English is selected', () => {
    setDayjsLocale('en');
    expect(formatNumber(1234567.5, 1)).toBe('1,234,567.5');
  });
});

describe('formatDate / formatTime theo giờ Việt Nam', () => {
  it('UTC → Asia/Ho_Chi_Minh (+7), qua ngày', () => {
    expect(formatDate('2026-11-22T18:30:00Z')).toBe('23/11/2026');
    expect(formatTime('2026-11-22T18:30:00Z')).toBe('01:30');
    expect(formatDate('2026-01-05T03:04:00Z')).toBe('05/01/2026');
    expect(formatTime('2026-01-05T03:04:00Z')).toBe('10:04');
  });

  it('uses English date order when English is selected', () => {
    setDayjsLocale('en');
    expect(formatDate('2026-11-22T18:30:00Z')).toBe('11/23/2026');
  });

  it('rỗng, sai định dạng → --', () => {
    expect(formatDate(null)).toBe('--');
    expect(formatTime(undefined)).toBe('--');
    expect(formatDate('không phải ngày')).toBe('--');
  });
});
