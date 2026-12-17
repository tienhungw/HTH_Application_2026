import { useCallback, useEffect, useState } from 'react';
import { AppState } from 'react-native';
import { useFocusEffect } from 'expo-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { deviceApi } from './api';
import { deviceReadiness, normalizeDeviceCode } from './code';
import { DEVICE_POLL_MS, type DeviceReadiness } from './types';

export const deviceKeys = {
  all: ['device'] as const,
  me: ['device', 'me'] as const,
  latest: ['device', 'latest'] as const,
};

/** true khi màn đang hiển thị VÀ app ở foreground: dùng để bật làm mới định kỳ (dừng khi rời màn / app vào nền). */
export function useScreenPolling(): boolean {
  const [focused, setFocused] = useState(false);
  const [foreground, setForeground] = useState(AppState.currentState === 'active');

  useFocusEffect(
    useCallback(() => {
      setFocused(true);
      return () => setFocused(false);
    }, []),
  );

  useEffect(() => {
    const sub = AppState.addEventListener('change', (state) => setForeground(state === 'active'));
    return () => sub.remove();
  }, []);

  return focused && foreground;
}

type PollOptions = { poll?: boolean };

/** GET /devices/me (null = chưa ghép). poll: làm mới 10 giây/lần. */
export function useMyDevice({ poll = false }: PollOptions = {}) {
  return useQuery({
    queryKey: deviceKeys.me,
    queryFn: deviceApi.me,
    refetchInterval: poll ? DEVICE_POLL_MS : false,
    staleTime: poll ? 0 : 30_000,
  });
}

/** GET /devices/me/latest (null = chưa có dữ liệu gần đây, 6009). Chỉ gọi khi đã ghép. */
export function useDeviceLatest({ poll = false, enabled = true }: PollOptions & { enabled?: boolean } = {}) {
  return useQuery({
    queryKey: deviceKeys.latest,
    queryFn: deviceApi.latest,
    enabled,
    refetchInterval: poll ? DEVICE_POLL_MS : false,
    staleTime: poll ? 0 : 30_000,
  });
}

/** Sau khi ghép / gỡ: làm mới mọi query thiết bị để các màn dùng useDeviceReadiness cập nhật. */
function useInvalidateDevice() {
  const client = useQueryClient();
  return () => client.invalidateQueries({ queryKey: deviceKeys.all });
}

export function usePairDevice() {
  const client = useQueryClient();
  const invalidate = useInvalidateDevice();
  return useMutation({
    mutationFn: (code: string) => deviceApi.pair(normalizeDeviceCode(code)),
    onSuccess: async (device) => {
      client.setQueryData(deviceKeys.me, device);
      await invalidate();
    },
  });
}

export function useUnpairDevice() {
  const client = useQueryClient();
  const invalidate = useInvalidateDevice();
  return useMutation({
    mutationFn: deviceApi.unpair,
    onSuccess: async () => {
      client.setQueryData(deviceKeys.me, null);
      client.setQueryData(deviceKeys.latest, null);
      await invalidate();
    },
  });
}

/**
 * Trạng thái gọn dùng ở Trang chủ, Chọn mục tiêu, Cá nhân (U1): 'ready' | 'notConnected' | 'loading'.
 * poll: làm mới 10 giây/lần khi màn gọi đang hiển thị.
 */
export function useDeviceReadiness({ poll = false }: PollOptions = {}): DeviceReadiness {
  const device = useMyDevice({ poll });
  const paired = !!device.data;
  const latest = useDeviceLatest({ poll, enabled: paired && device.data?.connectionStatus === 'ONLINE' });
  return deviceReadiness(
    device.data,
    paired && device.data?.connectionStatus === 'ONLINE' ? latest.data : null,
    device.isPending || (paired && latest.isPending && latest.fetchStatus !== 'idle'),
  );
}
