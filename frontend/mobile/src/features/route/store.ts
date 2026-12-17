import { create } from 'zustand';
import { appEvents } from '@/lib/events';

/**
 * Lần gợi ý gần nhất (E3). Mở lại màn (quay về từ E4, mở lại từ E1 cùng mục tiêu) → GET /routes/suggestions/{requestId}
 * thay vì sinh lại. requestId cũng được ghi vào tham số route E3 (router.setParams) để khôi phục khi hệ thống dựng lại màn.
 * key: mục tiêu + điểm xuất phát đã dùng; khác key thì là lần tìm mới.
 */
type RouteState = {
  requestId: string | null;
  key: string | null;
  setRequest: (key: string, requestId: string) => void;
  clear: () => void;
};

export const useRouteStore = create<RouteState>((set) => ({
  requestId: null,
  key: null,
  setRequest: (key, requestId) => set({ key, requestId }),
  clear: () => set({ key: null, requestId: null }),
}));

appEvents.on((event) => {
  if (event === 'sessionEnded') useRouteStore.getState().clear();
});

/** Khóa của một lần tìm: cùng mục tiêu và cùng điểm (làm tròn ~10 m) thì dùng lại requestId. */
export const suggestionKey = (goalType: string, goalValue: number, lat: number, lng: number): string =>
  `${goalType}:${goalValue}:${lat.toFixed(4)}:${lng.toFixed(4)}`;
