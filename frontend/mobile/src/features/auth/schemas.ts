import { z } from 'zod';
import i18n from '@/lib/i18n';
import { isVietnamPhone } from '@/utils/phone';

/**
 * Kiểm tra form phía app, cùng luật với backend:
 * - Mật khẩu (common-lib @StrongPassword): ^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)\S{8,64}$.
 * - Số điện thoại (common-lib ContactUtils): bỏ khoảng trắng, dấu chấm, gạch; 0xxx / 84xxx / +84xxx → +84; hợp lệ khi
 *   ^\+84(3|5|7|8|9)[0-9]{8}$.
 * - Email hoặc SĐT (auth @ValidIdentifier) cho đăng nhập, quên mật khẩu.
 * Thông báo lấy qua i18n lúc kiểm tra (đổi ngôn ngữ không phải dựng lại schema).
 */
const t = (key: string, options: Record<string, unknown> = {}) => i18n.t(key, options);

export const PASSWORD_RULES = {
  length: (v: string) => v.length >= 8 && v.length <= 64,
  upper: (v: string) => /[A-Z]/.test(v),
  lower: (v: string) => /[a-z]/.test(v),
  digit: (v: string) => /\d/.test(v),
  noSpace: (v: string) => v.length === 0 || !/\s/.test(v),
} as const;
export type PasswordRule = keyof typeof PASSWORD_RULES;

const STRONG_PASSWORD = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)\S{8,64}$/;
export const isStrongPassword = (v: string) => STRONG_PASSWORD.test(v);

export { isVietnamPhone, normalizePhone } from '@/utils/phone';

const EMAIL = z.email();
export const isEmail = (v: string) => EMAIL.safeParse(v.trim()).success;
export const isIdentifier = (v: string) => isEmail(v) || isVietnamPhone(v);

const required = (fieldKey: string) =>
  z
    .string()
    .trim()
    .min(1, { error: () => t('auth.validation.required', { field: t(fieldKey).toLowerCase() }) });

const identifier = (fieldKey: string) =>
  required(fieldKey).refine(isIdentifier, { error: () => t('auth.validation.identifier') });

/**
 * Lỗi mật khẩu để hiện dưới ô (null = hợp lệ). Thiếu luật nào cũng chỉ báo một câu yêu cầu chung (cùng chữ với gợi ý
 * xám dưới ô, chỉ đổi sang đỏ); riêng khoảng trắng báo câu riêng vì gợi ý không nhắc tới.
 */
export function passwordIssue(v: string): string | null {
  if (!PASSWORD_RULES.noSpace(v)) {
    return t('auth.validation.passwordSpace');
  }
  return isStrongPassword(v) ? null : t('auth.passwordRules.hint');
}

const password = z
  .string()
  .min(1, { error: () => t('auth.validation.required', { field: t('auth.register.password').toLowerCase() }) })
  .refine(PASSWORD_RULES.noSpace, { error: () => t('auth.validation.passwordSpace') })
  .refine(isStrongPassword, { error: () => t('auth.passwordRules.hint') });

export const loginSchema = z.object({
  identifier: identifier('auth.login.identifier'),
  password: z
    .string()
    .min(1, { error: () => t('auth.validation.required', { field: t('auth.login.password').toLowerCase() }) }),
});
export type LoginForm = z.infer<typeof loginSchema>;

export const registerSchema = z
  .object({
    email: required('auth.register.email').refine(isEmail, { error: () => t('auth.validation.email') }),
    phoneNumber: required('auth.register.phone').refine(isVietnamPhone, { error: () => t('auth.validation.phone') }),
    displayName: required('auth.register.displayName').refine((v) => v.length >= 2 && v.length <= 100, {
      error: () => t('auth.validation.displayName'),
    }),
    password,
    confirmPassword: z.string().min(1, {
      error: () => t('auth.validation.required', { field: t('auth.register.confirmPassword').toLowerCase() }),
    }),
  })
  .refine((v) => v.password === v.confirmPassword, {
    path: ['confirmPassword'],
    error: () => t('auth.validation.passwordMismatch'),
  });
export type RegisterForm = z.infer<typeof registerSchema>;

export const forgotSchema = z.object({ identifier: identifier('auth.forgot.identifier') });
export type ForgotForm = z.infer<typeof forgotSchema>;

export const resetSchema = z
  .object({
    newPassword: password,
    confirmNewPassword: z.string().min(1, {
      error: () => t('auth.validation.required', { field: t('auth.reset.confirmPassword').toLowerCase() }),
    }),
  })
  .refine((v) => v.newPassword === v.confirmNewPassword, {
    path: ['confirmNewPassword'],
    error: () => t('auth.validation.passwordMismatch'),
  });
export type ResetForm = z.infer<typeof resetSchema>;

export const otpSchema = z.string().regex(/^\d{6}$/, { error: () => t('auth.validation.otp') });
