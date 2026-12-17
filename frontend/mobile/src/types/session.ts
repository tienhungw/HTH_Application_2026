import type { components } from '@/types/api/auth';

/** Tài khoản đang đăng nhập: đúng DTO AccountResponse của auth-service (src/types/api sinh bằng npm run gen:api). */
export type Account = components['schemas']['AccountResponse'] & {
  /** Profile fields are served by user-service /users/me, not included in auth AccountResponse. */
  displayName?: string;
  dateOfBirth?: string;
  bio?: string;
  avatarUrl?: string;
};
