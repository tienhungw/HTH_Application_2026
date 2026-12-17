// Những gì route (src/app) và feature khác được dùng từ feature này
export { ProfileScreen } from './screens/ProfileScreen';
export { HealthScreen } from './screens/HealthScreen';
export { ContactsScreen, EmergencyContactsSection } from './screens/ContactsScreen';
export { AccountInfoScreen } from './screens/AccountInfoScreen';
export { ManageAccountScreen, PrivacyScreen, SupportScreen, TermsScreen } from './screens/SettingsPages';
export { SettingsScreen } from './screens/SettingsScreen';
export { PersonalInfoSheet, buildProfilePatch } from './components/PersonalInfoSheet';
export { ChangePasswordSheet, buildChangePasswordRequest } from './components/ChangePasswordSheet';
export { AvatarActionsSheet } from './components/AvatarActionsSheet';
export { RunnerOverview, EmptyState as RunnerEmptyState } from './components/RunnerOverview';
export { ActivityCard } from './components/ActivityCard';

// Form dùng chung B2 / B3 (onboarding) và H2 / H3 / H4 (giai đoạn 9)
export { HealthForm, type HealthFormProps } from './components/HealthForm';
export {
  EmergencyContactsForm,
  addContact,
  ensureOneDefault,
  newContact,
  removeContact,
  setDefaultContact,
  type EmergencyContactsFormProps,
} from './components/EmergencyContactsForm';
export {
  MedicalConditionPicker,
  toggleCode,
  toggleNone,
  toggleOther,
  type MedicalConditionPickerProps,
} from './components/MedicalConditionPicker';
export { GenderPicker, type GenderPickerProps } from './components/GenderPicker';

export {
  buildHealthRequest,
  draftHasHeartCondition,
  healthDraftFromProfile,
  findPhoneConflictRows,
  hasErrors,
  parseDecimal,
  parseHrThreshold,
  validateContacts,
  validateHealth,
  type ContactsValidation,
} from './schemas';
export {
  profileKeys,
  useEmergencyContactMutation,
  useEmergencyContacts,
  useDeleteAvatar,
  uploadAvatar,
  useMedicalConditions,
  useMyProfile,
  useUpdateHealth,
  useUpdateProfile,
  useUploadAvatar,
} from './hooks';
export {
  EMPTY_CONDITIONS,
  EMPTY_HEALTH,
  GENDERS,
  LIMITS,
  RELATIONSHIPS,
  UserError,
  type ConditionSelection,
  type ContactDraft,
  type ContactErrors,
  type ContactField,
  type EmergencyContactRequest,
  type EmergencyContactResponse,
  type Gender,
  type HealthDraft,
  type HealthErrors,
  type HealthField,
  type HealthProfileRequest,
  type HealthProfileResponse,
  type MedicalCondition,
  type MyProfile,
  type Relationship,
} from './types';
