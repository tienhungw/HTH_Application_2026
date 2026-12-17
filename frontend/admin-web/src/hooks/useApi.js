import { useEffect, useState } from 'react';
import { useStore } from '../store';

/**
 * Tải dữ liệu bất đồng bộ theo deps; tải lại khi deps đổi, khi bấm "Làm mới" (refreshTick) hoặc gọi reload().
 * Khi đang tải lại vẫn giữ dữ liệu cũ (loading = true) để khung không nháy trắng.
 */
export function useApi(loader, deps = []) {
  const tick = useStore((s) => s.refreshTick);
  const [manual, setManual] = useState(0);
  const key = JSON.stringify([...deps, tick, manual]);
  const [state, setState] = useState({ key: null, data: undefined, error: null });

  useEffect(() => {
    let alive = true;
    loader().then(
      (data) => alive && setState({ key, data, error: null }),
      (error) => alive && setState((s) => ({ key, data: s.data, error })),
    );
    return () => {
      alive = false;
    };
    // loader là hàm mới mỗi lần render; key đã gồm mọi thứ quyết định request
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);

  return { data: state.data, error: state.error, loading: state.key !== key, reload: () => setManual((m) => m + 1) };
}
