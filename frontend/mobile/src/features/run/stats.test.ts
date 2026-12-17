import { alertBands, downsampleSamples, groupRunsByMonth, historyRangeUtc, shiftPeriod, splitInsights } from './stats';
import type { RunSummary } from './types';

const run = (
  id: string,
  startedAt: string,
  distanceMeters: number,
  status: RunSummary['status'] = 'FINISHED',
): RunSummary => ({
  id,
  startedAt,
  distanceMeters,
  status,
});

describe('lịch sử theo tháng (giờ VN)', () => {
  it('nhóm theo tháng, tổng km từ các dòng đã tải, bỏ buổi đã hủy', () => {
    const groups = groupRunsByMonth([
      run('a', '2026-12-01T00:30:00Z', 5000), // 07:30 01/12 VN
      run('b', '2026-11-30T18:00:00Z', 3000), // 01:00 01/12 VN → tháng 12
      run('c', '2026-11-30T16:00:00Z', 4200), // 23:00 30/11 VN → tháng 11
      run('d', '2026-11-20T00:00:00Z', 1000, 'DISCARDED'),
      run('e', '2026-10-05T00:00:00Z', 10000),
    ]);
    expect(groups.map((g) => [g.key, g.totalMeters, g.data.map((r) => r.id)])).toEqual([
      ['2026-12', 8000, ['a', 'b']],
      ['2026-11', 4200, ['c']],
      ['2026-10', 10000, ['e']],
    ]);
  });

  it('from / to theo ngày giờ VN → Instant UTC', () => {
    expect(historyRangeUtc('2026-11-01', '2026-11-30')).toEqual({
      from: '2026-10-31T17:00:00.000Z',
      to: '2026-11-30T17:00:00.000Z',
    });
    expect(historyRangeUtc()).toEqual({});
  });
});

describe('PeriodSwitcher: kỳ trước / sau', () => {
  const TODAY = '2026-11-23'; // Thứ Hai

  it('WEEK: lùi / tiến 7 ngày, tính từ Thứ Hai', () => {
    expect(shiftPeriod('WEEK', '2026-11-19', -1, TODAY)).toBe('2026-11-09');
    expect(shiftPeriod('WEEK', '2026-11-12', 1, TODAY)).toBe('2026-11-16');
  });

  it('MONTH: tháng trước / sau', () => {
    expect(shiftPeriod('MONTH', '2026-11-23', -1, TODAY)).toBe('2026-10-01');
    expect(shiftPeriod('MONTH', '2026-01-15', -1, TODAY)).toBe('2025-12-01');
    expect(shiftPeriod('MONTH', '2026-10-15', 1, TODAY)).toBe('2026-11-01');
  });

  it('YEAR: năm trước / sau', () => {
    expect(shiftPeriod('YEAR', '2026-11-23', -1, TODAY)).toBe('2025-01-01');
    expect(shiftPeriod('YEAR', '2025-06-01', 1, TODAY)).toBe('2026-01-01');
  });

  it('không sang tương lai', () => {
    expect(shiftPeriod('WEEK', TODAY, 1, TODAY)).toBeNull();
    expect(shiftPeriod('MONTH', TODAY, 1, TODAY)).toBeNull();
    expect(shiftPeriod('YEAR', TODAY, 1, TODAY)).toBeNull();
  });

  it('ALL không có mũi tên', () => {
    expect(shiftPeriod('ALL', TODAY, -1, TODAY)).toBeNull();
    expect(shiftPeriod('ALL', TODAY, 1, TODAY)).toBeNull();
  });
});

describe('SplitsTable: km nhanh / chậm nhất', () => {
  it('đánh dấu km nhanh nhất, chậm nhất; km cuối lẻ không tính', () => {
    const r = splitInsights(
      [
        { kmIndex: 1, durationSeconds: 382 },
        { kmIndex: 2, durationSeconds: 374 },
        { kmIndex: 3, durationSeconds: 358 },
        { kmIndex: 4, durationSeconds: 390 },
        { kmIndex: 5, durationSeconds: 40 }, // km lẻ 0,12 km
      ],
      4120,
    );
    expect(r.fastest).toBe(3);
    expect(r.slowest).toBe(4);
    expect(r.partialIndex).toBe(5);
    expect(r.partialMeters).toBe(120);
  });

  it('chẵn km thì không có km lẻ; dưới 2 km đủ thì không đánh dấu', () => {
    expect(
      splitInsights(
        [
          { kmIndex: 1, durationSeconds: 400 },
          { kmIndex: 2, durationSeconds: 380 },
        ],
        2000,
      ),
    ).toMatchObject({
      partialIndex: null,
      fastest: 2,
      slowest: 1,
    });
    expect(splitInsights([{ kmIndex: 1, durationSeconds: 400 }], 1000)).toMatchObject({ fastest: null, slowest: null });
  });
});

describe('HeartRateChart: giảm mẫu, dải cảnh báo', () => {
  const samples = Array.from({ length: 600 }, (_, i) => ({ t: i * 3, bpm: 140 + (i % 40) }));

  it('giảm mẫu còn ≤ 300 điểm', () => {
    const out = downsampleSamples(samples);
    expect(out.length).toBeLessThanOrEqual(300);
    expect(out.length).toBeGreaterThan(250);
    expect(downsampleSamples(samples.slice(0, 50))).toHaveLength(50);
  });

  it('dải cảnh báo bắt đầu tại startedAt, kết thúc khi nhịp tim xuống dưới ngưỡng', () => {
    const series = [
      { t: 0, bpm: 150 },
      { t: 60, bpm: 178 },
      { t: 70, bpm: 182 },
      { t: 80, bpm: 176 },
      { t: 90, bpm: 168 },
      { t: 120, bpm: 160 },
    ];
    const bands = alertBands([{ startedAt: '2026-11-23T06:01:05Z' }], '2026-11-23T06:00:00Z', series, 175);
    expect(bands).toEqual([{ start: 65, end: 90 }]);
    expect(alertBands([{ startedAt: '2026-11-23T06:01:05Z' }], null, series, 175)).toEqual([]);
  });
});
