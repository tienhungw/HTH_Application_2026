import { useEffect } from 'react';
import { AUTO_REFRESH_MS } from '../components/config/apiConfig';
import { actions, useStore } from '../store';

/** Bật "Tự làm mới": tải lại mỗi 60 giây, bỏ qua khi tab đang ẩn hoặc đang mở ngăn chi tiết. */
export function useAutoRefresh() {
  const on = useStore((s) => s.autoRefresh);
  useEffect(() => {
    if (!on) return undefined;
    const t = setInterval(() => {
      if (!document.hidden && !document.querySelector('[data-drawer-open]')) actions.refresh();
    }, AUTO_REFRESH_MS);
    return () => clearInterval(t);
  }, [on]);
}
