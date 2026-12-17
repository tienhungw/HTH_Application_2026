import { useCallback, useEffect } from 'react';
import { useMutation } from '@tanstack/react-query';
import { isApiError } from '@/lib/errors';
import { unregisterPushToken } from '@/lib/push';
import { storage } from '@/lib/storage';
import { useSession } from '@/stores/session';
import { useSettings } from '@/stores/settings';
import { useLiveRun } from '@/stores/liveRun';
import { authApi } from './api';
import { getSocialToken, signOutSocial } from './social';
import { useAuthStore } from './store';
import type {
  AuthTokenResponse,
  ChangePhoneRequest,
  ChangePasswordRequest,
  ChangeEmailRequest,
  ConfirmEmailChangeRequest,
  DeleteAccountRequest,
  ForgotPasswordRequest,
  LoginRequest,
  OtpPurpose,
  ResendOtpPurpose,
  RegisterRequest,
  ResetPasswordRequest,
  SocialLinkRequest,
  SocialProvider,
} from './types';

// ---------- Khởi động ----------

/**
 * Lúc mở app (APP_SPEC 1.3): không có token → signedOut (welcome). Có token → GET /auth/me rồi GET /users/me:
 * onboardingCompleted = false → needsOnboarding, ngược lại → signedIn. Lỗi mạng / máy chủ → bootError (màn lỗi có nút
 * Thử lại), KHÔNG đăng xuất. Token hỏng: api-client tự refresh; refresh hỏng / 2023 → api-client phát sự kiện, store
 * chuyển signedOut.
 */
export async function bootstrapSession(): Promise<void> {
  const auth = useAuthStore.getState();
  auth.setBootError(false);
  await useSettings.getState().hydrate();
  const tokens = await storage.loadTokens();
  if (!tokens) {
    await useSession.getState().signOut();
    return;
  }
  try {
    const account = await authApi.me();
    const profile = await authApi.myProfile();
    if (useSession.getState().status === 'loading') {
      useSession.getState().setSignedIn(account, profile.onboardingCompleted ?? false);
    }
  } catch (e) {
    if (useSession.getState().status !== 'loading') {
      return; // đã bị đăng xuất bởi sự kiện của api-client (2023, refresh hỏng)
    }
    if (isApiError(e) && (e.isNetwork || e.isServerError)) {
      auth.setBootError(true);
      return;
    }
    await useSession.getState().signOut('expired');
  }
}

export function useSessionBootstrap(): { bootError: boolean; retry: () => void } {
  const bootError = useAuthStore((s) => s.bootError);
  useEffect(() => {
    void bootstrapSession();
  }, []);
  const retry = useCallback(() => {
    void bootstrapSession();
  }, []);
  return { bootError, retry };
}

// ---------- Sau khi nhận token ----------

/**
 * Lưu token và chọn trạng thái: newAccount = true → needsOnboarding; còn lại hỏi GET /users/me (onboardingCompleted là
 * nguồn sự thật, account.profileCompleted chỉ dùng khi user-service chưa trả lời được).
 */
export async function completeSignIn(auth: AuthTokenResponse): Promise<void> {
  const tokens = { accessToken: auth.accessToken ?? '', refreshToken: auth.refreshToken ?? '' };
  const account = auth.account ?? null;
  await storage.setTokens(tokens);
  let onboarded = false;
  if (!auth.newAccount) {
    try {
      onboarded = (await authApi.myProfile()).onboardingCompleted ?? false;
    } catch {
      onboarded = account?.profileCompleted ?? false;
    }
  }
  await useSession.getState().setTokens(tokens, account, onboarded);
}

// ---------- Đăng nhập, đăng ký, OTP, mật khẩu ----------

export function useLogin() {
  return useMutation({
    mutationFn: async (body: LoginRequest) => completeSignIn(await authApi.login(body)),
  });
}

/** Trả false khi người dùng tự hủy ở màn của Google / Facebook (màn im lặng). */
export function useSocialLogin() {
  return useMutation({
    mutationFn: async (provider: SocialProvider): Promise<boolean> => {
      const token = await getSocialToken(provider);
      if (!token) {
        return false;
      }
      await completeSignIn(await authApi.social({ provider, token }));
      return true;
    },
  });
}

export function useRegister() {
  return useMutation({ mutationFn: (body: RegisterRequest) => authApi.register(body) });
}

export function useResendOtp() {
  return useMutation({
    mutationFn: ({ identifier, purpose }: { identifier: string; purpose: ResendOtpPurpose }) =>
      authApi.resendOtp({ identifier, purpose }),
  });
}

/** REGISTER: nhận token, đăng nhập luôn (→ needsOnboarding). RESET_PASSWORD: trả resetToken. */
export function useVerifyOtp() {
  return useMutation({
    mutationFn: async ({
      purpose,
      identifier,
      otp,
    }: {
      purpose: OtpPurpose;
      identifier: string;
      otp: string;
    }): Promise<{ resetToken?: string }> => {
      if (purpose === 'REGISTER') {
        await completeSignIn(await authApi.verifyRegistration({ email: identifier, otp }));
        return {};
      }
      const res = await authApi.verifyResetOtp({ identifier, otp });
      return { resetToken: res.resetToken };
    },
  });
}

export function useForgotPassword() {
  return useMutation({ mutationFn: (body: ForgotPasswordRequest) => authApi.forgotPassword(body) });
}

export function useResetPassword() {
  return useMutation({ mutationFn: (body: ResetPasswordRequest) => authApi.resetPassword(body) });
}

export function useChangePhone() {
  return useMutation({
    mutationFn: (body: ChangePhoneRequest) => authApi.changePhone(body),
    onSuccess: (account) => useSession.getState().setAccount(account),
  });
}

/** PUT /auth/password rotates the active token pair after revoking prior sessions. */
export function useChangePassword() {
  return useMutation({
    mutationFn: (body: ChangePasswordRequest) => authApi.changePassword(body),
    onSuccess: async (tokens) => {
      if (!tokens.accessToken || !tokens.refreshToken) return;
      const current = useSession.getState().account;
      await useSession
        .getState()
        .setTokens(
          { accessToken: tokens.accessToken, refreshToken: tokens.refreshToken },
          current ? { ...current, hasPassword: true } : current,
          true,
        );
    },
  });
}

export function useRequestEmailChange() {
  return useMutation({ mutationFn: (body: ChangeEmailRequest) => authApi.requestEmailChange(body) });
}

export function useConfirmEmailChange() {
  return useMutation({
    mutationFn: (body: ConfirmEmailChangeRequest) => authApi.confirmEmailChange(body),
    onSuccess: (account) => useSession.getState().setAccount(account),
  });
}

export function useLinkSocial() {
  return useMutation({
    mutationFn: (body: SocialLinkRequest) => authApi.linkSocial(body),
    onSuccess: (account) => useSession.getState().setAccount(account),
  });
}

export function useUnlinkSocial() {
  return useMutation({
    mutationFn: (provider: 'GOOGLE' | 'FACEBOOK') => authApi.unlinkSocial(provider),
    onSuccess: (account) => useSession.getState().setAccount(account),
  });
}

export function useDeleteAccount() {
  return useMutation({ mutationFn: (body: DeleteAccountRequest) => authApi.deleteAccount(body) });
}

// ---------- Đăng xuất ----------

/**
 * POST /auth/logout {refreshToken} rồi xóa token, kể cả khi gọi lỗi (APP_SPEC 1.3). Nút đặt ở giai đoạn 8.
 * Hủy push token (DELETE /notifications/push-tokens) trước khi xóa token; WebSocket /ws/social tự ngắt khi session
 * chuyển signedOut (features/notifications).
 */
export async function signOut(): Promise<void> {
  await unregisterPushToken();
  const refreshToken = storage.getRefreshToken();
  if (refreshToken) {
    try {
      await authApi.logout(refreshToken);
    } catch {
      // Bỏ qua: token vẫn bị xóa ở máy, phiên trên server tự hết hạn
    }
  }
  await signOutSocial();
  useLiveRun.getState().reset();
  await useSession.getState().signOut('manual');
}

export function useLogout() {
  return useMutation({ mutationFn: signOut });
}
