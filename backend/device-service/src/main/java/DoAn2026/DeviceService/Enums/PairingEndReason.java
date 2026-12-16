package DoAn2026.DeviceService.Enums;

/**
 * Lý do một ghép thiết bị - tài khoản kết thúc (device_pairings.unpaired_reason).
 */
public enum PairingEndReason {
    USER_REQUEST,
    ADMIN_REQUEST,
    ACCOUNT_DELETED,
    // Thiết bị bị vô hiệu hóa: gỡ mọi ghép (giống hành vi cũ gỡ chủ khi vô hiệu hóa)
    DEVICE_DISABLED
}
