import { create } from 'zustand';
import { appEvents } from '@/lib/events';
import { queryClient } from '@/lib/query-client';
import { storage, type Tokens } from '@/lib/storage';
import type { Account } from '@/types/session';

/**
 * Phiên đăng nhập (Zustand). _layout gác điều hướng theo status:
 * - loading: đang đọc token / kiểm tra phiên lúc mở app.
 * - signedOut → nhóm (auth).
 * - needsOnboarding → (auth)/onboarding (chưa hoàn thiện thông tin lần đầu).
 * - signedIn → (tabs).
 * notice: lý do bị đăng xuất cần báo người dùng ('replaced': đăng nhập trên thiết bị khác → Dialog; 'expired').
 * onboardingResets: tăng mỗi lần API trả 403 + 3003 (chưa onboarding) để _layout quay về B1.
 */
export type SessionStatus = 'loading' | 'signedOut' | 'needsOnboarding' | 'signedIn';
export type SignOutReason = 'manual' | 'expired' | 'replaced';

type SessionState = {
  status: SessionStatus;
  account: Account | null;
  notice: Exclude<SignOutReason, 'manual'> | null;
  onboardingResets: number;
  /** Lưu cặp token mới (sau đăng nhập / đăng ký) và chuyển trạng thái theo tiến độ onboarding. */
  setTokens: (tokens: Tokens, account: Account | null, onboardingCompleted: boolean) => Promise<void>;
  /** Đã có phiên hợp lệ (mở app, có token): cập nhật tài khoản và trạng thái. */
  setSignedIn: (account: Account | null, onboardingCompleted: boolean) => void;
  setAccount: (account: Account | null) => void;
  /** Hoàn thiện thông tin lần đầu xong. */
  completeOnboarding: () => void;
  /** Server báo chưa onboarding (3003): quay lại luồng hoàn thiện thông tin. */
  requireOnboarding: () => void;
  signOut: (reason?: SignOutReason) => Promise<void>;
  clearNotice: () => void;
};

export const useSession = create<SessionState>((set, get) => ({
  status: 'loading',
  account: null,
  notice: null,
  onboardingResets: 0,

  setTokens: async (tokens, account, onboardingCompleted) => {
    await storage.setTokens(tokens);
    set({ account, status: onboardingCompleted ? 'signedIn' : 'needsOnboarding', notice: null });
  },

  setSignedIn: (account, onboardingCompleted) =>
    set({ account, status: onboardingCompleted ? 'signedIn' : 'needsOnboarding' }),

  setAccount: (account) => set({ account }),

  completeOnboarding: () => {
    if (get().status === 'needsOnboarding') {
      set({ status: 'signedIn' });
    }
  },

  requireOnboarding: () => {
    if (get().status === 'signedIn' || get().status === 'needsOnboarding') {
      set((s) => ({ status: 'needsOnboarding', onboardingResets: s.onboardingResets + 1 }));
    }
  },

  signOut: async (reason = 'manual') => {
    await storage.clearTokens();
    queryClient.clear();
    appEvents.emit('sessionEnded');
    set({ status: 'signedOut', account: null, notice: reason === 'manual' ? null : reason });
  },

  clearNotice: () => set({ notice: null }),
}));

// api-client đã xóa token rồi mới phát sự kiện; ở đây chỉ chuyển trạng thái và ghi lý do
appEvents.on((event) => {
  if (event !== 'sessionReplaced' && event !== 'sessionExpired' && event !== 'onboardingRequired') return;
  if (event === 'onboardingRequired') {
    useSession.getState().requireOnboarding();
    return;
  }
  void useSession.getState().signOut(event === 'sessionReplaced' ? 'replaced' : 'expired');
});
