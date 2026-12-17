import { api } from '@/lib/api-client';
import type {
  AvatarSignature,
  HealthProfileRequest,
  HealthProfileResponse,
  EmergencyContactRequest,
  EmergencyContactResponse,
  MedicalCondition,
  MyProfile,
  UpdateAvatarRequest,
  UpdateProfileRequest,
} from './types';

/** user-service: hồ sơ của tôi, danh mục bệnh lý, ảnh đại diện. */
const USERS = '/api/v1/users';

export const profileApi = {
  /** GET /users/me */
  me: () => api.get<MyProfile>(`${USERS}/me`),

  /** PATCH /users/me/profile: chỉ gửi trường đổi (ngày sinh, tên, tiểu sử, ngôn ngữ). */
  updateProfile: (body: UpdateProfileRequest) => api.patch<MyProfile>(`${USERS}/me/profile`, body),

  /**
   * PUT /users/me/health: gửi ĐẦY ĐỦ HealthProfileRequest (kể cả hrAlertThreshold: số người dùng đặt, null = hệ thống
   * tự tính theo tuổi / bệnh tim). Giới tính chỉ đọc sau onboarding (D1): luôn gửi lại giới tính cũ, đổi → 409 3017
   * GENDER_LOCKED.
   */
  updateHealth: (body: HealthProfileRequest) => api.put<HealthProfileResponse>(`${USERS}/me/health`, body),

  /** GET /users/medical-conditions: tên đã dịch theo Accept-Language. */
  medicalConditions: () => api.get<MedicalCondition[]>(`${USERS}/medical-conditions`),

  /** POST /users/me/avatar/signature: chữ ký upload Cloudinary (kèm transformation tự cắt ảnh). */
  avatarSignature: () => api.post<AvatarSignature>(`${USERS}/me/avatar/signature`),

  /** PUT /users/me/avatar {publicId, secureUrl} */
  updateAvatar: (body: UpdateAvatarRequest) => api.put<MyProfile>(`${USERS}/me/avatar`, body),
  deleteAvatar: () => api.delete<MyProfile>(`${USERS}/me/avatar`),

  /** GET /users/me/emergency-contacts */
  emergencyContacts: () => api.get<EmergencyContactResponse[]>(`${USERS}/me/emergency-contacts`),
  /** POST /users/me/emergency-contacts */
  createEmergencyContact: (body: EmergencyContactRequest) =>
    api.post<EmergencyContactResponse>(`${USERS}/me/emergency-contacts`, body),
  /** PUT /users/me/emergency-contacts/{contactId} */
  updateEmergencyContact: (id: number, body: EmergencyContactRequest) =>
    api.put<EmergencyContactResponse>(`${USERS}/me/emergency-contacts/${id}`, body),
  /** PATCH /users/me/emergency-contacts/{contactId}/default */
  setDefaultEmergencyContact: (id: number) =>
    api.patch<EmergencyContactResponse>(`${USERS}/me/emergency-contacts/${id}/default`),
  /** DELETE /users/me/emergency-contacts/{contactId} */
  deleteEmergencyContact: (id: number) => api.delete<void>(`${USERS}/me/emergency-contacts/${id}`),
};
