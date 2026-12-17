import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { toast } from '@/components/ui';
import { getSocialToken } from '@/features/auth';
import { profileKeys, uploadAvatar, type Relationship } from '@/features/profile';
import { registerPushToken } from '@/lib/push';
import { useSession } from '@/stores/session';
import { onboardingApi } from './api';
import { buildOnboardingRequest } from './build';
import { useOnboardingStore } from './store';
import type { SocialProvider } from './types';

/** Người dùng tự hủy màn đăng nhập Google / Facebook khi lấy token xác nhận (B0): màn im lặng. */
export class SocialCancelledError extends Error {
  constructor() {
    super('cancelled');
    this.name = 'SocialCancelledError';
  }
}

/** Không có nhà cung cấp mạng xã hội nào để xác nhận (tài khoản có mật khẩu nhưng thiếu SĐT: không xảy ra khi đăng ký thường). */
export class NoSocialProviderError extends Error {
  constructor() {
    super('no-provider');
    this.name = 'NoSocialProviderError';
  }
}

/**
 * B0: PUT /auth/phone {newPhoneNumber, socialProvider, socialToken}. Token lấy MỚI từ SDK ngay lúc bấm "Tiếp tục"
 * (nhà cung cấp đầu tiên đã liên kết, ưu tiên Google). Thành công → cập nhật account; _layout tự chuyển sang B1.
 */
export function useChangePhone() {
  return useMutation({
    mutationFn: async (phone: string) => {
      const account = useSession.getState().account;
      const linked = account?.linkedProviders ?? [];
      const provider: SocialProvider | undefined = linked.includes('GOOGLE') ? 'GOOGLE' : linked[0];
      if (!provider) {
        throw new NoSocialProviderError();
      }
      const socialToken = await getSocialToken(provider);
      if (!socialToken) {
        throw new SocialCancelledError();
      }
      const updated = await onboardingApi.changePhone({
        newPhoneNumber: phone.trim(),
        socialProvider: provider,
        socialToken,
      });
      useSession.getState().setAccount(updated);
      return updated;
    },
  });
}

/**
 * B3 "Tiếp tục": POST /users/me/onboarding MỘT lần với nháp B1–B3. Thành công:
 * xóa nháp → session onboardingCompleted (thoát app từ đây thì lần sau vào thẳng Trang chủ) → lưu ngưỡng nhịp tim
 * (TODO(api), chỉ trên máy) → đăng ký push (lỗi bỏ qua) → upload ảnh đại diện nếu có (lỗi chỉ báo nhẹ).
 * Màn gọi tự chuyển sang B4.
 */
export function useSubmitOnboarding() {
  const { t } = useTranslation();
  const client = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      const { personal, health, contacts } = useOnboardingStore.getState();
      const body = buildOnboardingRequest({ personal, health, contacts }, (r: Relationship) =>
        t(`profile.relationships.${r}`),
      );
      const profile = await onboardingApi.submit(body);
      return { profile, avatar: personal.avatar };
    },
    onSuccess: async ({ profile, avatar }) => {
      client.setQueryData(profileKeys.me, profile);
      useOnboardingStore.getState().reset();
      useSession.getState().completeOnboarding();
      void registerPushToken();
      if (avatar) {
        uploadAvatar(avatar)
          .then((updated) => client.setQueryData(profileKeys.me, updated))
          .catch(() => toast.show(t('onboarding.personal.avatarUploadFailed')));
      }
    },
  });
}
