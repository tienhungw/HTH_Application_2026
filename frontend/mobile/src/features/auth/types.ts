import type { components as AuthSchemas } from '@/types/api/auth';
import type { components as UserSchemas } from '@/types/api/user';

/** Kiểu dữ liệu của phần đăng nhập: lấy đúng DTO backend (src/types/api sinh từ Swagger). */
type Auth = AuthSchemas['schemas'];

export type AccountResponse = Auth['AccountResponse'];
export type AuthTokenResponse = Auth['AuthTokenResponse'];
export type LoginRequest = Auth['LoginRequest'];
export type SocialLoginRequest = Auth['SocialLoginRequest'];
export type RegisterRequest = Auth['RegisterRequest'];
export type RegisterResponse = Auth['RegisterResponse'];
export type VerifyRegistrationRequest = Auth['VerifyRegistrationRequest'];
export type ResendOtpRequest = Auth['ResendOtpRequest'];
export type ForgotPasswordRequest = Auth['ForgotPasswordRequest'];
export type VerifyResetOtpRequest = Auth['VerifyResetOtpRequest'];
export type ResetPasswordRequest = Auth['ResetPasswordRequest'];
export type ChangePasswordRequest = Auth['ChangePasswordRequest'];
export type ChangePhoneRequest = Auth['ChangePhoneRequest'];
export type ChangeEmailRequest = Auth['ChangeEmailRequest'];
export type ConfirmEmailChangeRequest = Auth['ConfirmEmailChangeRequest'];
export type SocialLinkRequest = Auth['SocialLinkRequest'];
export type DeleteAccountRequest = Auth['DeleteAccountRequest'];
export type OtpSentResponse = Auth['OtpSentResponse'];
export type ResetTokenResponse = Auth['ResetTokenResponse'];
export type MyProfileResponse = UserSchemas['schemas']['MyProfileResponse'];

export type SocialProvider = SocialLoginRequest['provider'];

/** Mục đích của màn OTP (A4 / A6). */
export type OtpPurpose = Extract<ResendOtpRequest['purpose'], 'REGISTER' | 'RESET_PASSWORD'>;
export type ResendOtpPurpose = ResendOtpRequest['purpose'];

/** Tham số route verify-otp (chuỗi vì đi qua URL). */
export type VerifyOtpParams = {
  purpose: OtpPurpose;
  /** REGISTER: email; RESET_PASSWORD: email hoặc số điện thoại người dùng đã nhập. */
  identifier: string;
  maskedEmail?: string;
  /** Giây phải chờ trước khi được gửi lại (OtpSentResponse.resendAvailableInSeconds). */
  resendIn?: string;
  /** Giây mã còn hiệu lực (OtpSentResponse.otpExpiresInSeconds). */
  expiresIn?: string;
};

/** Mã lỗi auth-service (backend AuthErrorCode) dùng ở các màn A1–A7. */
export const AuthError = {
  EMAIL_ALREADY_EXISTS: 2001,
  PHONE_ALREADY_EXISTS: 2002,
  INVALID_CREDENTIALS: 2003,
  ACCOUNT_NOT_VERIFIED: 2004,
  ACCOUNT_LOCKED: 2005,
  LOGIN_TEMPORARILY_LOCKED: 2006,
  OTP_INVALID: 2007,
  OTP_EXPIRED_OR_NOT_FOUND: 2008,
  OTP_TOO_MANY_ATTEMPTS: 2009,
  OTP_RESEND_TOO_SOON: 2010,
  RESET_TOKEN_INVALID: 2012,
  PASSWORD_CONFIRMATION_MISMATCH: 2013,
  ACCOUNT_ALREADY_VERIFIED: 2017,
  SOCIAL_PROVIDER_DISABLED: 2024,
} as const;
