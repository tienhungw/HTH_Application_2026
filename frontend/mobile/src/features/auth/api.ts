import { api } from '@/lib/api-client';
import type {
  AccountResponse,
  AuthTokenResponse,
  ChangePasswordRequest,
  ChangePhoneRequest,
  ChangeEmailRequest,
  ConfirmEmailChangeRequest,
  DeleteAccountRequest,
  ForgotPasswordRequest,
  LoginRequest,
  MyProfileResponse,
  OtpSentResponse,
  RegisterRequest,
  RegisterResponse,
  ResendOtpRequest,
  ResetPasswordRequest,
  ResetTokenResponse,
  SocialLoginRequest,
  SocialLinkRequest,
  VerifyRegistrationRequest,
  VerifyResetOtpRequest,
} from './types';

/**
 * Gọi auth-service / user-service. Đường dẫn và tên trường đúng Swagger (src/types/api/auth.ts, user.ts).
 * Các API không cần đăng nhập gửi skipAuth: không gắn token cũ, 401 ở đây không kích hoạt refresh.
 */
const anonymous = { skipAuth: true } as const;

export const authApi = {
  me: () => api.get<AccountResponse>('/api/v1/auth/me'),
  myProfile: () => api.get<MyProfileResponse>('/api/v1/users/me'),

  login: (body: LoginRequest) => api.post<AuthTokenResponse>('/api/v1/auth/login', body, anonymous),
  social: (body: SocialLoginRequest) => api.post<AuthTokenResponse>('/api/v1/auth/social', body, anonymous),
  register: (body: RegisterRequest) => api.post<RegisterResponse>('/api/v1/auth/register', body, anonymous),
  verifyRegistration: (body: VerifyRegistrationRequest) =>
    api.post<AuthTokenResponse>('/api/v1/auth/register/verify', body, anonymous),
  resendOtp: (body: ResendOtpRequest) => api.post<OtpSentResponse>('/api/v1/auth/otp/resend', body, anonymous),
  forgotPassword: (body: ForgotPasswordRequest) =>
    api.post<OtpSentResponse>('/api/v1/auth/password/forgot', body, anonymous),
  verifyResetOtp: (body: VerifyResetOtpRequest) =>
    api.post<ResetTokenResponse>('/api/v1/auth/password/forgot/verify', body, anonymous),
  resetPassword: (body: ResetPasswordRequest) => api.post<null>('/api/v1/auth/password/reset', body, anonymous),
  logout: (refreshToken: string) => api.post<null>('/api/v1/auth/logout', { refreshToken }, anonymous),
  changePassword: (body: ChangePasswordRequest) => api.put<AuthTokenResponse>('/api/v1/auth/password', body),
  changePhone: (body: ChangePhoneRequest) => api.put<AccountResponse>('/api/v1/auth/phone', body),
  requestEmailChange: (body: ChangeEmailRequest) =>
    api.post<OtpSentResponse>('/api/v1/auth/email/change-request', body),
  confirmEmailChange: (body: ConfirmEmailChangeRequest) =>
    api.post<AccountResponse>('/api/v1/auth/email/change-confirm', body),
  linkSocial: (body: SocialLinkRequest) => api.post<AccountResponse>('/api/v1/auth/social/link', body),
  unlinkSocial: (provider: 'GOOGLE' | 'FACEBOOK') => api.delete<AccountResponse>(`/api/v1/auth/social/${provider}`),
  deleteAccount: (body: DeleteAccountRequest) => api.delete<void>('/api/v1/auth/account', { data: body }),
};
