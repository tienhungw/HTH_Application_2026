import type { SessionStatus } from '@/stores/session';
import type { Account } from '@/types/session';

/**
 * Gác điều hướng theo phiên (APP_SPEC 1.3, mục 4). Hàm thuần để test; _layout gọi mỗi khi status / route đổi.
 * - signedOut → (auth)/welcome (được ở các màn auth khác, trừ onboarding).
 * - Tài khoản chưa có SĐT (đăng ký bằng Google/Facebook) → onboarding/phone (B0), trước mọi bước khác.
 * - needsOnboarding → onboarding/personal (B1); đang ở trong luồng onboarding thì để yên (B1 → B2 → B3).
 * - signedIn → (tabs). Riêng onboarding/contacts → device được ở lại: B3 vừa gửi onboarding thành công (session đã
 *   signedIn) và đang chuyển sang B4 ghép thiết bị.
 * Trả về đường dẫn cần chuyển tới, hoặc null nếu đang đúng chỗ.
 */
export const ONBOARDING_ROUTES = {
  phone: '/(auth)/onboarding/phone',
  personal: '/(auth)/onboarding/personal',
  health: '/(auth)/onboarding/health',
  contacts: '/(auth)/onboarding/contacts',
  device: '/(auth)/onboarding/device',
} as const;

export type GateInput = {
  status: SessionStatus;
  account: Pick<Account, 'phoneNumber'> | null;
  segments: readonly string[];
};

export function needsPhone(account: Pick<Account, 'phoneNumber'> | null): boolean {
  return account !== null && !account.phoneNumber;
}

export function resolveSessionRedirect({ status, account, segments }: GateInput): string | null {
  const [group, child, step] = segments;
  const inAuth = group === '(auth)';
  const inOnboarding = inAuth && child === 'onboarding';

  if (status === 'loading') {
    return null;
  }
  if (status === 'signedOut') {
    return !inAuth || inOnboarding ? '/(auth)/welcome' : null;
  }
  if (needsPhone(account)) {
    return inOnboarding && step === 'phone' ? null : ONBOARDING_ROUTES.phone;
  }
  if (status === 'needsOnboarding') {
    return inOnboarding && step !== undefined && step !== 'phone' && step !== 'device'
      ? null
      : ONBOARDING_ROUTES.personal;
  }
  // signedIn
  if (inOnboarding && (step === 'device' || step === 'contacts')) {
    return null;
  }
  return inAuth || group === undefined ? '/(tabs)' : null;
}
