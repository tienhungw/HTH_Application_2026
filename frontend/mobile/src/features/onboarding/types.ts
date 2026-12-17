import type { components as AuthApi } from '@/types/api/auth';
import type { components as UserApi } from '@/types/api/user';
import type { ContactErrors, HealthErrors } from '@/features/profile';

/** DTO: POST /users/me/onboarding (user-service), PUT /auth/phone (auth-service). */
export type OnboardingRequest = UserApi['schemas']['OnboardingRequest'];
export type ChangePhoneRequest = AuthApi['schemas']['ChangePhoneRequest'];
export type AccountResponse = AuthApi['schemas']['AccountResponse'];
export type SocialProvider = NonNullable<ChangePhoneRequest['socialProvider']>;

export type OnboardingStep = 'personal' | 'health' | 'contacts';

export type AvatarDraft = { uri: string; mimeType?: string | null; fileName?: string | null };

/** B1: ảnh chỉ giữ URI trên máy, upload sau khi onboarding xong. */
export type PersonalDraft = { dateOfBirth: string | null; bio: string; avatar: AvatarDraft | null };
export type PersonalField = 'dateOfBirth' | 'bio';
export type PersonalErrors = Partial<Record<PersonalField, string>>;

/** Lỗi server đã gắn vào bước / ô (1001 theo tên trường, 3004 / 3005, 3008 / 3012). */
export type StepErrors = {
  personal: PersonalErrors;
  health: HealthErrors;
  contacts: ContactErrors;
  /** Lỗi chung của danh sách liên hệ (số lượng, mặc định...). */
  contactsList: string | null;
};

export const EMPTY_STEP_ERRORS: StepErrors = { personal: {}, health: {}, contacts: {}, contactsList: null };

/** Giới hạn theo OnboardingRequest (@ValidDateOfBirth(minAge = 10, maxAge = 100), bio ≤ 500). */
export const PERSONAL_LIMITS = { minAge: 10, maxAge: 100, bioMax: 500 } as const;

/** Thứ tự bước trên thanh tiến độ "Bước x/4" (B0 số điện thoại không tính). */
export const STEP_NUMBER = { personal: 1, health: 2, contacts: 3, device: 4 } as const;
