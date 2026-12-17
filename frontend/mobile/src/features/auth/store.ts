import { create } from 'zustand';
import type { SocialProvider } from './types';

/**
 * Trạng thái riêng của phần đăng nhập:
 * - bootError: lỗi mạng / máy chủ lúc kiểm tra phiên khi mở app → màn lỗi có nút Thử lại (không tự đăng xuất).
 * - disabledProviders: nhà cung cấp trả 2024 (chưa bật) lặp lại → ẩn nút đó (APP_SPEC A2).
 */
type AuthState = {
  bootError: boolean;
  providerFailures: Partial<Record<SocialProvider, number>>;
  setBootError: (value: boolean) => void;
  markProviderDisabled: (provider: SocialProvider) => void;
};

export const useAuthStore = create<AuthState>((set) => ({
  bootError: false,
  providerFailures: {},
  setBootError: (bootError) => set({ bootError }),
  markProviderDisabled: (provider) =>
    set((s) => ({ providerFailures: { ...s.providerFailures, [provider]: (s.providerFailures[provider] ?? 0) + 1 } })),
}));

/** Ẩn nút khi đã gặp 2024 từ hai lần trở lên. */
export const isProviderHidden = (failures: Partial<Record<SocialProvider, number>>, provider: SocialProvider) =>
  (failures[provider] ?? 0) >= 2;
