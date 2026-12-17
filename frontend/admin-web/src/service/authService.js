import { ApiError, authorized, request, sessionStorageStore } from './httpClient';

export const authService = {
  current: () => sessionStorageStore.get()?.account ?? null,

  /** Đăng nhập bằng email / số điện thoại. Tài khoản không phải ADMIN: đăng xuất ngay, báo lỗi. */
  async login(identifier, password) {
    const r = await request('/auth/login', { method: 'POST', body: { identifier, password } });
    if (r?.account?.role !== 'ADMIN') {
      await request('/auth/logout', { method: 'POST', body: { refreshToken: r?.refreshToken }, token: r?.accessToken }).catch(() => {});
      throw new ApiError('Tài khoản này không có quyền quản trị', { code: 'NOT_ADMIN', status: 403 });
    }
    sessionStorageStore.set({ accessToken: r.accessToken, refreshToken: r.refreshToken, account: r.account });
    return r.account;
  },

  async logout() {
    const s = sessionStorageStore.get();
    sessionStorageStore.clear();
    if (s) {
      await request('/auth/logout', { method: 'POST', body: { refreshToken: s.refreshToken }, token: s.accessToken }).catch(() => {});
    }
  },

  me: () => authorized('/auth/me'),
  logins: (accountId) => authorized(`/admin/auth/accounts/${accountId}/logins`),
  statusHistory: (accountId) => authorized(`/admin/auth/accounts/${accountId}/status-history`, { params: { size: 10 } }),
  /** Tài khoản đăng nhập (vai trò, trạng thái, lần đăng nhập cuối, tạm khóa đăng nhập do sai mật khẩu). */
  account: (accountId) => authorized(`/admin/auth/accounts/${accountId}`),
  /** action = LOCK (đăng xuất khỏi mọi thiết bị) | UNLOCK; reason 5–500 ký tự. */
  changeStatus: (accountId, action, reason) => authorized(`/admin/auth/accounts/${accountId}/status`, { method: 'PATCH', body: { action, reason } }),
};
