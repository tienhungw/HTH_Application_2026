import { z } from 'zod';
import i18n from '@/lib/i18n';
import { ageOn } from '@/utils/age';
import { isVietnamPhone } from '@/utils/phone';
import { PERSONAL_LIMITS, type PersonalDraft, type PersonalErrors, type PersonalField } from './types';

/**
 * Kiểm tra từng bước onboarding trước khi cho "Tiếp tục":
 * - B0: số điện thoại (@VietnamPhone).
 * - B1: ngày sinh bắt buộc, không ở tương lai, tuổi 10–100 theo giờ Việt Nam (@ValidDateOfBirth); tiểu sử ≤ 500.
 * - B2 / B3: dùng validateHealth / validateContacts của features/profile (cùng luật với H3 / H4).
 */
const t = (key: string, options: Record<string, unknown> = {}) => i18n.t(key, options);

export { validateContacts, validateHealth } from '@/features/profile';

export const phoneSchema = z
  .string()
  .trim()
  .min(1, { error: () => t('onboarding.validation.phoneRequired') })
  .refine(isVietnamPhone, { error: () => t('onboarding.validation.phone') });

export const personalSchema = (today: string) =>
  z.object({
    dateOfBirth: z
      .string({ error: () => t('onboarding.validation.dobRequired') })
      .nullable()
      .superRefine((dob, ctx) => {
        if (!dob) {
          ctx.addIssue({ code: 'custom', message: t('onboarding.validation.dobRequired') });
          return;
        }
        if (dob > today) {
          ctx.addIssue({ code: 'custom', message: t('onboarding.validation.dobFuture') });
          return;
        }
        const age = ageOn(dob, today);
        if (age === null || age < PERSONAL_LIMITS.minAge || age > PERSONAL_LIMITS.maxAge) {
          ctx.addIssue({
            code: 'custom',
            message: t('onboarding.validation.dobAge', { min: PERSONAL_LIMITS.minAge, max: PERSONAL_LIMITS.maxAge }),
          });
        }
      }),
    bio: z.string().refine((v) => v.trim().length <= PERSONAL_LIMITS.bioMax, {
      error: () => t('onboarding.validation.bioMax', { max: PERSONAL_LIMITS.bioMax }),
    }),
  });

export function validatePersonal(draft: Pick<PersonalDraft, 'dateOfBirth' | 'bio'>, today: string): PersonalErrors {
  const result = personalSchema(today).safeParse(draft);
  const errors: PersonalErrors = {};
  if (!result.success) {
    for (const issue of result.error.issues) {
      const field = issue.path[0] as PersonalField;
      errors[field] ??= issue.message;
    }
  }
  return errors;
}
