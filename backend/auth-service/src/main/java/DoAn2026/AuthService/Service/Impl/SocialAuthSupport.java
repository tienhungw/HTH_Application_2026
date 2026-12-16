package DoAn2026.AuthService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Client.SocialProfile;
import DoAn2026.AuthService.Client.SocialTokenVerifier;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Entity.AccountIdentity;
import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.AuthService.Repository.AccountIdentityRepository;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Utils.ContactUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Phần dùng chung của đăng nhập mạng xã hội cho AuthServiceImpl (đăng nhập/đăng ký) và AccountServiceImpl (liên kết,
 * gỡ liên kết, xác nhận thao tác nhạy cảm khi tài khoản chưa có mật khẩu). Chỉ dùng trong gói này.
 */
@Component
class SocialAuthSupport {

    private final Map<SocialProvider, SocialTokenVerifier> verifiers = new EnumMap<>(SocialProvider.class);
    private final AccountIdentityRepository identityRepository;

    SocialAuthSupport(List<SocialTokenVerifier> verifiers, AccountIdentityRepository identityRepository) {
        verifiers.forEach(v -> this.verifiers.put(v.provider(), v));
        this.identityRepository = identityRepository;
    }

    /**
     * Kiểm tra token với nhà cung cấp. Email trả về đã được chuẩn hóa (chữ thường) để so với accounts.email.
     */
    SocialProfile verify(SocialProvider provider, String token) {
        SocialTokenVerifier verifier = verifiers.get(provider);
        if (verifier == null || !verifier.isEnabled()) {
            throw new AppException(AuthErrorCode.SOCIAL_PROVIDER_DISABLED);
        }
        SocialProfile profile = verifier.verify(token);
        if (profile.getEmail() != null && !profile.getEmail().isBlank()) {
            profile.setEmail(ContactUtils.normalizeEmail(profile.getEmail()));
        } else {
            profile.setEmail(null);
        }
        return profile;
    }

    /**
     * Ghi liên kết. Hai request cùng lúc liên kết một tài khoản Google/Facebook: unique index chặn, trả
     * SOCIAL_IDENTITY_IN_USE.
     */
    AccountIdentity link(Account account, SocialProfile profile) {
        AccountIdentity identity = AccountIdentity.builder()
                .account(account)
                .provider(profile.getProvider())
                .providerUserId(profile.getProviderUserId())
                .email(profile.getEmail())
                .linkedAt(TimeUtils.now())
                .build();
        try {
            identity = identityRepository.saveAndFlush(identity);
        } catch (DataIntegrityViolationException e) {
            throw new AppException(AuthErrorCode.SOCIAL_IDENTITY_IN_USE);
        }
        // Giữ danh sách trong bộ nhớ khớp database để response trả đúng linkedProviders
        account.getIdentities().add(identity);
        return identity;
    }

    /**
     * Tài khoản chưa có mật khẩu xác nhận thao tác nhạy cảm bằng token mới của nhà cung cấp đã liên kết:
     * token phải hợp lệ và thuộc đúng tài khoản Google/Facebook đã gắn với tài khoản này.
     */
    void reauthenticate(Account account, SocialProvider provider, String token) {
        if (provider == null || token == null || token.isBlank()) {
            throw new AppException(AuthErrorCode.REAUTHENTICATION_REQUIRED);
        }
        AccountIdentity identity = identityRepository.findByAccountIdAndProvider(account.getId(), provider)
                .orElseThrow(() -> new AppException(AuthErrorCode.SOCIAL_PROVIDER_NOT_LINKED));
        SocialProfile profile = verify(provider, token);
        if (!identity.getProviderUserId().equals(profile.getProviderUserId())) {
            throw new AppException(AuthErrorCode.SOCIAL_IDENTITY_MISMATCH);
        }
    }
}
