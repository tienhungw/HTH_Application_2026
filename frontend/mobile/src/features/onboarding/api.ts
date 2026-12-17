import { api } from '@/lib/api-client';
import type { MyProfile } from '@/features/profile';
import type { AccountResponse, ChangePhoneRequest, OnboardingRequest } from './types';

export const onboardingApi = {
  /** POST /users/me/onboarding: gửi MỘT lần ở B3 (dateOfBirth, bio, health, emergencyContacts). */
  submit: (body: OnboardingRequest) => api.post<MyProfile>('/api/v1/users/me/onboarding', body),

  /**
   * PUT /auth/phone (B0): tài khoản Google / Facebook chưa có mật khẩu gửi socialProvider + socialToken MỚI lấy từ SDK
   * thay cho mật khẩu (ChangePhoneRequest).
   */
  changePhone: (body: ChangePhoneRequest) => api.put<AccountResponse>('/api/v1/auth/phone', body),
};
