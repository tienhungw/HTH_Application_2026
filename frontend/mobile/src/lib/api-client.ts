import axios, {
  AxiosError,
  type AxiosAdapter,
  type AxiosRequestConfig,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios';
import { config } from '@/constants/config';
import { normalizeIsoDeep, normalizeIsoFractions } from '@/utils/vnTime';
import { ApiError, ErrorCode } from './errors';
import { appEvents } from './events';
import { currentLanguage } from './i18n';
import { storage } from './storage';

/**
 * Instance axios DUY NHẤT của app (MOBILE_STRUCTURE.md mục 4.4: chỉ file này được import axios).
 * - baseURL = EXPO_PUBLIC_API_URL (không có /api/v1: đường dẫn gọi luôn bắt đầu bằng /api/v1/...), timeout 20 giây.
 * - Gắn Accept-Language theo ngôn ngữ đang chọn và Authorization: Bearer <accessToken>.
 * - Response {code, message, result, errors, timestamp}: code 1000 → trả result; còn lại ném ApiError.
 * - 401 + 1002: refresh MỘT lần cho mọi request đang lỗi (khóa dùng chung), xếp hàng chờ rồi gửi lại.
 *   Refresh bị từ chối → xóa token, phát 'sessionExpired'.
 * - 401 + 2023 (SESSION_REPLACED): KHÔNG refresh; xóa token, phát 'sessionReplaced'.
 * - 403 + 3003 (ONBOARDING_REQUIRED): phát 'onboardingRequired' để quay về B1.
 */

export const REFRESH_PATH = '/api/v1/auth/refresh';
export const REQUEST_TIMEOUT_MS = 20_000;
let consecutiveNetworkFailures = 0;
let networkUnavailable = false;

type Envelope<T> = {
  code: number;
  message?: string;
  result?: T;
  errors?: Record<string, string> | null;
  timestamp?: string;
};

declare module 'axios' {
  interface AxiosRequestConfig {
    /** Không gắn token, không refresh khi 401 (đăng nhập, đăng ký, refresh). */
    skipAuth?: boolean;
    /** Đã gửi lại một lần sau khi refresh. */
    retried?: boolean;
  }
}

export const apiClient = axios.create({
  baseURL: config.apiUrl,
  timeout: REQUEST_TIMEOUT_MS,
  headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
  // Chuẩn hoá phần lẻ của giây (Hermes không đọc được "...:50.4+07:00"). XHR trên máy có thể đã parse sẵn JSON
  // thành object nên xử lý cả chuỗi thô lẫn object đã parse.
  transformResponse: [
    (data: unknown) => (typeof data === 'string' ? normalizeIsoFractions(data) : data),
    ...(Array.isArray(axios.defaults.transformResponse) ? axios.defaults.transformResponse : []),
    (data: unknown) => normalizeIsoDeep(data),
  ],
});

apiClient.interceptors.request.use((req) => {
  req.headers.set('Accept-Language', currentLanguage());
  const token = storage.getAccessToken();
  if (token && !req.skipAuth) {
    req.headers.set('Authorization', `Bearer ${token}`);
  } else {
    req.headers.delete('Authorization');
  }
  return req;
});

function envelopeOf(data: unknown): Envelope<unknown> | null {
  return data && typeof data === 'object' && typeof (data as Envelope<unknown>).code === 'number'
    ? (data as Envelope<unknown>)
    : null;
}

function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) {
    return error;
  }
  if (axios.isAxiosError(error)) {
    if (!error.response) {
      const timeout = error.code === AxiosError.ECONNABORTED || error.code === AxiosError.ETIMEDOUT;
      return new ApiError({ httpStatus: 0, code: timeout ? 'TIMEOUT' : 'NETWORK', message: error.message });
    }
    const body = envelopeOf(error.response.data);
    if (body) {
      return new ApiError({
        httpStatus: error.response.status,
        code: body.code,
        message: body.message ?? '',
        fieldErrors: body.errors,
      });
    }
    return new ApiError({ httpStatus: error.response.status, code: 'INVALID_RESPONSE', message: '' });
  }
  return new ApiError({ httpStatus: 0, code: 'NETWORK', message: error instanceof Error ? error.message : '' });
}

// ---------- Refresh token: một lần cho mọi request đang chờ ----------

/** ok: có token mới; rejected: refresh token hỏng (phải đăng nhập lại); network: lỗi mạng, giữ phiên. */
export type RefreshOutcome = 'ok' | 'rejected' | 'network';
let refreshing: Promise<RefreshOutcome> | null = null;

async function doRefresh(): Promise<RefreshOutcome> {
  const refreshToken = storage.getRefreshToken();
  if (!refreshToken) {
    return 'rejected';
  }
  try {
    const res = await apiClient.post<Envelope<{ accessToken: string; refreshToken: string }>>(
      REFRESH_PATH,
      { refreshToken },
      { skipAuth: true },
    );
    const result = res.data.result;
    if (res.data.code !== ErrorCode.SUCCESS || !result) {
      return 'rejected';
    }
    await storage.setTokens({ accessToken: result.accessToken, refreshToken: result.refreshToken });
    return 'ok';
  } catch (e) {
    const err = toApiError(e);
    if (err.code === ErrorCode.SESSION_REPLACED) {
      await storage.clearTokens();
      appEvents.emit('sessionReplaced');
      return 'rejected';
    }
    return err.isNetwork || err.isServerError ? 'network' : 'rejected';
  }
}

/** Làm mới cặp token; nhiều nơi gọi cùng lúc chỉ gửi MỘT request refresh. */
export function refreshTokens(): Promise<RefreshOutcome> {
  if (!refreshing) {
    refreshing = doRefresh().finally(() => {
      refreshing = null;
    });
  }
  return refreshing;
}

apiClient.interceptors.response.use(
  (res) => {
    consecutiveNetworkFailures = 0;
    if (networkUnavailable) {
      networkUnavailable = false;
      appEvents.emit('networkAvailable');
    }
    const body = envelopeOf(res.data);
    if (body && body.code !== ErrorCode.SUCCESS) {
      return Promise.reject(
        new ApiError({
          httpStatus: res.status,
          code: body.code,
          message: body.message ?? '',
          fieldErrors: body.errors,
        }),
      );
    }
    return res;
  },
  async (error: unknown) => {
    const apiError = toApiError(error);
    if (apiError.isNetwork) {
      consecutiveNetworkFailures += 1;
      if (consecutiveNetworkFailures >= 2 && !networkUnavailable) {
        networkUnavailable = true;
        appEvents.emit('networkUnavailable');
      }
    } else if (apiError.httpStatus > 0) {
      consecutiveNetworkFailures = 0;
      if (networkUnavailable) {
        networkUnavailable = false;
        appEvents.emit('networkAvailable');
      }
    }
    const req = axios.isAxiosError(error) ? (error.config as InternalAxiosRequestConfig | undefined) : undefined;
    if (apiError.code === ErrorCode.ONBOARDING_REQUIRED) {
      appEvents.emit('onboardingRequired');
      throw apiError;
    }
    if (apiError.httpStatus !== 401 || !req || req.skipAuth) {
      throw apiError;
    }
    if (apiError.code === ErrorCode.SESSION_REPLACED) {
      await storage.clearTokens();
      appEvents.emit('sessionReplaced');
      throw apiError;
    }
    if (apiError.code !== ErrorCode.UNAUTHENTICATED || req.retried) {
      throw apiError;
    }
    // Request khác đã refresh xong trong lúc request này chờ: gửi lại luôn với token mới
    const sentToken = String(req.headers.get('Authorization') ?? '').replace(/^Bearer /, '');
    const current = storage.getAccessToken();
    const outcome: RefreshOutcome = current && current !== sentToken ? 'ok' : await refreshTokens();
    if (outcome === 'network') {
      throw new ApiError({ httpStatus: 0, code: 'NETWORK', message: apiError.message });
    }
    if (outcome === 'rejected') {
      if (storage.getRefreshToken()) {
        await storage.clearTokens();
        appEvents.emit('sessionExpired');
      }
      throw apiError;
    }
    req.retried = true;
    return apiClient.request(req);
  },
);

/** Gửi request, trả về result của ApiResponse; lỗi ném ApiError. */
export async function request<T>(cfg: AxiosRequestConfig): Promise<T> {
  try {
    const res: AxiosResponse<Envelope<T>> = await apiClient.request<Envelope<T>>(cfg);
    return res.data.result as T;
  } catch (e) {
    throw toApiError(e);
  }
}

export const api = {
  get: <T>(url: string, cfg?: AxiosRequestConfig) => request<T>({ ...cfg, url, method: 'GET' }),
  post: <T>(url: string, data?: unknown, cfg?: AxiosRequestConfig) => request<T>({ ...cfg, url, data, method: 'POST' }),
  put: <T>(url: string, data?: unknown, cfg?: AxiosRequestConfig) => request<T>({ ...cfg, url, data, method: 'PUT' }),
  patch: <T>(url: string, data?: unknown, cfg?: AxiosRequestConfig) =>
    request<T>({ ...cfg, url, data, method: 'PATCH' }),
  delete: <T>(url: string, cfg?: AxiosRequestConfig) => request<T>({ ...cfg, url, method: 'DELETE' }),
};

// Cho test giả lập mạng bằng adapter tùy chỉnh mà không import axios ngoài file này
export type { AxiosAdapter, InternalAxiosRequestConfig };
