import type { components } from '@/types/api/user';

type S = components['schemas'];

/** DTO user-service (src/types/api/user.ts, sinh bằng npm run gen:api). */
export type MyProfile = S['MyProfileResponse'];
export type MedicalCondition = S['MedicalConditionResponse'];
export type HealthProfileRequest = S['HealthProfileRequest'];
export type EmergencyContactRequest = S['EmergencyContactRequest'];
export type EmergencyContactResponse = S['EmergencyContactResponse'];
export type AvatarSignature = S['AvatarUploadSignatureResponse'];
export type UpdateAvatarRequest = S['UpdateAvatarRequest'];
export type UpdateProfileRequest = S['UpdateProfileRequest'];
export type HealthProfileResponse = S['HealthProfileResponse'];

export type Gender = HealthProfileRequest['gender'];
export const GENDERS = ['MALE', 'FEMALE', 'OTHER'] as const satisfies readonly Gender[];

/** Giới hạn theo DTO (HealthProfileRequest, EmergencyContactRequest, OnboardingRequest) và APP_SPEC U13, D7. */
export const LIMITS = {
  heightMin: 80,
  heightMax: 250,
  weightMin: 20,
  weightMax: 300,
  hrMin: 100,
  hrMax: 220,
  maxConditionCodes: 10,
  otherNoteMax: 255,
  contactNameMin: 2,
  contactNameMax: 100,
  relationshipMax: 30,
  minContacts: 1,
  maxContacts: 5,
} as const;

/**
 * Lựa chọn tiền sử bệnh trên màn (B2, H3). "Không có" và "Khác" không phải dòng của GET /users/medical-conditions
 * (V2__seed_medical_conditions.sql): "Không có" = hasMedicalCondition false, "Khác" = otherConditionNote.
 */
export type ConditionSelection = { none: boolean; codes: string[]; other: boolean; note: string };
export const EMPTY_CONDITIONS: ConditionSelection = { none: false, codes: [], other: false, note: '' };

/** Nháp form sức khỏe: số giữ dạng chuỗi như người dùng gõ (nhận cả dấu phẩy). */
export type HealthDraft = {
  gender: Gender | null;
  heightCm: string;
  weightKg: string;
  conditions: ConditionSelection;
  /** U13, không bắt buộc. Backend CHƯA có trường này: không gửi lên server. */
  hrThreshold: string;
};
export const EMPTY_HEALTH: HealthDraft = {
  gender: null,
  heightCm: '',
  weightKg: '',
  conditions: EMPTY_CONDITIONS,
  hrThreshold: '',
};

/** Mối quan hệ (B3): gửi lên server là nhãn đã dịch (chuỗi ≤ 30 ký tự); "other" thì gửi chữ người dùng nhập. */
export const RELATIONSHIPS = ['father', 'mother', 'spouse', 'sibling', 'friend', 'other'] as const;
export type Relationship = (typeof RELATIONSHIPS)[number];

export type ContactDraft = {
  /** Khóa ổn định cho danh sách (không gửi lên server). */
  key: string;
  contactName: string;
  phoneNumber: string;
  relationship: Relationship | null;
  relationshipOther: string;
  isDefault: boolean;
};

export type ContactField = 'contactName' | 'phoneNumber' | 'relationship';
/** Lỗi theo dòng: chỉ số dòng → trường → thông báo. */
export type ContactErrors = Record<number, Partial<Record<ContactField, string>>>;

export type HealthField = 'gender' | 'heightCm' | 'weightKg' | 'conditions' | 'hrThreshold';
export type HealthErrors = Partial<Record<HealthField, string>>;

/** Mã lỗi user-service (UserErrorCode, dải 3xxx) app cần xử lý riêng. */
export const UserError = {
  ONBOARDING_ALREADY_COMPLETED: 3002,
  ONBOARDING_REQUIRED: 3003,
  MEDICAL_CONDITION_INVALID: 3004,
  MEDICAL_CONDITION_INCONSISTENT: 3005,
  EMERGENCY_CONTACT_LIMIT_EXCEEDED: 3007,
  EMERGENCY_CONTACT_DUPLICATE_PHONE: 3008,
  EMERGENCY_CONTACT_DEFAULT_INVALID: 3009,
  EMERGENCY_CONTACT_SAME_AS_OWN_PHONE: 3012,
  INVALID_AVATAR: 3013,
  /** PUT /users/me/health đổi giới tính (D1). Không xảy ra nếu gửi lại đúng giới tính cũ. */
  GENDER_LOCKED: 3017,
} as const;
