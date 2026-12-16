package DoAn2026.AuthService.Mapper;

import DoAn2026.AuthService.Dto.Response.AccountResponse;
import DoAn2026.AuthService.Dto.Response.AccountStatusLogResponse;
import DoAn2026.AuthService.Dto.Response.AdminAccountResponse;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Entity.AccountStatusLog;

/**
 * Đổi entity sang DTO để controller không bao giờ trả entity ra ngoài (tránh lộ passwordHash).
 */
public final class AccountMapper {
    private AccountMapper() {}

    public static AccountResponse toResponse(Account account) {
        return AccountResponse.builder()
                .id(account.getId())
                .email(account.getEmail())
                .phoneNumber(account.getPhoneNumber())
                .role(account.getRole())
                .status(account.getStatus())
                .profileCompleted(account.isProfileCompleted())
                .emailVerifiedAt(account.getEmailVerifiedAt())
                .createdAt(account.getCreatedAt())
                .linkedProviders(account.linkedProviders())
                .hasPassword(account.hasPassword())
                .build();
    }

    public static AdminAccountResponse toAdminResponse(Account account) {
        return AdminAccountResponse.builder()
                .id(account.getId())
                .email(account.getEmail())
                .phoneNumber(account.getPhoneNumber())
                .role(account.getRole())
                .status(account.getStatus())
                .profileCompleted(account.isProfileCompleted())
                .emailVerifiedAt(account.getEmailVerifiedAt())
                .createdAt(account.getCreatedAt())
                .lastLoginAt(account.getLastLoginAt())
                .loginLockedUntil(account.getLoginLockedUntil())
                .failedLoginCount(account.getFailedLoginCount())
                .linkedProviders(account.linkedProviders())
                .hasPassword(account.hasPassword())
                .build();
    }

    public static AccountStatusLogResponse toLogResponse(AccountStatusLog log) {
        return AccountStatusLogResponse.builder()
                .id(log.getId())
                .fromStatus(log.getFromStatus())
                .toStatus(log.getToStatus())
                .reason(log.getReason())
                .performedBy(log.getPerformedBy())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
