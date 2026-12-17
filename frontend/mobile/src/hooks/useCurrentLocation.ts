import { useCallback, useEffect, useRef, useState } from 'react';
import {
  Accuracy,
  getCurrentPositionAsync,
  getLastKnownPositionAsync,
  requestForegroundPermissionsAsync,
} from 'expo-location';

/**
 * Vị trí hiện tại (expo-location, quyền foreground):
 * - xin quyền; từ chối → status 'denied' (màn hiện thẻ giải thích + nút mở Cài đặt);
 * - lấy vị trí độ chính xác cao, quá 10 giây thì dùng vị trí gần nhất đã biết;
 * - refresh(): lấy lại (nút "Về vị trí của tôi"). Trả về vị trí mới để màn gọi flyTo.
 */
export type LocationStatus = 'idle' | 'locating' | 'ready' | 'denied' | 'unavailable';
export type Coords = { lat: number; lng: number };

export const LOCATION_TIMEOUT_MS = 10_000;

const withTimeout = <T>(promise: Promise<T>, ms: number): Promise<T | null> =>
  Promise.race([promise, new Promise<null>((resolve) => setTimeout(() => resolve(null), ms))]);

export async function locateOnce(
  timeoutMs: number = LOCATION_TIMEOUT_MS,
): Promise<{ status: LocationStatus; position: Coords | null }> {
  const permission = await requestForegroundPermissionsAsync();
  if (!permission.granted) {
    return { status: 'denied', position: null };
  }
  try {
    const fix =
      (await withTimeout(getCurrentPositionAsync({ accuracy: Accuracy.High }), timeoutMs)) ??
      (await getLastKnownPositionAsync());
    if (!fix) {
      return { status: 'unavailable', position: null };
    }
    return { status: 'ready', position: { lat: fix.coords.latitude, lng: fix.coords.longitude } };
  } catch {
    const last = await getLastKnownPositionAsync().catch(() => null);
    return last
      ? { status: 'ready', position: { lat: last.coords.latitude, lng: last.coords.longitude } }
      : { status: 'unavailable', position: null };
  }
}

export function useCurrentLocation({ auto = true }: { auto?: boolean } = {}) {
  const [status, setStatus] = useState<LocationStatus>(auto ? 'locating' : 'idle');
  const [position, setPosition] = useState<Coords | null>(null);
  const mounted = useRef(true);

  const apply = useCallback((result: Awaited<ReturnType<typeof locateOnce>>) => {
    if (mounted.current) {
      setStatus(result.status);
      if (result.position) {
        setPosition(result.position);
      }
    }
    return result.position;
  }, []);

  /** Lấy lại vị trí (nút "Về vị trí của tôi"). */
  const refresh = useCallback(async (): Promise<Coords | null> => {
    setStatus('locating');
    return apply(await locateOnce(LOCATION_TIMEOUT_MS));
  }, [apply]);

  useEffect(() => {
    mounted.current = true;
    if (auto) {
      void locateOnce(LOCATION_TIMEOUT_MS).then(apply);
    }
    return () => {
      mounted.current = false;
    };
  }, [auto, apply]);

  return { status, position, refresh };
}
