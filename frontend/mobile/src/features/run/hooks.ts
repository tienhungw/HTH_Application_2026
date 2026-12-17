import { useEffect, useRef } from 'react';
import { router } from 'expo-router';
import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { locateOnce } from '@/hooks/useCurrentLocation';
import { createStompConnection, type StompConnection, type StompState } from '@/lib/stomp';
import { useLiveRun } from '@/stores/liveRun';
import type { LiveRunUpdate, RunEvent } from '@/types/run';
import { runApi } from './api';
import { runEntryPath } from './logic';
import type { RunRatingRequest, RunSession } from './types';

export const runKeys = {
  all: ['run'] as const,
  current: ['run', 'current'] as const,
  detail: (runId: string, owner = 'me') => ['run', 'detail', runId, owner] as const,
  sosAlerts: ['run', 'sos-alerts'] as const,
  heartRate: (runId: string, owner = 'me') => ['run', 'heart-rate', runId, owner] as const,
  history: ['run', 'history'] as const,
  recent: (size: number, owner = 'me') => ['run', 'history', 'recent', size, owner] as const,
  statistics: (period: string, date: string, owner = 'me') => ['run', 'statistics', period, date, owner] as const,
};

export const HISTORY_PAGE_SIZE = 20;

export const RUN_LIVE_QUEUE = '/user/queue/run-live';
export const RUN_EVENTS_QUEUE = '/user/queue/run-events';
const SOS_LOCATION_TIMEOUT_MS = 5000;

// ---------- Đồng bộ REST ----------

/** GET /runs/current → hydrate store. Trả 'active' nếu có buổi, 'ended' nếu không còn (7002). */
export async function syncLiveRun(): Promise<'active' | 'ended'> {
  const session = await runApi.current();
  if (!session) {
    return 'ended';
  }
  useLiveRun.getState().hydrate(session);
  return 'active';
}

/** GET /runs/current (null = không có buổi). */
export function useCurrentRun(enabled = true) {
  return useQuery({ queryKey: runKeys.current, queryFn: runApi.current, enabled, staleTime: 0 });
}

/** Nút Chạy giữa thanh tab (và /run khi mở thẳng): có buổi → E5; 7002 hoặc lỗi mạng → E1. */
export async function openRunEntry(
  navigate: (path: ReturnType<typeof runEntryPath>) => void = (p) => router.push(p),
): Promise<string> {
  let active = false;
  try {
    const session = await runApi.current();
    if (session) {
      useLiveRun.getState().hydrate(session);
      active = true;
    }
  } catch {
    active = false;
  }
  const path = runEntryPath(active);
  navigate(path);
  return path;
}

/** Bấm thông báo đẩy HEALTH_ALERT (giai đoạn 6 gọi): có buổi đang chạy thì mở E5. */
export async function openLiveRunFromNotification(): Promise<boolean> {
  try {
    const session = await runApi.current();
    if (session) {
      useLiveRun.getState().hydrate(session);
      router.push('/run/live');
      return true;
    }
  } catch {
    // bỏ qua: không mở được thì thôi
  }
  return false;
}

// ---------- Lệnh ----------

/** POST /runs {routeId} → hydrate store. Màn gọi tự chuyển sang /run/live. */
export function useStartRun() {
  return useMutation({
    mutationFn: (routeId: string) => runApi.start(routeId),
    onSuccess: (session: RunSession) => useLiveRun.getState().hydrate(session),
  });
}

/** PATCH /runs/current: PAUSE / RESUME → hydrate; FINISH / DISCARD → RunSummaryResponse vào store. */
export function useRunAction() {
  return useMutation({
    mutationFn: async (action: 'PAUSE' | 'RESUME' | 'FINISH' | 'DISCARD') => {
      if (action === 'PAUSE' || action === 'RESUME') {
        const session = await runApi.pauseResume(action);
        useLiveRun.getState().hydrate(session);
        return { action, summary: null };
      }
      const summary = await runApi.finish(action);
      useLiveRun.getState().setSummary(summary);
      return { action, summary };
    },
  });
}

export function useAcknowledgeAlert() {
  return useMutation({ mutationFn: (alertId: string) => runApi.acknowledge(alertId) });
}

/**
 * SOS: lấy vị trí điện thoại (timeout 5 giây, không có cũng gửi) → POST /runs/sos. Server ưu tiên vị trí thiết bị khi
 * đang chạy; không chạy thì dùng vị trí điện thoại gửi kèm.
 * live = false: gửi ngoài màn đang chạy (SosQuickButton ở E1), không hiện banner SOS của buổi chạy.
 */
export function useSendSos({ live = true }: { live?: boolean } = {}) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (note?: string) => {
      const { position } = await locateOnce(SOS_LOCATION_TIMEOUT_MS).catch(() => ({ position: null }));
      return runApi.sos({
        ...(position ? { latitude: position.lat, longitude: position.lng } : {}),
        ...(note ? { note } : {}),
      });
    },
    onSuccess: (res) => {
      void client.invalidateQueries({ queryKey: runKeys.sosAlerts });
      if (live) {
        useLiveRun.getState().showSos({ sosId: res.sosId ?? null, auto: false });
      }
    },
  });
}

const SOS_POLL_MS = 2000;
const SOS_POLL_MAX = 15;

/**
 * GET /sos/alerts. waitForId: SOS vừa gửi — Social tạo cảnh báo và gửi SMS / thông báo qua Kafka (bất đồng bộ), nên
 * gọi lại mỗi 2 giây tới khi thấy cảnh báo đó kèm kết quả gửi (tối đa ~30 giây).
 */
export function useMySosAlerts(enabled = true, waitForId?: string | null) {
  return useQuery({
    queryKey: runKeys.sosAlerts,
    queryFn: () => runApi.sosAlerts(0, 20),
    enabled,
    refetchInterval: (query) => {
      if (!waitForId || query.state.dataUpdateCount >= SOS_POLL_MAX) {
        return false;
      }
      const alert = query.state.data?.items?.find((a) => a.id === waitForId);
      return alert && (alert.deliveries ?? []).length > 0 ? false : SOS_POLL_MS;
    },
  });
}

export function useResolveSos() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => runApi.resolveSos(id),
    onSuccess: () => client.invalidateQueries({ queryKey: runKeys.sosAlerts }),
  });
}

/** E6: RunSummaryResponse trong store, hoặc GET /runs/{runId} khi mở trực tiếp. */
export function useRunDetail(runId: string | undefined, enabled: boolean, owner?: string) {
  return useQuery({
    queryKey: runKeys.detail(runId ?? 'none', owner),
    queryFn: () => runApi.detail(runId as string, owner),
    enabled: !!runId && enabled,
  });
}

// ---------- E8 / E9 / E10 ----------

/** GET /runs/{runId}/heart-rate (E8). */
export function useHeartRateSeries(runId: string | undefined, owner?: string) {
  return useQuery({
    queryKey: runKeys.heartRate(runId ?? 'none', owner),
    queryFn: () => runApi.heartRate(runId as string, owner),
    enabled: !!runId,
  });
}

/** GET /runs, cuộn vô hạn 20 dòng / trang (E9). */
export function useRunHistory() {
  return useInfiniteQuery({
    queryKey: runKeys.history,
    queryFn: ({ pageParam }) => runApi.history({ page: pageParam, size: HISTORY_PAGE_SIZE }),
    initialPageParam: 0,
    getNextPageParam: (last, _all, lastParam) => (last.hasNext ? lastParam + 1 : undefined),
  });
}

/** N buổi gần nhất kèm đường đã chạy rút gọn (GET /runs?withTrack=true): thẻ hoạt động ở trang cá nhân. */
export function useRecentRuns(size: number, owner?: string, enabled = true) {
  return useQuery({
    queryKey: runKeys.recent(size, owner),
    queryFn: () => runApi.history({ page: 0, size, withTrack: true }, owner),
    enabled,
  });
}

/** GET /runs/statistics?period&date (E10). */
export function useRunStatistics(period: string, date: string, owner?: string, enabled = true) {
  return useQuery({
    queryKey: runKeys.statistics(period, date, owner),
    queryFn: () => runApi.statistics(period, period === 'ALL' ? undefined : date, owner),
    enabled,
  });
}

/** PUT /runs/{runId}/rating; xong làm mới chi tiết buổi chạy. */
export function useRateRun(runId: string) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: RunRatingRequest) => runApi.rate(runId, body),
    onSuccess: () => client.invalidateQueries({ queryKey: runKeys.detail(runId) }),
  });
}

// ---------- Realtime ----------

export type RunSocketHandlers = {
  onEvent?: (event: RunEvent, handled: boolean) => void;
  /** Kết nối lại sau khi đứt: màn gọi GET /runs/current để lấp khoảng trống của vệt. */
  onReconnected?: () => void;
};

/**
 * /ws/running chỉ khi màn E5 đang hiển thị và app ở foreground (active = true); rời màn / app vào nền → ngắt (buổi
 * chạy vẫn tiếp tục ở server). Bản tin live → applyLive; sự kiện → applyEvent rồi onEvent (rung, toast, chuyển màn).
 */
export function useRunSocket(active: boolean, handlers: RunSocketHandlers, factory = createStompConnection) {
  const handlersRef = useRef(handlers);
  useEffect(() => {
    handlersRef.current = handlers;
  });

  useEffect(() => {
    if (!active) {
      return;
    }
    const connection: StompConnection = factory('/ws/running');
    const store = useLiveRun.getState();
    let previous: StompState = 'closed';
    const offState = connection.onStateChange((state) => {
      useLiveRun.getState().setConnection(state);
      if (state === 'connected' && previous === 'reconnecting') {
        handlersRef.current.onReconnected?.();
      }
      previous = state;
    });
    const offLive = connection.subscribe(RUN_LIVE_QUEUE, (body) => {
      if (body && typeof body === 'object') {
        useLiveRun.getState().applyLive(body as LiveRunUpdate);
      }
    });
    const offEvents = connection.subscribe(RUN_EVENTS_QUEUE, (body) => {
      if (!body || typeof body !== 'object') {
        return;
      }
      const event = body as RunEvent;
      const handled = useLiveRun.getState().applyEvent(event);
      if (!handled && __DEV__) {
        console.warn('[run] Bỏ qua sự kiện lạ', event.type);
      }
      handlersRef.current.onEvent?.(event, handled);
    });
    connection.connect();
    return () => {
      offLive();
      offEvents();
      offState();
      connection.disconnect();
      store.setConnection('idle');
    };
  }, [active, factory]);
}
