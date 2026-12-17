import { API_BASE } from '../components/config/apiConfig';

/**
 * Gọi REST của backend. Phiên đăng nhập lưu trong sessionStorage (đóng tab là hết). Access token hết hạn (401)
 * → đổi bằng refresh token đúng một lần cho mọi request đang chờ, rồi gọi lại; đổi không được → phát sự kiện
 * "auth:expired" để AuthContext đưa về trang đăng nhập.
 */
const KEY = 'runai-admin-session';

export class ApiError extends Error {
  constructor(message, { code, status, errors } = {}) {
    super(message);
    this.name = 'ApiError';
    this.code = code;
    this.status = status;
    /** Lỗi theo từng trường của form (validation của backend): { tênTrường: thông báo } */
    this.errors = errors ?? null;
  }
}

export const sessionStorageStore = {
  get() {
    try {
      return JSON.parse(sessionStorage.getItem(KEY) || 'null');
    } catch {
      return null;
    }
  },
  set(value) {
    sessionStorage.setItem(KEY, JSON.stringify(value));
  },
  clear() {
    sessionStorage.removeItem(KEY);
  },
};

export async function request(path, { method = 'GET', params, body, token } = {}) {
  const url = new URL(API_BASE + path, window.location.origin);
  for (const [k, v] of Object.entries(params || {})) {
    if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, String(v));
  }
  const headers = { Accept: 'application/json', 'Accept-Language': 'vi' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;
  let res;
  try {
    res = await fetch(url, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new ApiError('Không kết nối được máy chủ', { status: 0 });
  }
  let json = null;
  try {
    json = await res.json();
  } catch {
    /* phản hồi không phải JSON (vd. 502 của nginx) */
  }
  if (!res.ok || (json && json.code !== undefined && json.code !== 1000)) {
    const errors = json?.errors && typeof json.errors === 'object' ? json.errors : null;
    const detail = errors ? Object.values(errors).join('; ') : '';
    const message = json?.message || `Lỗi máy chủ (${res.status})`;
    throw new ApiError(detail && !message.includes(detail) ? `${message}: ${detail}` : message, { code: json?.code, status: res.status, errors });
  }
  return json ? json.result : null;
}

let refreshing = null;
function refreshTokens() {
  const s = sessionStorageStore.get();
  if (!s?.refreshToken) return Promise.reject(new ApiError('Hết phiên đăng nhập', { status: 401 }));
  // Refresh token cũ mất hiệu lực ngay khi dùng: nhiều request cùng gặp 401 chỉ đổi một lần
  refreshing ??= request('/auth/refresh', { method: 'POST', body: { refreshToken: s.refreshToken } })
    .then((r) => {
      sessionStorageStore.set({ ...s, accessToken: r.accessToken, refreshToken: r.refreshToken, account: r.account ?? s.account });
    })
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

/** Request đã đăng nhập (gắn Bearer token, tự làm mới token). */
export async function authorized(path, options = {}) {
  const s = sessionStorageStore.get();
  if (!s) throw new ApiError('Chưa đăng nhập', { status: 401 });
  try {
    return await request(path, { ...options, token: s.accessToken });
  } catch (e) {
    if (e.status !== 401) throw e;
    try {
      await refreshTokens();
    } catch {
      sessionStorageStore.clear();
      window.dispatchEvent(new Event('auth:expired'));
      throw e;
    }
    return request(path, { ...options, token: sessionStorageStore.get().accessToken });
  }
}
