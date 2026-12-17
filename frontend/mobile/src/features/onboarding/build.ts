import {
  buildHealthRequest,
  type ContactDraft,
  type ContactField,
  type HealthDraft,
  type HealthField,
  type Relationship,
} from '@/features/profile';
import {
  EMPTY_STEP_ERRORS,
  type OnboardingRequest,
  type OnboardingStep,
  type PersonalDraft,
  type StepErrors,
} from './types';

/**
 * Dựng body POST /users/me/onboarding đúng OnboardingRequest:
 * - dateOfBirth "YYYY-MM-DD"; bio bỏ trống thì không gửi.
 * - health.heightCm / weightKg là số, 1 chữ số thập phân (nhận cả dấu phẩy khi nhập).
 * - "Không có" → hasMedicalCondition = false, conditionCodes = [], KHÔNG có otherConditionNote.
 *   Có mã hoặc có ghi chú "Khác" → hasMedicalCondition = true.
 * - health.hrAlertThreshold: ngưỡng người dùng nhập; bỏ trống → null (hệ thống tự tính theo tuổi / bệnh tim).
 * - Liên hệ: relationship là nhãn đã dịch (hoặc chữ tự nhập khi chọn "Khác"); isDefault đúng một người.
 */
export type OnboardingDraft = {
  personal: Pick<PersonalDraft, 'dateOfBirth' | 'bio'>;
  health: HealthDraft;
  contacts: ContactDraft[];
};

export function buildOnboardingRequest(
  draft: OnboardingDraft,
  relationshipLabel: (relationship: Relationship) => string,
): OnboardingRequest {
  const { personal, health, contacts } = draft;
  const bio = personal.bio.trim();

  return {
    dateOfBirth: personal.dateOfBirth ?? '',
    ...(bio ? { bio } : {}),
    health: buildHealthRequest(health),
    emergencyContacts: contacts.map((contact) => {
      const relationship =
        contact.relationship === 'other'
          ? contact.relationshipOther.trim()
          : contact.relationship
            ? relationshipLabel(contact.relationship)
            : '';
      return {
        contactName: contact.contactName.trim(),
        phoneNumber: contact.phoneNumber.trim(),
        ...(relationship ? { relationship } : {}),
        isDefault: contact.isDefault,
      };
    }),
  };
}

// ---------- Lỗi 1001 theo tên trường → bước và ô ----------

const HEALTH_FIELDS: Record<string, HealthField> = {
  gender: 'gender',
  heightCm: 'heightCm',
  weightKg: 'weightKg',
  hasMedicalCondition: 'conditions',
  conditionCodes: 'conditions',
  otherConditionNote: 'conditions',
};

const CONTACT_FIELDS: Record<string, ContactField> = {
  contactName: 'contactName',
  phoneNumber: 'phoneNumber',
  relationship: 'relationship',
};

export type MappedFieldErrors = StepErrors & {
  /** Bước sớm nhất có lỗi (để quay về), null nếu không gắn được ô nào. */
  step: OnboardingStep | null;
  /** Lỗi không thuộc ô nào (hiện dưới form B3). */
  general: string[];
};

const STEP_ORDER: OnboardingStep[] = ['personal', 'health', 'contacts'];

/**
 * fieldErrors của 1001 (Spring: "dateOfBirth", "health.heightCm", "health.conditionCodes[0]",
 * "emergencyContacts[2].phoneNumber", "emergencyContacts") → bước, ô, dòng.
 */
export function mapOnboardingFieldErrors(fieldErrors: Record<string, string>): MappedFieldErrors {
  const out: MappedFieldErrors = {
    ...EMPTY_STEP_ERRORS,
    personal: {},
    health: {},
    contacts: {},
    step: null,
    general: [],
  };
  const steps = new Set<OnboardingStep>();

  for (const [path, message] of Object.entries(fieldErrors)) {
    if (path === 'dateOfBirth' || path === 'bio') {
      out.personal[path] ??= message;
      steps.add('personal');
      continue;
    }
    const health = /^health\.([A-Za-z]+)/.exec(path);
    if (health) {
      const field = HEALTH_FIELDS[health[1] ?? ''];
      if (field) {
        out.health[field] ??= message;
      } else {
        out.health.conditions ??= message;
      }
      steps.add('health');
      continue;
    }
    if (path === 'health') {
      out.health.gender ??= message;
      steps.add('health');
      continue;
    }
    const contact = /^emergencyContacts\[(\d+)\](?:\.([A-Za-z]+))?/.exec(path);
    if (contact) {
      const index = Number(contact[1]);
      const field = CONTACT_FIELDS[contact[2] ?? ''] ?? 'contactName';
      const row = (out.contacts[index] ??= {});
      row[field] ??= message;
      steps.add('contacts');
      continue;
    }
    if (path.startsWith('emergencyContacts')) {
      out.contactsList ??= message;
      steps.add('contacts');
      continue;
    }
    out.general.push(message);
  }
  out.step = STEP_ORDER.find((s) => steps.has(s)) ?? null;
  return out;
}
