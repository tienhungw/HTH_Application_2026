import { useSyncExternalStore } from 'react';

/**
 * Trạng thái giao diện dùng chung (không cần thư viện): giao diện sáng / tối, tự làm mới, nhịp tải lại số liệu.
 * Mỗi lần refresh() tăng refreshTick → mọi useApi đang hiển thị tải lại.
 */
const THEME_KEY = 'runai-admin-theme';
const AUTO_KEY = 'runai-admin-auto';

const readTheme = () => {
  const saved = typeof localStorage !== 'undefined' ? localStorage.getItem(THEME_KEY) : null;
  if (saved === 'dark' || saved === 'light') return saved;
  return typeof window !== 'undefined' && window.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
};

let state = {
  theme: readTheme(),
  autoRefresh: typeof localStorage !== 'undefined' ? localStorage.getItem(AUTO_KEY) !== 'off' : true,
  refreshTick: 0,
  refreshedAt: new Date().toISOString(),
  toasts: [],
};
let toastSeq = 0;
const listeners = new Set();

export const store = {
  getState: () => state,
  setState(patch) {
    state = { ...state, ...(typeof patch === 'function' ? patch(state) : patch) };
    listeners.forEach((l) => l());
  },
  subscribe(listener) {
    listeners.add(listener);
    return () => listeners.delete(listener);
  },
};

export function useStore(selector) {
  return useSyncExternalStore(store.subscribe, () => selector(store.getState()));
}

export const actions = {
  toggleTheme() {
    const theme = state.theme === 'dark' ? 'light' : 'dark';
    localStorage.setItem(THEME_KEY, theme);
    document.documentElement.setAttribute('data-theme', theme);
    store.setState({ theme });
  },
  setAutoRefresh(on) {
    localStorage.setItem(AUTO_KEY, on ? 'on' : 'off');
    store.setState({ autoRefresh: on });
  },
  /** Thông báo góc màn hình sau một thao tác (tự ẩn sau 5 giây). tone: good | critical | warning */
  toast(text, tone = 'good') {
    toastSeq += 1;
    const id = toastSeq;
    store.setState((s) => ({ toasts: [...s.toasts, { id, text, tone }].slice(-4) }));
    setTimeout(() => actions.dismissToast(id), 5000);
  },
  dismissToast(id) {
    store.setState((s) => ({ toasts: s.toasts.filter((t) => t.id !== id) }));
  },
  refresh() {
    store.setState((s) => ({ refreshTick: s.refreshTick + 1, refreshedAt: new Date().toISOString() }));
  },
};
