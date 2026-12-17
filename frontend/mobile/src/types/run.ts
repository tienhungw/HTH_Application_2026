import type { components } from '@/types/api/running';

/**
 * Kiểu dữ liệu buổi chạy dùng chung (stores/liveRun, features/run).
 * REST: DTO sinh từ Swagger (src/types/api/running.ts). Realtime: RunEvent chỉ đi qua STOMP nên Swagger không sinh;
 * viết tay theo running-service Dto/Realtime/RunEvent.java và nơi dựng `data` (RunSafetyServiceImpl,
 * RunSessionServiceImpl, RunTelemetryServiceImpl, RunIntegrityMonitor).
 */
type S = components['schemas'];

export type RunSession = S['RunSessionResponse'];
export type LiveRunUpdate = S['LiveRunUpdate'];
export type RunSummary = S['RunSummaryResponse'];
export type RunStatus = NonNullable<LiveRunUpdate['status']>;
export type AlertPhase = NonNullable<LiveRunUpdate['alertPhase']>;
export type IntegrityStatus = NonNullable<LiveRunUpdate['integrityStatus']>;

export type RunEventType =
  | 'STATUS_CHANGED'
  | 'RUN_FINISHED'
  | 'DEVICE_DISCONNECTED'
  | 'DEVICE_RECONNECTED'
  | 'HEART_RATE_ALERT_STARTED'
  | 'HEART_RATE_ALERT_ENDED'
  | 'SOS_SENT'
  | 'INTEGRITY_WARNING';

export type AlertOutcome = 'ACKNOWLEDGED' | 'MISSED' | 'RUN_ENDED';

/** HEART_RATE_ALERT_STARTED (RunSafetyServiceImpl.raise). deadline là Instant ISO UTC. */
export type HeartRateAlertStartedData = {
  alertId: string;
  heartRate: number;
  threshold: number;
  attempt: number;
  maxAttempts: number;
  vibrateSeconds: number;
  deadline: string;
};

/** HEART_RATE_ALERT_ENDED: ACKNOWLEDGED có mutedUntil; MISSED có maxAttempts, cooldownUntil (khi chưa tới SOS). */
export type HeartRateAlertEndedData = {
  alertId: string;
  outcome: AlertOutcome;
  misses?: number;
  maxAttempts?: number;
  mutedUntil?: string;
  cooldownUntil?: string;
};

/** SOS_SENT: source = AUTO_HEART_RATE khi bỏ lỡ đủ số lần cảnh báo. */
export type SosSentData = { sosId: string; source?: string; locationSource?: string; mapsUrl?: string | null };

/** INTEGRITY_WARNING (RunIntegrityMonitor.warn): message đã dịch theo ngôn ngữ người dùng. */
export type IntegrityWarningData = {
  reason: string;
  speedKmh?: number;
  heartRate?: number | null;
  at?: string;
  message: string;
};

export type DeviceLinkData = { deviceConnected: boolean };

/** RUN_FINISHED: data là RunSummaryResponse (RunSessionServiceImpl.finish → RunMapper.toSummary). */
export type RunEvent = {
  type: RunEventType | string;
  runId?: string;
  status?: RunStatus;
  data?: Record<string, unknown>;
  occurredAt?: string;
};
