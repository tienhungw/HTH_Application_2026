package DoAn2026.AuthService.Enums;

/**
 * Thao tác admin trên trạng thái tài khoản (PATCH /admin/auth/accounts/{id}/status).
 */
public enum AccountStatusAction {
    // ACTIVE -> LOCKED, đăng xuất mọi thiết bị
    LOCK,
    // LOCKED -> ACTIVE
    UNLOCK
}
