import { create } from 'zustand';
import { EMPTY_HEALTH, newContact, type ContactDraft, type HealthDraft } from '@/features/profile';
import { EMPTY_STEP_ERRORS, type OnboardingStep, type PersonalDraft, type StepErrors } from './types';

/**
 * Nháp onboarding B1–B3 trong bộ nhớ (không ghi xuống máy): quay lại bước trước không mất dữ liệu; chỉ gửi MỘT lần ở
 * B3. Gửi thành công thì reset(). serverErrors: lỗi server đã gắn vào ô, tự xóa khi người dùng sửa ô đó.
 */
type OnboardingState = {
  personal: PersonalDraft;
  health: HealthDraft;
  contacts: ContactDraft[];
  serverErrors: StepErrors;
  setPersonal: (patch: Partial<PersonalDraft>) => void;
  setHealth: (health: HealthDraft) => void;
  setContacts: (contacts: ContactDraft[]) => void;
  setServerErrors: (errors: Partial<StepErrors>) => void;
  /** Xóa lỗi server của một bước (khi người dùng sửa ô thuộc bước đó). */
  clearServerErrors: (step: OnboardingStep) => void;
  reset: () => void;
};

const initial = () => ({
  personal: { dateOfBirth: null, bio: '', avatar: null } as PersonalDraft,
  health: EMPTY_HEALTH,
  contacts: [newContact(true)],
  serverErrors: { ...EMPTY_STEP_ERRORS, personal: {}, health: {}, contacts: {} },
});

export const useOnboardingStore = create<OnboardingState>((set) => ({
  ...initial(),
  setPersonal: (patch) => set((s) => ({ personal: { ...s.personal, ...patch } })),
  setHealth: (health) => set({ health }),
  setContacts: (contacts) => set({ contacts }),
  setServerErrors: (errors) => set((s) => ({ serverErrors: { ...s.serverErrors, ...errors } })),
  clearServerErrors: (step) =>
    set((s) => ({
      serverErrors:
        step === 'contacts'
          ? { ...s.serverErrors, contacts: {}, contactsList: null }
          : { ...s.serverErrors, [step]: {} },
    })),
  reset: () => set(initial()),
}));
