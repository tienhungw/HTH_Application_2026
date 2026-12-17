import { apiClient, type AxiosAdapter, type InternalAxiosRequestConfig } from './api-client';

/**
 * CHỈ DÙNG TRONG TEST: giả lập backend bằng adapter tùy chỉnh của axios (như src/lib/api-client.test.ts), không thêm
 * thư viện. Mỗi request đi qua `route`; trả {status, data} theo định dạng ApiResponse của backend.
 */
export type FakeReply = { status: number; data: unknown };
export type FakeRequest = { url: string; method: string; data: unknown; params?: Record<string, unknown> };

export const ok = (result: unknown): FakeReply => ({ status: 200, data: { code: 1000, message: 'OK', result } });

export const fail = (status: number, code: number, message: string, errors?: Record<string, string>): FakeReply => ({
  status,
  data: { code, message, errors, timestamp: '2026-11-23T00:00:00Z' },
});

/** Lỗi mạng (không có response), như khi bật chế độ máy bay. */
export const NETWORK_DOWN = 'NETWORK_DOWN' as const;

type RouteResult = FakeReply | typeof NETWORK_DOWN;

/** route có thể trả Promise để giữ request lại (kiểm tra trạng thái đang tải). */
export function installFakeApi(route: (req: FakeRequest) => RouteResult | Promise<RouteResult>) {
  const sent: FakeRequest[] = [];
  const adapter: AxiosAdapter = async (req: InternalAxiosRequestConfig) => {
    const request: FakeRequest = {
      url: req.url ?? '',
      method: (req.method ?? 'get').toUpperCase(),
      data: typeof req.data === 'string' ? JSON.parse(req.data) : req.data,
      params: req.params as Record<string, unknown> | undefined,
    };
    sent.push(request);
    const reply = await route(request);
    if (reply === NETWORK_DOWN) {
      throw Object.assign(new Error('Network Error'), {
        isAxiosError: true,
        code: 'ERR_NETWORK',
        config: req,
        toJSON: () => ({}),
      });
    }
    const response = {
      status: reply.status,
      statusText: String(reply.status),
      data: reply.data,
      headers: {},
      config: req,
    };
    if (reply.status >= 200 && reply.status < 300) {
      return response;
    }
    throw Object.assign(new Error(`Request failed with status code ${reply.status}`), {
      isAxiosError: true,
      response,
      config: req,
      toJSON: () => ({}),
    });
  };
  const previous = apiClient.defaults.adapter;
  apiClient.defaults.adapter = adapter;
  return {
    sent,
    restore: () => {
      apiClient.defaults.adapter = previous;
    },
  };
}
