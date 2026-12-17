import { z } from 'zod';
import { HEART_CONDITION_CODE } from '@/utils/age';
import i18n from '@/lib/i18n';
import { isVietnamPhone, samePhone } from '@/utils/phone';
import {
  EMPTY_CONDITIONS,
  GENDERS,
  LIMITS,
  type ContactDraft,
  type ContactErrors,
  type ContactField,
  type HealthDraft,
  type HealthErrors,
  type HealthField,
  type HealthProfileRequest,
  type HealthProfileResponse,
} from './types';

/**
 * Kiểm tra form sức khỏe (B2 / H3) và người liên hệ khẩn cấp (B3 / H4), cùng luật với DTO user-service:
 * - HealthProfileRequest: chiều cao 80.0–250.0, cân nặng 20.0–300.0, @Digits(fraction = 1); conditionCodes ≤ 10;
 *   otherConditionNote ≤ 255; hasMedicalCondition false thì không có mã / ghi chú.
 * - EmergencyContactRequest: tên 2–100 ký tự (sau khi bỏ khoảng trắng hai đầu), SĐT @VietnamPhone, quan hệ ≤ 30.
 * - OnboardingRequest: 1–5 liên hệ. App thêm: không trùng số trong danh sách, không trùng số của chính mình (3008 / 3012),
 *   đúng một người mặc định.
 * - Ngưỡng nhịp tim (U13): trống hoặc 100–220.
 * Thông báo lấy qua i18n lúc kiểm tra.
 */
const t = (key: string, options: Record<string, unknown> = {}) => i18n.t(key, options);

const DECIMAL_1 = /^\d{1,3}([.,]\d)?$/;

/** "172" / "172.5" / "172,5" → số; sai định dạng hoặc quá 1 chữ số thập phân → null. */
export function parseDecimal(raw: string): number | null {
  const value = raw.trim();
  if (!DECIMAL_1.test(value)) {
    return null;
  }
  return Math.round(Number(value.replace(',', '.')) * 10) / 10;
}

const decimalField = (field: 'height' | 'weight', min: number, max: number) =>
  z
    .string()
    .trim()
    .min(1, { error: () => t('profile.validation.required', { field: t(`profile.health.${field}`).toLowerCase() }) })
    .refine((v) => /^\d+([.,]\d+)?$/.test(v), { error: () => t('profile.validation.number') })
    .refine((v) => DECIMAL_1.test(v), { error: () => t('profile.validation.oneDecimal') })
    .refine(
      (v) => {
        const n = parseDecimal(v);
        return n !== null && n >= min && n <= max;
      },
      { error: () => t(`profile.validation.${field}Range`, { min, max }) },
    );

export const hrThresholdSchema = z
  .string()
  .trim()
  .refine((v) => v === '' || (/^\d{1,3}$/.test(v) && Number(v) >= LIMITS.hrMin && Number(v) <= LIMITS.hrMax), {
    error: () => t('profile.validation.hrRange', { min: LIMITS.hrMin, max: LIMITS.hrMax }),
  });

/** Ngưỡng đã kiểm tra → số, hoặc null khi bỏ trống. */
export const parseHrThreshold = (raw: string): number | null => (raw.trim() === '' ? null : Number(raw.trim()));

export const conditionsSchema = z
  .object({ none: z.boolean(), codes: z.array(z.string()), other: z.boolean(), note: z.string() })
  .superRefine((v, ctx) => {
    if (!v.none && v.codes.length === 0 && !v.other) {
      ctx.addIssue({ code: 'custom', message: t('profile.validation.conditionsRequired') });
    } else if (v.codes.length > LIMITS.maxConditionCodes) {
      ctx.addIssue({
        code: 'custom',
        message: t('profile.validation.conditionsMax', { max: LIMITS.maxConditionCodes }),
      });
    } else if (!v.none && v.other && v.note.trim() === '') {
      ctx.addIssue({ code: 'custom', message: t('profile.validation.otherNoteRequired') });
    } else if (!v.none && v.other && v.note.trim().length > LIMITS.otherNoteMax) {
      ctx.addIssue({ code: 'custom', message: t('profile.validation.tooLong', { max: LIMITS.otherNoteMax }) });
    }
  });

export const healthSchema = z.object({
  gender: z.enum(GENDERS, { error: () => t('profile.validation.genderRequired') }),
  heightCm: decimalField('height', LIMITS.heightMin, LIMITS.heightMax),
  weightKg: decimalField('weight', LIMITS.weightMin, LIMITS.weightMax),
  conditions: conditionsSchema,
  hrThreshold: hrThresholdSchema,
});

export const contactSchema = z
  .object({
    contactName: z
      .string()
      .trim()
      .min(1, { error: () => t('profile.validation.required', { field: t('profile.contacts.name').toLowerCase() }) })
      .refine((v) => v.length >= LIMITS.contactNameMin && v.length <= LIMITS.contactNameMax, {
        error: () => t('profile.validation.nameLength', { min: LIMITS.contactNameMin, max: LIMITS.contactNameMax }),
      }),
    phoneNumber: z
      .string()
      .trim()
      .min(1, { error: () => t('profile.validation.required', { field: t('profile.contacts.phone').toLowerCase() }) })
      .refine(isVietnamPhone, { error: () => t('profile.validation.phone') }),
    relationship: z.string().nullable(),
    relationshipOther: z.string(),
    isDefault: z.boolean(),
  })
  .superRefine((v, ctx) => {
    if (v.relationship === 'other') {
      const text = v.relationshipOther.trim();
      if (text === '') {
        ctx.addIssue({ code: 'custom', path: ['relationship'], message: t('profile.validation.relationshipRequired') });
      } else if (text.length > LIMITS.relationshipMax) {
        ctx.addIssue({
          code: 'custom',
          path: ['relationship'],
          message: t('profile.validation.tooLong', { max: LIMITS.relationshipMax }),
        });
      }
    }
  });

/** Đánh dấu lỗi trùng số (trùng nhau / trùng số của mình) để tách khỏi lỗi định dạng. */
const CONFLICT = { conflict: true } as const;

/** Danh sách liên hệ: 1–5 người, không trùng số nhau, không trùng số của mình, đúng một người mặc định. */
export const contactsSchema = (ownPhone: string | null | undefined) =>
  z.array(contactSchema).superRefine((list, ctx) => {
    if (list.length < LIMITS.minContacts) {
      ctx.addIssue({ code: 'custom', message: t('profile.validation.contactsMin') });
    }
    if (list.length > LIMITS.maxContacts) {
      ctx.addIssue({ code: 'custom', message: t('profile.validation.contactsMax', { max: LIMITS.maxContacts }) });
    }
    list.forEach((c, i) => {
      if (samePhone(c.phoneNumber, ownPhone)) {
        ctx.addIssue({
          code: 'custom',
          path: [i, 'phoneNumber'],
          message: t('profile.validation.ownPhone'),
          params: CONFLICT,
        });
      } else if (list.slice(0, i).some((prev) => samePhone(prev.phoneNumber, c.phoneNumber))) {
        ctx.addIssue({
          code: 'custom',
          path: [i, 'phoneNumber'],
          message: t('profile.validation.duplicatePhone'),
          params: CONFLICT,
        });
      }
    });
    if (list.length > 0 && list.filter((c) => c.isDefault).length !== 1) {
      ctx.addIssue({ code: 'custom', message: t('profile.validation.oneDefault') });
    }
  });

// ---------- Nháp form ↔ DTO ----------

/**
 * Nháp form sức khỏe → HealthProfileRequest (gửi ĐẦY ĐỦ, thay thế toàn bộ):
 * "Không có" → hasMedicalCondition false, conditionCodes rỗng, không có otherConditionNote; có mã hoặc ghi chú "Khác"
 * → true. Ngưỡng nhịp tim: hrAlertThreshold (null = hệ thống tự tính).
 */
export function buildHealthRequest(draft: HealthDraft): HealthProfileRequest {
  const c = draft.conditions;
  const note = c.other ? c.note.trim() : '';
  const codes = c.none ? [] : [...c.codes];
  const hasMedicalCondition = !c.none && (codes.length > 0 || note !== '');
  const threshold = parseHrThreshold(draft.hrThreshold);
  return {
    gender: draft.gender ?? 'OTHER',
    heightCm: parseDecimal(draft.heightCm) ?? 0,
    weightKg: parseDecimal(draft.weightKg) ?? 0,
    hasMedicalCondition,
    conditionCodes: hasMedicalCondition ? codes : [],
    ...(hasMedicalCondition && note ? { otherConditionNote: note } : {}),
    // Bỏ trống → không gửi (PUT thay toàn bộ nên server lưu null): hệ thống tự tính theo tuổi / bệnh tim
    ...(threshold !== null ? { hrAlertThreshold: threshold } : {}),
  };
}

/** Nháp đang chọn bệnh tim (mã HEART) → ước tính ngưỡng theo tỉ lệ thấp hơn. */
export const draftHasHeartCondition = (draft: HealthDraft): boolean =>
  !draft.conditions.none && draft.conditions.codes.includes(HEART_CONDITION_CODE);

const decimalText = (n: number | null | undefined) =>
  n === null || n === undefined ? '' : String(n).replace('.', ',');

/** Hồ sơ sức khỏe từ server (GET /users/me) → nháp form (E2, H3). Chưa có hồ sơ → nháp trống. */
export function healthDraftFromProfile(health: HealthProfileResponse | null | undefined): HealthDraft {
  const hrThreshold = health?.hrAlertThreshold ?? null;
  if (!health) {
    return {
      gender: null,
      heightCm: '',
      weightKg: '',
      conditions: EMPTY_CONDITIONS,
      hrThreshold: hrThreshold ? String(hrThreshold) : '',
    };
  }
  const codes = (health.conditions ?? []).map((c) => c.code ?? '').filter(Boolean);
  const note = health.otherConditionNote ?? '';
  return {
    gender: health.gender ?? null,
    heightCm: decimalText(health.heightCm),
    weightKg: decimalText(health.weightKg),
    conditions: health.hasMedicalCondition
      ? { none: false, codes, other: note !== '', note }
      : { none: true, codes: [], other: false, note: '' },
    hrThreshold: hrThreshold ? String(hrThreshold) : '',
  };
}

// ---------- Đổi kết quả zod thành lỗi theo ô (form điều khiển bằng state, không dùng react-hook-form) ----------

export function validateHealth(draft: HealthDraft): HealthErrors {
  const result = healthSchema.safeParse(draft);
  const errors: HealthErrors = {};
  if (!result.success) {
    for (const issue of result.error.issues) {
      const field = issue.path[0] as HealthField;
      errors[field] ??= issue.message;
    }
  }
  return errors;
}

/**
 * rows: lỗi định dạng / bắt buộc theo dòng (chặn nút Tiếp tục). conflicts: trùng số trong danh sách hoặc trùng số của
 * mình: hiện ngay ở đúng dòng nhưng KHÔNG chặn gửi, server là nơi kiểm tra cuối (3008 / 3012 đánh dấu lại đúng dòng).
 * list: lỗi chung (số người, người mặc định).
 */
export type ContactsValidation = { rows: ContactErrors; conflicts: ContactErrors; list: string | null };

export function validateContacts(list: ContactDraft[], ownPhone: string | null | undefined): ContactsValidation {
  const result = contactsSchema(ownPhone).safeParse(list);
  const rows: ContactErrors = {};
  const conflicts: ContactErrors = {};
  let listError: string | null = null;
  if (!result.success) {
    for (const issue of result.error.issues) {
      const [index, field] = issue.path;
      if (typeof index === 'number' && typeof field === 'string') {
        const isConflict = (issue as { params?: { conflict?: boolean } }).params?.conflict === true;
        const row = ((isConflict ? conflicts : rows)[index] ??= {});
        row[field as ContactField] ??= issue.message;
      } else {
        listError ??= issue.message;
      }
    }
  }
  return { rows, conflicts, list: listError };
}

export const hasErrors = (errors: object): boolean => Object.keys(errors).length > 0;

/** Các dòng có SĐT bị trùng (dòng sau trùng dòng trước) hoặc trùng số của mình: dùng khi server trả 3008 / 3012. */
export function findPhoneConflictRows(
  list: Pick<ContactDraft, 'phoneNumber'>[],
  kind: 'duplicate' | 'own',
  ownPhone: string | null | undefined,
): number[] {
  return list
    .map((c, i) =>
      kind === 'own'
        ? samePhone(c.phoneNumber, ownPhone)
        : list.slice(0, i).some((prev) => samePhone(prev.phoneNumber, c.phoneNumber)),
    )
    .flatMap((hit, i) => (hit ? [i] : []));
}
