import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { uploadToCloudinary, type LocalFile } from '@/lib/upload';
import { useSettings } from '@/stores/settings';
import { profileApi } from './api';
import type { EmergencyContactRequest, HealthProfileRequest, MyProfile, UpdateProfileRequest } from './types';

export const profileKeys = {
  me: ['profile', 'me'] as const,
  conditions: (language: string) => ['profile', 'medical-conditions', language] as const,
  contacts: ['profile', 'emergency-contacts'] as const,
};

export function useEmergencyContacts() {
  return useQuery({ queryKey: profileKeys.contacts, queryFn: profileApi.emergencyContacts });
}

export function useEmergencyContactMutation() {
  const client = useQueryClient();
  const refresh = () => client.invalidateQueries({ queryKey: profileKeys.contacts });
  return {
    create: useMutation({
      mutationFn: (body: EmergencyContactRequest) => profileApi.createEmergencyContact(body),
      onSuccess: refresh,
    }),
    update: useMutation({
      mutationFn: ({ id, body }: { id: number; body: EmergencyContactRequest }) =>
        profileApi.updateEmergencyContact(id, body),
      onSuccess: refresh,
    }),
    setDefault: useMutation({
      mutationFn: (id: number) => profileApi.setDefaultEmergencyContact(id),
      onSuccess: refresh,
    }),
    remove: useMutation({ mutationFn: (id: number) => profileApi.deleteEmergencyContact(id), onSuccess: refresh }),
  };
}

/** GET /users/me */
export function useMyProfile(options: { enabled?: boolean } = {}) {
  return useQuery({ queryKey: profileKeys.me, queryFn: profileApi.me, enabled: options.enabled ?? true });
}

/** GET /users/medical-conditions theo ngôn ngữ đang chọn (danh mục ít đổi: giữ 1 giờ). */
export function useMedicalConditions() {
  const language = useSettings((s) => s.language);
  return useQuery({
    queryKey: profileKeys.conditions(language),
    queryFn: profileApi.medicalConditions,
    staleTime: 60 * 60 * 1000,
  });
}

/** PATCH /users/me/profile, xong làm mới GET /users/me. */
export function useUpdateProfile() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: UpdateProfileRequest) => profileApi.updateProfile(body),
    onSuccess: (profile) => client.setQueryData(profileKeys.me, profile),
  });
}

/** PUT /users/me/health (đủ trường, giữ giới tính cũ), xong làm mới GET /users/me. */
export function useUpdateHealth() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (body: HealthProfileRequest) => profileApi.updateHealth(body),
    onSuccess: () => client.invalidateQueries({ queryKey: profileKeys.me }),
  });
}

/** Ảnh đại diện: xin chữ ký → upload thẳng Cloudinary (lib/upload) → PUT /users/me/avatar. */
export async function uploadAvatar(file: LocalFile): Promise<MyProfile> {
  const signature = await profileApi.avatarSignature();
  const uploaded = await uploadToCloudinary(signature, file);
  return profileApi.updateAvatar({ publicId: uploaded.publicId, secureUrl: uploaded.secureUrl });
}

export function useUploadAvatar() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: uploadAvatar,
    onSuccess: (profile) => client.setQueryData(profileKeys.me, profile),
  });
}

export function useDeleteAvatar() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: profileApi.deleteAvatar,
    onSuccess: (profile) => client.setQueryData(profileKeys.me, profile),
  });
}
