import { ago, dayLabel, dec, duration, km, lastMonths, monthKey, monthLabel, num, share, vnDate } from './format';
import { axisLabel, labelEvery, niceScale } from './chartScale';
import { projectTrack } from './geo';

describe('định dạng vi-VN', () => {
  it('số, km, tỉ lệ', () => {
    expect(num(1234567)).toBe('1.234.567');
    expect(num(null)).toBe('—');
    expect(dec(4.345, 2)).toBe('4,35');
    expect(km(1141377.7, 0)).toBe('1.141 km');
    expect(share(1, 4)).toBe('25,0%');
    expect(share(1, 0)).toBe('—');
  });

  it('ngày tháng và thời lượng', () => {
    expect(monthLabel('2026-11')).toBe('T11/26');
    expect(dayLabel('2026-12-05')).toBe('5/12');
    expect(vnDate('2026-12-05')).toBe('05/12/2026');
    expect(duration(810)).toBe('13 phút 30 giây');
    expect(duration(3720)).toBe('1 giờ 2 phút');
    const now = Date.parse('2026-12-03T10:00:00Z');
    expect(ago('2026-12-03T09:58:00Z', now)).toBe('2 phút trước');
    expect(ago('2026-12-01T10:00:00Z', now)).toBe('2 ngày trước');
  });
});

describe('thang biểu đồ', () => {
  it('đỉnh tròn, vạch đều từ 0', () => {
    expect(niceScale(9)).toEqual({ top: 10, ticks: [0, 2.5, 5, 7.5, 10] });
    expect(niceScale(32.7).top).toBe(40);
    expect(niceScale(0)).toEqual({ top: 1, ticks: [0, 1] });
  });
  it('nhãn trục rút gọn từ 10.000', () => {
    expect(axisLabel(5000)).toBe('5.000');
    expect(axisLabel(20000)).not.toBe('20.000');
  });
  it('thưa nhãn trục x để không chồng chữ', () => {
    expect(labelEvery(30, 460)).toBe(3);
    expect(labelEvery(5, 460)).toBe(1);
  });
});

describe('chiếu đường chạy', () => {
  it('vừa khung, giữ tỉ lệ, trục y hướng lên', () => {
    const p = projectTrack([[[105.70, 20.93], [105.71, 20.94]]], 460, 260);
    const [x0, y0] = p.point([105.70, 20.93]);
    const [x1, y1] = p.point([105.71, 20.94]);
    expect(x1).toBeGreaterThan(x0);
    expect(y1).toBeLessThan(y0);
    for (const v of [x0, x1]) expect(v).toBeGreaterThanOrEqual(14 - 1e-6);
    expect(p.path([[105.70, 20.93], [105.71, 20.94]])).toMatch(/^M[\d.]+,[\d.]+L/);
  });
  it('không đủ điểm → null', () => {
    expect(projectTrack([[[105.7, 20.9]]], 460, 260)).toBeNull();
  });
});

describe('monthKey / lastMonths', () => {
  it('tính tháng theo giờ Việt Nam', () => {
    // 17:30 UTC ngày 31/12 là 00:30 ngày 1/1 ở Việt Nam
    expect(monthKey('2026-12-31T17:30:00Z')).toBe('2027-01');
  });
  it('12 tháng gần nhất, cũ trước', () => {
    const months = lastMonths(3, new Date('2026-02-10T05:00:00Z'));
    expect(months).toEqual(['2025-12', '2026-01', '2026-02']);
  });
});
