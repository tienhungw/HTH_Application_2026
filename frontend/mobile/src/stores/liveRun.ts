import { create } from 'zustand';
import type { StompState } from '@/lib/stomp';
import type {
  DeviceLinkData,
  HeartRateAlertEndedData,
  HeartRateAlertStartedData,
  IntegrityWarningData,
  LiveRunUpdate,
  RunEvent,
  RunSession,
  RunStatus,
  RunSummary,
  SosSentData,
} from '@/types/run';

/**
 * Buổi chạy đang diễn ra (E5). Nguồn dữ liệu: GET /runs/current (hydrate) và STOMP /user/queue/run-live (applyLive),
 * /user/queue/run-events (applyEvent). Vệt chạy lấy từ toạ độ THIẾT BỊ qua server, không dùng GPS điện thoại.
 * Các màn dùng selector (useLiveRun((s) => s.live?.heartRate)) để không vẽ lại cả màn mỗi bản tin.
 */
export type TrackPoint = { lat: number; lng: number };

export type ActiveAlert = {
  alertId: string;
  heartRate: number | null;
  threshold: number | null;
  attempt: number;
  maxAttempts: number | null;
  vibrateSeconds: number;
  /** ISO UTC theo giờ server. */
  deadline: string;
};

export type SosBanner = { sosId: string | null; auto: boolean };
export type IntegrityBanner = { message: string; at: number };
export type AlertEnded = { alertId: string; outcome: HeartRateAlertEndedData['outcome']; mutedUntil: string | null };

export const MAX_TRACK_POINTS = 5000;
export const MIN_TRACK_STEP_M = 2;
const DEFAULT_VIBRATE_SECONDS = 10; // RunningServiceProperties.heartRate.alertWindow

type LiveRunState = {
  runId: string | null;
  session: RunSession | null;
  status: RunStatus | null;
  live: LiveRunUpdate | null;
  /** serverTime − giờ máy (ms) ở bản tin gần nhất: dùng cho đồng hồ và đếm ngược cảnh báo. */
  clockOffsetMs: number;
  track: TrackPoint[];
  activeAlert: ActiveAlert | null;
  lastAlertEnded: AlertEnded | null;
  /** Số lần tối đa đã biết (từ HEART_RATE_ALERT_STARTED); LiveRunUpdate không có trường này. */
  maxAttempts: number | null;
  sos: SosBanner | null;
  integrity: IntegrityBanner | null;
  connection: StompState | 'idle';
  summary: RunSummary | null;

  hydrate: (session: RunSession, now?: number) => void;
  applyLive: (update: LiveRunUpdate, now?: number) => void;
  /** true nếu sự kiện được xử lý; loại lạ → false (bỏ qua). */
  applyEvent: (event: RunEvent, now?: number) => boolean;
  setConnection: (state: StompState | 'idle') => void;
  setSummary: (summary: RunSummary) => void;
  showSos: (sos: SosBanner) => void;
  clearSos: () => void;
  clearIntegrity: () => void;
  closeAlert: (alertId: string) => void;
  reset: () => void;
};

const EARTH_R = 6_371_008.8;
const rad = (d: number) => (d * Math.PI) / 180;
function distanceM(a: TrackPoint, b: TrackPoint): number {
  const dLat = rad(b.lat - a.lat);
  const dLng = rad(b.lng - a.lng);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(dLng / 2) ** 2;
  return 2 * EARTH_R * Math.asin(Math.min(1, Math.sqrt(h)));
}

/** Vượt giới hạn: bỏ một nửa số điểm ở nửa đầu (giữ chi tiết đoạn gần đây). */
export function downsampleTrack(track: TrackPoint[], max = MAX_TRACK_POINTS): TrackPoint[] {
  let out = track;
  while (out.length > max) {
    const half = Math.floor(out.length / 2);
    out = [...out.slice(0, half).filter((_, i) => i % 2 === 0), ...out.slice(half)];
  }
  return out;
}

/** Nối điểm mới: bỏ điểm trùng hoặc cách điểm trước < 2 m. */
export function appendPoint(track: TrackPoint[], point: TrackPoint): TrackPoint[] {
  const last = track[track.length - 1];
  if (last && distanceM(last, point) < MIN_TRACK_STEP_M) {
    return track;
  }
  return downsampleTrack([...track, point]);
}

const offsetOf = (serverTime: string | undefined, now: number, fallback: number) => {
  const t = serverTime ? Date.parse(serverTime) : NaN;
  return Number.isFinite(t) ? t - now : fallback;
};

/** Cảnh báo đang mở theo bản tin live (mở lại app giữa lúc cảnh báo): alertPhase = ALERTING + heartRateAlert. */
function alertFromLive(
  live: LiveRunUpdate,
  current: ActiveAlert | null,
  maxAttempts: number | null,
): ActiveAlert | null {
  const info = live.heartRateAlert;
  if (live.alertPhase !== 'ALERTING' || !info?.alertId || !info.deadline) {
    return null;
  }
  if (current?.alertId === info.alertId) {
    return current;
  }
  return {
    alertId: info.alertId,
    heartRate: live.heartRate ?? null,
    threshold: live.heartRateThreshold ?? null,
    attempt: info.attempt ?? 1,
    maxAttempts,
    vibrateSeconds: DEFAULT_VIBRATE_SECONDS,
    deadline: info.deadline,
  };
}

const initial = {
  runId: null,
  session: null,
  status: null,
  live: null,
  clockOffsetMs: 0,
  track: [] as TrackPoint[],
  activeAlert: null,
  lastAlertEnded: null,
  maxAttempts: null,
  sos: null,
  integrity: null,
  connection: 'idle' as const,
  summary: null,
};

export const useLiveRun = create<LiveRunState>((set, get) => ({
  ...initial,

  hydrate: (session, now = Date.now()) => {
    const live = session.live ?? null;
    const s = get();
    const track = downsampleTrack(
      (session.track ?? []).flatMap((p) =>
        typeof p.lat === 'number' && typeof p.lng === 'number' ? [{ lat: p.lat, lng: p.lng }] : [],
      ),
    );
    set({
      runId: session.id ?? null,
      session,
      status: session.status ?? live?.status ?? null,
      live,
      clockOffsetMs: offsetOf(live?.serverTime, now, s.clockOffsetMs),
      track,
      activeAlert: live ? alertFromLive(live, s.activeAlert, s.maxAttempts) : null,
      sos: live?.alertPhase === 'SOS_SENT' ? (s.sos ?? { sosId: null, auto: true }) : s.sos,
      summary: null,
    });
  },

  applyLive: (update, now = Date.now()) => {
    const s = get();
    if (s.runId && update.runId && update.runId !== s.runId) {
      return; // bản tin của buổi khác (trễ)
    }
    const hasPoint = typeof update.latitude === 'number' && typeof update.longitude === 'number';
    set({
      runId: s.runId ?? update.runId ?? null,
      live: update,
      status: update.status ?? s.status,
      clockOffsetMs: offsetOf(update.serverTime, now, s.clockOffsetMs),
      track: hasPoint
        ? appendPoint(s.track, { lat: update.latitude as number, lng: update.longitude as number })
        : s.track,
      activeAlert: alertFromLive(update, s.activeAlert, s.maxAttempts),
      sos: update.alertPhase === 'SOS_SENT' ? (s.sos ?? { sosId: null, auto: true }) : s.sos,
    });
  },

  applyEvent: (event, now = Date.now()) => {
    const s = get();
    const data = (event.data ?? {}) as Record<string, unknown>;
    switch (event.type) {
      case 'HEART_RATE_ALERT_STARTED': {
        const d = data as unknown as HeartRateAlertStartedData;
        set({
          activeAlert: {
            alertId: d.alertId,
            heartRate: d.heartRate ?? null,
            threshold: d.threshold ?? null,
            attempt: d.attempt ?? 1,
            maxAttempts: d.maxAttempts ?? s.maxAttempts,
            vibrateSeconds: d.vibrateSeconds ?? DEFAULT_VIBRATE_SECONDS,
            deadline: d.deadline,
          },
          maxAttempts: d.maxAttempts ?? s.maxAttempts,
        });
        return true;
      }
      case 'HEART_RATE_ALERT_ENDED': {
        const d = data as unknown as HeartRateAlertEndedData;
        set({
          activeAlert: s.activeAlert && s.activeAlert.alertId !== d.alertId ? s.activeAlert : null,
          lastAlertEnded: { alertId: d.alertId, outcome: d.outcome, mutedUntil: d.mutedUntil ?? null },
          maxAttempts: d.maxAttempts ?? s.maxAttempts,
        });
        return true;
      }
      case 'SOS_SENT': {
        const d = data as unknown as SosSentData;
        set({ sos: { sosId: d.sosId ?? null, auto: d.source === 'AUTO_HEART_RATE' } });
        return true;
      }
      case 'INTEGRITY_WARNING': {
        const d = data as unknown as IntegrityWarningData;
        set({ integrity: { message: d.message ?? '', at: now } });
        return true;
      }
      case 'DEVICE_DISCONNECTED':
      case 'DEVICE_RECONNECTED': {
        const d = data as unknown as Partial<DeviceLinkData>;
        const connected = d.deviceConnected ?? event.type === 'DEVICE_RECONNECTED';
        set({ live: s.live ? { ...s.live, deviceConnected: connected } : { deviceConnected: connected } });
        return true;
      }
      case 'STATUS_CHANGED': {
        const status = event.status ?? s.status;
        set({ status, live: s.live ? { ...s.live, status: status ?? undefined } : s.live });
        return true;
      }
      case 'RUN_FINISHED': {
        set({ status: 'FINISHED', summary: data as RunSummary, activeAlert: null, runId: event.runId ?? s.runId });
        return true;
      }
      default:
        return false;
    }
  },

  setConnection: (connection) => set({ connection }),
  setSummary: (summary) => set({ summary, status: summary.status ?? 'FINISHED' }),
  showSos: (sos) => set({ sos }),
  clearSos: () => set({ sos: null }),
  clearIntegrity: () => set({ integrity: null }),
  closeAlert: (alertId) => set((s) => (s.activeAlert?.alertId === alertId ? { activeAlert: null } : {})),
  reset: () => set({ ...initial, track: [] }),
}));
