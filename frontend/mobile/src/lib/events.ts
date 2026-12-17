/**
 * Sự kiện phiên đăng nhập phát từ tầng hạ tầng (api-client, sau này stomp) để store / layout xử lý, tránh vòng import
 * lib → stores.
 * - sessionReplaced: 401 + 2023, tài khoản vừa đăng nhập trên thiết bị khác (đã xóa token).
 * - sessionExpired: refresh token hỏng (đã xóa token).
 * - onboardingRequired: 403 + 3003, tài khoản chưa hoàn thiện thông tin lần đầu → quay về B1, không báo lỗi đỏ.
 */
export type AppEvent =
  | 'sessionReplaced'
  | 'sessionExpired'
  | 'sessionEnded'
  | 'onboardingRequired'
  | 'networkUnavailable'
  | 'networkAvailable';
type Listener = (event: AppEvent) => void;

const listeners = new Set<Listener>();

export const appEvents = {
  emit(event: AppEvent): void {
    listeners.forEach((listener) => listener(event));
  },
  on(listener: Listener): () => void {
    listeners.add(listener);
    return () => {
      listeners.delete(listener);
    };
  },
};
