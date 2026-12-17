import { apiClient, api, type AxiosAdapter, type InternalAxiosRequestConfig } from './api-client';
import { ApiError } from './errors';
import { appEvents, type AppEvent } from './events';
import { storage } from './storage';

/**
 * Giả lập mạng bằng adapter tùy chỉnh của axios (không thêm thư viện): mỗi request đi qua `respond`.
 */
type Reply = { status: number; data: unknown };
type Sent = { url: string; method: string; auth: string | undefined; language: string | undefined; data: unknown };

const sent: Sent[] = [];
let respond: (req: InternalAxiosRequestConfig) => Promise<Reply> | Reply;

const adapter: AxiosAdapter = async (req) => {
  sent.push({
    url: req.url ?? '',
    method: (req.method ?? 'get').toUpperCase(),
    auth: req.headers.get('Authorization') as string | undefined,
    language: req.headers.get('Accept-Language') as string | undefined,
    data: typeof req.data === 'string' ? JSON.parse(req.data) : req.data,
  });
  const { status, data } = await respond(req);
  const response = { status, statusText: String(status), data, headers: {}, config: req };
  if (status >= 200 && status < 300) {
    return response;
  }
  // Như adapter thật: HTTP lỗi → reject AxiosError kèm response
  const error = Object.assign(new Error(`Request failed with status code ${status}`), {
    isAxiosError: true,
    response,
    config: req,
    toJSON: () => ({}),
  });
  throw error;
};

const ok = (result: unknown): Reply => ({ status: 200, data: { code: 1000, message: 'Thành công', result } });
const fail = (status: number, code: number, message: string, errors?: Record<string, string>): Reply => ({
  status,
  data: { code, message, errors, timestamp: '2026-11-23T00:00:00Z' },
});
const refreshCalls = () => sent.filter((s) => s.url.endsWith('/api/v1/auth/refresh'));

let events: AppEvent[];
let unsubscribe: () => void;

beforeEach(async () => {
  apiClient.defaults.adapter = adapter;
  sent.length = 0;
  events = [];
  unsubscribe = appEvents.on((e) => events.push(e));
  await storage.setTokens({ accessToken: 'access-1', refreshToken: 'refresh-1' });
});

afterEach(() => unsubscribe());

describe('api-client', () => {
  it('(a) code 1000 → trả về result; gắn Bearer và Accept-Language', async () => {
    respond = () => ok({ id: 'u-1', email: 'an@example.com' });

    const result = await api.get<{ id: string }>('/api/v1/auth/me');

    expect(result).toEqual({ id: 'u-1', email: 'an@example.com' });
    expect(sent[0]).toMatchObject({ url: '/api/v1/auth/me', auth: 'Bearer access-1', language: 'vi' });
    expect(apiClient.defaults.baseURL).toBe('http://api.test');
    expect(apiClient.defaults.timeout).toBe(20_000);
  });

  it('(b) lỗi 1001 → ApiError có fieldErrors', async () => {
    respond = () =>
      fail(400, 1001, 'Dữ liệu không hợp lệ', {
        phoneNumber: 'Số điện thoại không hợp lệ',
        password: 'Mật khẩu phải có ít nhất 8 ký tự',
      });

    const error = await api.post('/api/v1/auth/register', { phoneNumber: '09' }).catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({
      httpStatus: 400,
      code: 1001,
      message: 'Dữ liệu không hợp lệ',
      fieldErrors: { phoneNumber: 'Số điện thoại không hợp lệ', password: 'Mật khẩu phải có ít nhất 8 ký tự' },
    });
  });

  it('(c) 3 request cùng nhận 401/1002 → refresh đúng 1 lần, cả 3 được gửi lại với token mới', async () => {
    let releaseRefresh: () => void = () => undefined;
    const refreshGate = new Promise<void>((resolve) => (releaseRefresh = resolve));
    respond = async (req) => {
      if (req.url?.endsWith('/api/v1/auth/refresh')) {
        await refreshGate;
        return ok({ accessToken: 'access-2', refreshToken: 'refresh-2' });
      }
      return req.headers.get('Authorization') === 'Bearer access-2'
        ? ok({ path: req.url })
        : fail(401, 1002, 'Phiên đăng nhập đã hết hạn');
    };

    const pending = Promise.all([
      api.get<{ path: string }>('/api/v1/runs/home'),
      api.get<{ path: string }>('/api/v1/users/me'),
      api.get<{ path: string }>('/api/v1/notifications'),
    ]);
    // Đợi cả 3 nhận 401 và cùng xếp hàng chờ refresh
    await new Promise((r) => setTimeout(r, 0));
    releaseRefresh();
    const results = await pending;

    expect(refreshCalls()).toHaveLength(1);
    expect(refreshCalls()[0]).toMatchObject({ auth: undefined, data: { refreshToken: 'refresh-1' } });
    expect(results.map((r) => r.path)).toEqual(['/api/v1/runs/home', '/api/v1/users/me', '/api/v1/notifications']);
    const resent = sent.filter((s) => !s.url.endsWith('/refresh') && s.auth === 'Bearer access-2');
    expect(resent).toHaveLength(3);
    expect(storage.getAccessToken()).toBe('access-2');
    expect(storage.getRefreshToken()).toBe('refresh-2');
    expect(events).toEqual([]);
  });

  it('refresh bị từ chối → xóa token, phát sessionExpired', async () => {
    respond = (req) =>
      req.url?.endsWith('/api/v1/auth/refresh')
        ? fail(401, 2011, 'Phiên đăng nhập không hợp lệ')
        : fail(401, 1002, 'Phiên đăng nhập đã hết hạn');

    await expect(api.get('/api/v1/runs/home')).rejects.toMatchObject({ httpStatus: 401, code: 1002 });

    expect(refreshCalls()).toHaveLength(1);
    expect(storage.getAccessToken()).toBeNull();
    expect(events).toEqual(['sessionExpired']);
  });

  it('(d) 401/2023 → KHÔNG refresh, token bị xóa, phát sessionReplaced', async () => {
    respond = () => fail(401, 2023, 'Tài khoản đã đăng nhập trên thiết bị khác');

    const error = await api.get('/api/v1/runs/home').catch((e: unknown) => e);

    expect(error).toMatchObject({ httpStatus: 401, code: 2023 });
    expect(refreshCalls()).toHaveLength(0);
    expect(storage.getAccessToken()).toBeNull();
    expect(storage.getRefreshToken()).toBeNull();
    expect(events).toEqual(['sessionReplaced']);
  });

  it('mất mạng → ApiError code NETWORK, httpStatus 0', async () => {
    respond = () => {
      throw Object.assign(new Error('Network Error'), { isAxiosError: true, code: 'ERR_NETWORK', toJSON: () => ({}) });
    };
    const error = await api.get('/api/v1/runs/home').catch((e: unknown) => e);
    expect(error).toMatchObject({ httpStatus: 0, code: 'NETWORK' });
    expect((error as ApiError).isNetwork).toBe(true);
  });

  it('skipAuth: không gắn token, 401 không kích hoạt refresh', async () => {
    respond = () => fail(401, 1002, 'Chưa đăng nhập');
    await expect(api.get('/api/v1/auth/me', { skipAuth: true })).rejects.toMatchObject({ code: 1002 });
    expect(sent[0].auth).toBeUndefined();
    expect(refreshCalls()).toHaveLength(0);
  });

  it('shows offline after consecutive network failures and clears it after success', async () => {
    respond = () => {
      throw Object.assign(new Error('Network Error'), { isAxiosError: true, code: 'ERR_NETWORK', toJSON: () => ({}) });
    };
    await api.get('/api/v1/users/me').catch(() => undefined);
    expect(events).toEqual([]);
    await api.get('/api/v1/users/me').catch(() => undefined);
    expect(events).toEqual(['networkUnavailable']);

    respond = () => ok({});
    await api.get('/api/v1/users/me');
    expect(events).toEqual(['networkUnavailable', 'networkAvailable']);
  });
});
