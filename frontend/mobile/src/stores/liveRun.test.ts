import type { LiveRunUpdate, RunSession } from '@/types/run';
import { MAX_TRACK_POINTS, appendPoint, downsampleTrack, useLiveRun } from './liveRun';

const NOW = Date.parse('2026-11-23T06:00:00.000Z');
const live = (patch: Partial<LiveRunUpdate> = {}): LiveRunUpdate => ({
  runId: 'run-1',
  status: 'RUNNING',
  distanceMeters: 1200,
  activeDurationSeconds: 420,
  calories: 80,
  heartRate: 150,
  heartRateThreshold: 175,
  deviceConnected: true,
  alertPhase: 'MONITORING',
  serverTime: '2026-11-23T06:00:02.000Z',
  ...patch,
});

const session = (patch: Partial<RunSession> = {}): RunSession => ({
  id: 'run-1',
  status: 'RUNNING',
  routeId: 'route-1',
  routeGeometry: {
    type: 'LineString',
    coordinates: [
      [105.7, 20.9],
      [105.71, 20.91],
    ],
  } as unknown as RunSession['routeGeometry'], // Swagger sinh Map<String, Object> thành kiểu lỏng
  track: [
    { lat: 20.9, lng: 105.7 },
    { lat: 20.9005, lng: 105.7005 },
  ],
  live: live(),
  ...patch,
});

beforeEach(() => useLiveRun.getState().reset());

describe('hydrate', () => {
  it('nạp buổi chạy, vệt, số liệu, lệch giờ server', () => {
    useLiveRun.getState().hydrate(session(), NOW);
    const s = useLiveRun.getState();
    expect(s.runId).toBe('run-1');
    expect(s.status).toBe('RUNNING');
    expect(s.track).toHaveLength(2);
    expect(s.live?.heartRate).toBe(150);
    expect(s.clockOffsetMs).toBe(2000);
    expect(s.activeAlert).toBeNull();
  });

  it('mở lại app giữa lúc cảnh báo: alertPhase ALERTING + heartRateAlert → hiện lại cảnh báo', () => {
    useLiveRun.getState().hydrate(
      session({
        live: live({
          alertPhase: 'ALERTING',
          heartRate: 182,
          heartRateAlert: { alertId: 'a1', attempt: 2, deadline: '2026-11-23T06:00:10.000Z' },
        }),
      }),
      NOW,
    );
    expect(useLiveRun.getState().activeAlert).toMatchObject({
      alertId: 'a1',
      attempt: 2,
      heartRate: 182,
      threshold: 175,
    });
  });

  it('alertPhase SOS_SENT → banner SOS', () => {
    useLiveRun.getState().hydrate(session({ live: live({ alertPhase: 'SOS_SENT' }) }), NOW);
    expect(useLiveRun.getState().sos).toEqual({ sosId: null, auto: true });
  });
});

describe('applyLive', () => {
  it('nối điểm mới; bỏ điểm trùng và điểm cách < 2 m', () => {
    useLiveRun.getState().hydrate(session({ track: [] }), NOW);
    const { applyLive } = useLiveRun.getState();
    applyLive(live({ latitude: 20.9, longitude: 105.7 }), NOW);
    applyLive(live({ latitude: 20.9, longitude: 105.7 }), NOW); // trùng
    applyLive(live({ latitude: 20.900001, longitude: 105.700001 }), NOW); // ~0,15 m
    applyLive(live({ latitude: 20.9001, longitude: 105.7 }), NOW); // ~11 m
    expect(useLiveRun.getState().track).toEqual([
      { lat: 20.9, lng: 105.7 },
      { lat: 20.9001, lng: 105.7 },
    ]);
  });

  it('không có toạ độ thì chỉ cập nhật số liệu', () => {
    useLiveRun.getState().hydrate(session(), NOW);
    useLiveRun.getState().applyLive(live({ distanceMeters: 1500, latitude: undefined, longitude: undefined }), NOW);
    expect(useLiveRun.getState().live?.distanceMeters).toBe(1500);
    expect(useLiveRun.getState().track).toHaveLength(2);
  });

  it('bỏ bản tin của buổi khác', () => {
    useLiveRun.getState().hydrate(session(), NOW);
    useLiveRun.getState().applyLive(live({ runId: 'run-old', distanceMeters: 1 }), NOW);
    expect(useLiveRun.getState().live?.distanceMeters).toBe(1200);
  });

  it('vượt 5.000 điểm thì giảm mẫu nửa đầu', () => {
    const many = Array.from({ length: MAX_TRACK_POINTS }, (_, i) => ({ lat: 20.9 + i * 0.0001, lng: 105.7 }));
    const next = appendPoint(many, { lat: 21.5, lng: 105.7 });
    expect(next.length).toBeLessThanOrEqual(MAX_TRACK_POINTS);
    expect(next[next.length - 1]).toEqual({ lat: 21.5, lng: 105.7 });
    // nửa sau giữ nguyên chi tiết
    expect(next.slice(-100)).toEqual([...many.slice(-99), { lat: 21.5, lng: 105.7 }]);
    expect(downsampleTrack(many.slice(0, 10), 10)).toHaveLength(10);
  });
});

describe('applyEvent', () => {
  beforeEach(() => useLiveRun.getState().hydrate(session(), NOW));
  const apply = (type: string, data: Record<string, unknown> = {}, status?: 'RUNNING' | 'PAUSED' | 'DISCARDED') =>
    useLiveRun.getState().applyEvent({ type, runId: 'run-1', status, data, occurredAt: '2026-11-23T06:00:05Z' }, NOW);

  it('HEART_RATE_ALERT_STARTED → cảnh báo đầy đủ', () => {
    expect(
      apply('HEART_RATE_ALERT_STARTED', {
        alertId: 'a1',
        heartRate: 182,
        threshold: 175,
        attempt: 2,
        maxAttempts: 5,
        vibrateSeconds: 10,
        deadline: '2026-11-23T06:00:15Z',
      }),
    ).toBe(true);
    expect(useLiveRun.getState().activeAlert).toEqual({
      alertId: 'a1',
      heartRate: 182,
      threshold: 175,
      attempt: 2,
      maxAttempts: 5,
      vibrateSeconds: 10,
      deadline: '2026-11-23T06:00:15Z',
    });
  });

  it('HEART_RATE_ALERT_ENDED → đóng cảnh báo, ghi kết quả', () => {
    apply('HEART_RATE_ALERT_STARTED', { alertId: 'a1', attempt: 1, maxAttempts: 5, deadline: '2026-11-23T06:00:15Z' });
    apply('HEART_RATE_ALERT_ENDED', { alertId: 'a1', outcome: 'ACKNOWLEDGED', mutedUntil: '2026-11-23T06:02:00Z' });
    const s = useLiveRun.getState();
    expect(s.activeAlert).toBeNull();
    expect(s.lastAlertEnded).toEqual({ alertId: 'a1', outcome: 'ACKNOWLEDGED', mutedUntil: '2026-11-23T06:02:00Z' });
    expect(s.maxAttempts).toBe(5);
  });

  it('SOS_SENT → banner (tự động khi source AUTO_HEART_RATE)', () => {
    apply('SOS_SENT', { sosId: 's1', source: 'AUTO_HEART_RATE' });
    expect(useLiveRun.getState().sos).toEqual({ sosId: 's1', auto: true });
  });

  it('INTEGRITY_WARNING → banner với message server', () => {
    apply('INTEGRITY_WARNING', { reason: 'UNREALISTIC_PACE', message: 'Tốc độ vừa rồi cao bất thường' });
    expect(useLiveRun.getState().integrity).toEqual({ message: 'Tốc độ vừa rồi cao bất thường', at: NOW });
  });

  it('DEVICE_DISCONNECTED / DEVICE_RECONNECTED → deviceConnected', () => {
    apply('DEVICE_DISCONNECTED', { deviceConnected: false });
    expect(useLiveRun.getState().live?.deviceConnected).toBe(false);
    apply('DEVICE_RECONNECTED', { deviceConnected: true });
    expect(useLiveRun.getState().live?.deviceConnected).toBe(true);
  });

  it('STATUS_CHANGED → trạng thái', () => {
    apply('STATUS_CHANGED', {}, 'PAUSED');
    expect(useLiveRun.getState().status).toBe('PAUSED');
    expect(useLiveRun.getState().live?.status).toBe('PAUSED');
  });

  it('RUN_FINISHED → lưu tóm tắt (data = RunSummaryResponse)', () => {
    apply('RUN_FINISHED', { id: 'run-1', counted: true, distanceMeters: 5120, finishReason: 'AUTO_ARRIVED' });
    const s = useLiveRun.getState();
    expect(s.status).toBe('FINISHED');
    expect(s.summary).toMatchObject({ id: 'run-1', counted: true, finishReason: 'AUTO_ARRIVED' });
  });

  it('sự kiện lạ bị bỏ qua', () => {
    const before = useLiveRun.getState();
    expect(apply('SOMETHING_NEW', { x: 1 })).toBe(false);
    expect(useLiveRun.getState().live).toBe(before.live);
    expect(useLiveRun.getState().status).toBe(before.status);
  });
});
