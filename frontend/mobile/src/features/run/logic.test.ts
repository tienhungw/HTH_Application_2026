import '@/lib/i18n';
import { ApiError } from '@/lib/errors';
import {
  completionPercent,
  displayedDuration,
  finishHint,
  heartRateView,
  secondsUntil,
  startRunErrorAction,
} from './logic';

describe('heartRateView (màu theo % ngưỡng 200)', () => {
  it.each([
    [168, 'success'], // 84%
    [170, 'orange'], // 85%
    [198, 'orange'], // 99%
    [200, 'danger'], // 100%
    [230, 'danger'],
  ])('%i bpm → %s', (hr, tone) => {
    expect(heartRateView(hr, 200).tone).toBe(tone);
  });

  it('không có ngưỡng → ink', () => {
    expect(heartRateView(150, null)).toEqual({ text: '150', tone: 'ink' });
  });

  it('heartRate null → "--"', () => {
    expect(heartRateView(null, 175)).toEqual({ text: '--', tone: 'ink' });
  });
});

describe('secondsUntil (đếm ngược có bù lệch giờ server)', () => {
  const now = Date.parse('2026-11-23T06:00:00.000Z');

  it('máy chạy chậm 3 giây so với server', () => {
    // giờ server = giờ máy + 3 giây; deadline còn 10 giây theo server
    expect(secondsUntil('2026-11-23T06:00:13.000Z', now, 3000)).toBe(10);
  });

  it('máy chạy nhanh 2 giây', () => {
    expect(secondsUntil('2026-11-23T06:00:08.000Z', now, -2000)).toBe(10);
  });

  it('quá hạn → 0; deadline sai → 0', () => {
    expect(secondsUntil('2026-11-23T05:59:00.000Z', now, 0)).toBe(0);
    expect(secondsUntil('sai', now, 0)).toBe(0);
  });
});

describe('displayedDuration', () => {
  const serverTime = '2026-11-23T06:00:00.000Z';
  const at = Date.parse(serverTime);

  it('RUNNING: tự tăng theo thời gian trôi kể từ serverTime', () => {
    expect(displayedDuration({ activeDurationSeconds: 100, serverTime, status: 'RUNNING' }, at + 3500, 0)).toBe(103);
  });

  it('PAUSED: đứng yên', () => {
    expect(displayedDuration({ activeDurationSeconds: 100, serverTime, status: 'PAUSED' }, at + 60_000, 0)).toBe(100);
  });

  it('bù lệch giờ server', () => {
    expect(displayedDuration({ activeDurationSeconds: 100, serverTime, status: 'RUNNING' }, at, 5000)).toBe(105);
  });
});

describe('startRunErrorAction (bảng lỗi E4)', () => {
  const err = (code: number | 'NETWORK', message = 'server') =>
    new ApiError({ httpStatus: typeof code === 'number' ? 409 : 0, code, message });

  it('7003 → mở E5', () => expect(startRunErrorAction(err(7003))).toEqual({ kind: 'openLive' }));
  it('7005 → chưa kết nối thiết bị (sang D1)', () =>
    expect(startRunErrorAction(err(7005))).toEqual({ kind: 'device', message: 'Chưa kết nối thiết bị' }));
  it('7006 → thiết bị mất kết nối (sang D1)', () =>
    expect(startRunErrorAction(err(7006))).toEqual({ kind: 'device', message: 'Thiết bị mất kết nối' }));
  it('7007 → mở E2', () => expect(startRunErrorAction(err(7007))).toEqual({ kind: 'openHealth' }));
  it('7008 → tuyến không còn, sinh lại', () =>
    expect(startRunErrorAction(err(7008))).toEqual({ kind: 'routeGone', message: 'Tuyến không còn' }));
  it('7009 → hệ thống bận, thử lại', () =>
    expect(startRunErrorAction(err(7009))).toEqual({ kind: 'retry', message: 'Hệ thống đang bận' }));
  it('7014 → thiết bị đang được tài khoản khác dùng', () =>
    expect(startRunErrorAction(err(7014))).toEqual({
      kind: 'message',
      message: 'Thiết bị đang được tài khoản khác sử dụng, thử lại sau',
    }));
  it('khác → message server', () =>
    expect(startRunErrorAction(err(1003, 'Không có quyền'))).toEqual({ kind: 'message', message: 'Không có quyền' }));
});

describe('completionPercent', () => {
  it('0–1 → %, làm tròn, kẹp', () => {
    expect(completionPercent(0.987)).toBe(99);
    expect(completionPercent(1.2)).toBe(100);
    expect(completionPercent(null)).toBeNull();
  });
});

describe('finishHint (tuyến vòng: điểm xuất phát cũng là đích)', () => {
  it.each([
    ['vừa xuất phát, đứng ngay ở đích', 0, 5, 'remaining'],
    ['giữa đường, tuyến đi ngang gần đích', 0.5, 60, 'remaining'],
    ['89%, gần đích', 0.89, 150, 'remaining'],
    ['90%, gần đích', 0.9, 199, 'near'],
    ['95%, còn cách 200 m', 0.95, 200, 'remaining'],
    ['đủ quãng đường, gần đích', 1, 30, 'near'],
    ['đủ quãng đường, còn xa đích', 1, 800, 'toFinish'],
    ['chưa có vị trí', 1, null, 'remaining'],
  ])('%s → %s', (_name, progress, distanceToFinishMeters, kind) => {
    expect(finishHint({ progress, distanceToFinishMeters, remainingMeters: 0 }).kind).toBe(kind);
  });
});
