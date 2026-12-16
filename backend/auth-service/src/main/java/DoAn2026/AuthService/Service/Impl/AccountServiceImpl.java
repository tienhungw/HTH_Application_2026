package DoAn2026.AuthService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Client.SocialProfile;
import DoAn2026.AuthService.Configuration.AuthProperties.OtpProperties;
import DoAn2026.AuthService.Dto.Request.ChangeEmailRequest;
import DoAn2026.AuthService.Dto.Request.ChangePasswordRequest;
import DoAn2026.AuthService.Dto.Request.ChangePhoneRequest;
import DoAn2026.AuthService.Dto.Request.ConfirmEmailChangeRequest;
import DoAn2026.AuthService.Dto.Request.DeleteAccountRequest;
import DoAn2026.AuthService.Dto.Request.LogoutRequest;
import DoAn2026.AuthService.Dto.Request.SocialLinkRequest;
import DoAn2026.AuthService.Dto.Response.AccountResponse;
import DoAn2026.AuthService.Dto.Response.AuthTokenResponse;
import DoAn2026.AuthService.Dto.Response.OtpSentResponse;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Entity.AccountIdentity;
import DoAn2026.AuthService.Enums.LoginMethod;
import DoAn2026.AuthService.Enums.OtpPurpose;
import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.AuthService.Event.AuthEventPublisher;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.AuthService.Mapper.AccountMapper;
import DoAn2026.AuthService.Repository.AccountIdentityRepository;
import DoAn2026.AuthService.Repository.AccountRepository;
import DoAn2026.AuthService.Service.AccountService;
import DoAn2026.AuthService.Service.AccountStatusService;
import DoAn2026.AuthService.Service.OtpService;
import DoAn2026.AuthService.Service.SessionService;
import DoAn2026.AuthService.Service.TokenService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.FieldValidationException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.ContactUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;
    private final TokenService tokenService;
    private final OtpService otpService;
    private final AccountStatusService accountStatusService;
    private final AuthEventPublisher eventPublisher;
    private final StringRedisTemplate redis;
    private final OtpProperties otpProperties;
    private final AccountIdentityRepository identityRepository;
    private final SocialAuthSupport socialAuth;

    /**
     * Chặn access token đang dùng (Gateway kiểm tra blacklist) và xóa refresh token của thiết bị này.
     * Refresh token không thuộc người dùng hiện tại thì bỏ qua: không cho phép đăng xuất hộ người khác.
     */
    @Override
    public void logout(String authorizationHeader, LogoutRequest request) {
        String userId = SecurityUtils.getCurrentUserId();

        if (authorizationHeader != null && authorizationHeader.startsWith(ApiConstants.BEARER_PREFIX)) {
            tokenService.parse(authorizationHeader.substring(ApiConstants.BEARER_PREFIX.length()))
                    .filter(c -> ApiConstants.TOKEN_TYPE_ACCESS.equals(c.getTokenType()))
                    .filter(c -> userId.equals(c.getSubject()))
                    .ifPresent(tokenService::blacklistAccessToken);
        }

        tokenService.parse(request.getRefreshToken())
                .filter(c -> ApiConstants.TOKEN_TYPE_REFRESH.equals(c.getTokenType()))
                .ifPresent(c -> tokenService.revokeRefreshToken(c.getJti(), userId));
    }

    @Override
    @Transactional(readOnly = true)
    public AccountResponse getCurrentAccount() {
        return AccountMapper.toResponse(loadCurrentAccount());
    }

    @Override
    @Transactional
    public AuthTokenResponse changePassword(ChangePasswordRequest request) {
        Account account = loadCurrentAccount();
        // Tài khoản tạo từ Google/Facebook chưa có mật khẩu: đặt lần đầu, không cần mật khẩu cũ
        if (account.hasPassword()) {
            requirePassword("currentPassword", request.getCurrentPassword());
            verifyPassword(account, request.getCurrentPassword());
        }
        AccountRules.ensurePasswordConfirmed(request.getNewPassword(), request.getConfirmNewPassword());
        if (account.hasPassword() && passwordEncoder.matches(request.getNewPassword(), account.getPasswordHash())) {
            throw new AppException(AuthErrorCode.NEW_PASSWORD_SAME_AS_OLD);
        }

        account.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        account.setPasswordChangedAt(TimeUtils.now());
        account.resetLoginFailures();

        // Đăng xuất mọi thiết bị khác, rồi cấp phiên mới để thiết bị hiện tại dùng tiếp.
        // Phải thu hồi TRƯỚC khi cấp, nếu không refresh token mới cũng bị xóa.
        tokenService.revokeAll(account.getId());
        return sessionService.startSession(account, LoginMethod.PASSWORD_CHANGED);
    }

    @Override
    @Transactional
    public AccountResponse changePhone(ChangePhoneRequest request) {
        Account account = loadCurrentAccount();
        confirmIdentity(account, request.getPassword(), request.getSocialProvider(), request.getSocialToken());

        String phone = ContactUtils.normalizePhone(request.getNewPhoneNumber());
        if (phone.equals(account.getPhoneNumber())) {
            throw new AppException(AuthErrorCode.PHONE_SAME_AS_CURRENT);
        }
        if (accountRepository.existsByPhoneNumberAndDeletedAtIsNull(phone)) {
            throw new AppException(AuthErrorCode.PHONE_ALREADY_EXISTS);
        }

        account.setPhoneNumber(phone);
        saveAndFlush(account);
        eventPublisher.publishContactChanged(account);
        return AccountMapper.toResponse(account);
    }

    /**
     * Email chỉ được đổi sau khi chứng minh sở hữu email mới bằng OTP; trong lúc chờ, email mới
     * được giữ ở Redis (auth:pending-email) chứ chưa ghi vào database.
     */
    @Override
    @Transactional(readOnly = true)
    public OtpSentResponse requestEmailChange(ChangeEmailRequest request) {
        Account account = loadCurrentAccount();
        confirmIdentity(account, request.getPassword(), request.getSocialProvider(), request.getSocialToken());

        String newEmail = ContactUtils.normalizeEmail(request.getNewEmail());
        if (newEmail.equals(account.getEmail())) {
            throw new AppException(AuthErrorCode.EMAIL_SAME_AS_CURRENT);
        }
        if (accountRepository.existsByEmailAndDeletedAtIsNull(newEmail)) {
            throw new AppException(AuthErrorCode.EMAIL_ALREADY_EXISTS);
        }

        // Gửi OTP trước: nếu đang trong thời gian chờ gửi lại thì không ghi đè email đang chờ
        OtpSentResponse response = otpService.sendOtp(account.getId(), newEmail, OtpPurpose.CHANGE_EMAIL);
        redis.opsForValue().set(RedisKeys.authPendingEmail(account.getId()), newEmail, otpProperties.getPendingEmailTtl());
        return response;
    }

    @Override
    @Transactional
    public AccountResponse confirmEmailChange(ConfirmEmailChangeRequest request) {
        Account account = loadCurrentAccount();
        String pendingKey = RedisKeys.authPendingEmail(account.getId());
        String newEmail = redis.opsForValue().get(pendingKey);
        if (newEmail == null) {
            throw new AppException(AuthErrorCode.NO_PENDING_EMAIL_CHANGE);
        }
        otpService.verifyOtp(account.getId(), OtpPurpose.CHANGE_EMAIL, request.getOtp());

        // Kiểm tra lại: trong lúc chờ OTP có thể người khác đã đăng ký đúng email này
        if (accountRepository.existsByEmailAndDeletedAtIsNull(newEmail)) {
            redis.delete(pendingKey);
            throw new AppException(AuthErrorCode.EMAIL_ALREADY_EXISTS);
        }

        account.setEmail(newEmail);
        account.setEmailVerifiedAt(TimeUtils.now());
        saveAndFlush(account);
        redis.delete(pendingKey);
        eventPublisher.publishContactChanged(account);
        return AccountMapper.toResponse(account);
    }

    @Override
    @Transactional
    public void deleteAccount(DeleteAccountRequest request) {
        Account account = loadCurrentAccount();
        // Hệ thống phải luôn còn tài khoản quản trị
        if (account.isAdmin()) {
            throw new AppException(AuthErrorCode.CANNOT_MODIFY_ADMIN);
        }
        confirmIdentity(account, request.getPassword(), request.getSocialProvider(), request.getSocialToken());

        accountStatusService.changeStatus(account, AccountStatus.DELETED, request.getReason(), account.getId());
        // Gỡ liên kết để tài khoản Google/Facebook đó đăng ký lại được (unique provider + provider_user_id)
        identityRepository.deleteByAccountId(account.getId());
        tokenService.revokeAll(account.getId());
        eventPublisher.publishUserDeleted(account.getId());
    }

    @Override
    @Transactional
    public AccountResponse linkSocial(SocialLinkRequest request) {
        Account account = loadCurrentAccount();
        SocialProfile profile = socialAuth.verify(request.getProvider(), request.getToken());

        Optional<AccountIdentity> current = identityRepository.findByAccountIdAndProvider(account.getId(), profile.getProvider());
        if (current.isPresent()) {
            if (current.get().getProviderUserId().equals(profile.getProviderUserId())) {
                // Gửi lại cùng tài khoản: coi như thành công
                return AccountMapper.toResponse(account);
            }
            throw new AppException(AuthErrorCode.SOCIAL_PROVIDER_ALREADY_LINKED);
        }
        if (identityRepository.findByProviderAndProviderUserId(profile.getProvider(), profile.getProviderUserId())
                .isPresent()) {
            throw new AppException(AuthErrorCode.SOCIAL_IDENTITY_IN_USE);
        }
        socialAuth.link(account, profile);
        return AccountMapper.toResponse(account);
    }

    @Override
    @Transactional
    public AccountResponse unlinkSocial(SocialProvider provider) {
        Account account = loadCurrentAccount();
        AccountIdentity identity = identityRepository.findByAccountIdAndProvider(account.getId(), provider)
                .orElseThrow(() -> new AppException(AuthErrorCode.SOCIAL_PROVIDER_NOT_LINKED));
        // Không còn mật khẩu và không còn liên kết khác thì không đăng nhập lại được
        if (!account.hasPassword() && identityRepository.countByAccountId(account.getId()) <= 1) {
            throw new AppException(AuthErrorCode.LAST_LOGIN_METHOD);
        }
        identityRepository.delete(identity);
        account.getIdentities().removeIf(i -> i.getProvider() == provider);
        return AccountMapper.toResponse(account);
    }

    private Account loadCurrentAccount() {
        return accountRepository.findById(SecurityUtils.getCurrentUserId())
                .filter(a -> a.getDeletedAt() == null)
                .orElseThrow(() -> new AppException(AuthErrorCode.ACCOUNT_NOT_FOUND));
    }

    // Các thao tác nhạy cảm yêu cầu nhập lại mật khẩu, phòng khi điện thoại đang mở app bị người khác cầm
    private void verifyPassword(Account account, String rawPassword) {
        if (!passwordEncoder.matches(rawPassword, account.getPasswordHash())) {
            throw new AppException(AuthErrorCode.CURRENT_PASSWORD_INCORRECT);
        }
    }

    /**
     * Thao tác nhạy cảm (đổi số điện thoại, đổi email, xóa tài khoản): tài khoản có mật khẩu nhập lại mật khẩu;
     * tài khoản tạo từ Google/Facebook chưa có mật khẩu gửi token mới của nhà cung cấp đã liên kết.
     */
    private void confirmIdentity(Account account, String password, SocialProvider socialProvider, String socialToken) {
        if (account.hasPassword()) {
            requirePassword("password", password);
            verifyPassword(account, password);
        } else {
            socialAuth.reauthenticate(account, socialProvider, socialToken);
        }
    }

    // Trước đây @NotBlank ở DTO; nay chỉ bắt buộc với tài khoản có mật khẩu, lỗi trả cùng dạng validation
    private static void requirePassword(String field, String value) {
        if (value == null || value.isBlank()) {
            throw new FieldValidationException(field, "validation.required");
        }
    }

    private void saveAndFlush(Account account) {
        try {
            accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            throw AccountRules.translateUniqueViolation(ex);
        }
    }
}
