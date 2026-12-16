package DoAn2026.AuthService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Client.SocialProfile;
import DoAn2026.AuthService.Configuration.AuthProperties.LoginProperties;
import DoAn2026.AuthService.Configuration.AuthProperties.OtpProperties;
import DoAn2026.AuthService.Dto.Request.ForgotPasswordRequest;
import DoAn2026.AuthService.Dto.Request.LoginRequest;
import DoAn2026.AuthService.Dto.Request.RefreshTokenRequest;
import DoAn2026.AuthService.Dto.Request.RegisterRequest;
import DoAn2026.AuthService.Dto.Request.ResendOtpRequest;
import DoAn2026.AuthService.Dto.Request.ResetPasswordRequest;
import DoAn2026.AuthService.Dto.Request.SocialLoginRequest;
import DoAn2026.AuthService.Dto.Request.VerifyRegistrationRequest;
import DoAn2026.AuthService.Dto.Request.VerifyResetOtpRequest;
import DoAn2026.AuthService.Dto.Response.AuthTokenResponse;
import DoAn2026.AuthService.Dto.Response.OtpSentResponse;
import DoAn2026.AuthService.Dto.Response.RegisterResponse;
import DoAn2026.AuthService.Dto.Response.ResetTokenResponse;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Entity.AccountIdentity;
import DoAn2026.AuthService.Enums.LoginMethod;
import DoAn2026.AuthService.Enums.OtpPurpose;
import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.AuthService.Event.AuthEventPublisher;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.AuthService.Repository.AccountIdentityRepository;
import DoAn2026.AuthService.Repository.AccountRepository;
import DoAn2026.AuthService.Service.AccountStatusService;
import DoAn2026.AuthService.Service.AuthService;
import DoAn2026.AuthService.Service.OtpService;
import DoAn2026.AuthService.Service.SessionService;
import DoAn2026.AuthService.Service.TokenService;
import DoAn2026.AuthService.Utils.LoginIdentifier;
import DoAn2026.AuthService.Utils.MaskUtils;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.CommonErrorCode;
import DoAn2026.Common.Utils.ContactUtils;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.Common.Validator.ValidId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final int RESET_TOKEN_BYTES = 32;
    // Tên hiển thị khi nhà cung cấp không trả tên dùng được (giống bản sao người dùng ở Social/Club)
    private static final String FALLBACK_DISPLAY_NAME = "Runner";
    private static final int DISPLAY_NAME_MIN = 2;
    private static final int DISPLAY_NAME_MAX = 100;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final SessionService sessionService;
    private final OtpService otpService;
    private final AccountStatusService accountStatusService;
    private final AuthEventPublisher eventPublisher;
    private final StringRedisTemplate redis;
    private final LoginProperties loginProperties;
    private final OtpProperties otpProperties;
    private final AccountIdentityRepository identityRepository;
    private final SocialAuthSupport socialAuth;

    // Hash giả để luồng "không tìm thấy tài khoản" tốn thời gian như luồng sai mật khẩu
    private volatile String dummyPasswordHash;

    @Override
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        AccountRules.ensurePasswordConfirmed(request.getPassword(), request.getConfirmPassword());
        String email = ContactUtils.normalizeEmail(request.getEmail());
        String phone = ContactUtils.normalizePhone(request.getPhoneNumber());

        if (accountRepository.existsByEmailAndDeletedAtIsNull(email)) {
            throw new AppException(AuthErrorCode.EMAIL_ALREADY_EXISTS);
        }
        if (accountRepository.existsByPhoneNumberAndDeletedAtIsNull(phone)) {
            throw new AppException(AuthErrorCode.PHONE_ALREADY_EXISTS);
        }

        Account account = Account.builder()
                .email(email)
                .phoneNumber(phone)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(UserRole.USER)
                .status(AccountStatus.PENDING_VERIFICATION)
                .profileCompleted(false)
                .failedLoginCount((short) 0)
                .build();
        try {
            // Flush ngay để bắt lỗi trùng ở đây, không phải lúc commit (khi đã ra khỏi try)
            account = accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            throw AccountRules.translateUniqueViolation(ex);
        }

        // Tên hiển thị không lưu ở Auth, chỉ chuyển cho User Service qua event
        eventPublisher.publishUserRegistered(account, request.getDisplayName().trim());
        OtpSentResponse otp = otpService.sendOtp(account.getId(), email, OtpPurpose.REGISTER);

        return RegisterResponse.builder()
                .accountId(account.getId())
                .email(email)
                .status(account.getStatus())
                .otp(otp)
                .build();
    }

    @Override
    @Transactional
    public AuthTokenResponse verifyRegistration(VerifyRegistrationRequest request) {
        Account account = accountRepository.findByEmailAndDeletedAtIsNull(ContactUtils.normalizeEmail(request.getEmail()))
                .orElseThrow(() -> new AppException(AuthErrorCode.ACCOUNT_NOT_FOUND));
        if (account.getStatus() != AccountStatus.PENDING_VERIFICATION) {
            throw new AppException(AuthErrorCode.ACCOUNT_ALREADY_VERIFIED);
        }
        otpService.verifyOtp(account.getId(), OtpPurpose.REGISTER, request.getOtp());

        LocalDateTime now = TimeUtils.now();
        // emailVerifiedAt phải có trước khi sang ACTIVE (ràng buộc ck_accounts_active_needs_verified)
        account.setEmailVerifiedAt(now);
        account.setLastLoginAt(now);
        AccountStatus from = accountStatusService.changeStatus(account, AccountStatus.ACTIVE, null, account.getId());
        eventPublisher.publishAccountStatusChanged(account, from, null);

        // Người dùng vào app ngay, không phải đăng nhập lại
        return sessionService.startSession(account, LoginMethod.REGISTRATION_VERIFIED);
    }

    @Override
    @Transactional(readOnly = true)
    public OtpSentResponse resendOtp(ResendOtpRequest request) {
        LoginIdentifier identifier = parseIdentifier(request.getIdentifier());
        Optional<Account> account = findByIdentifier(identifier);

        if (request.getPurpose() == OtpPurpose.RESET_PASSWORD) {
            return sendResetPasswordOtp(identifier, account);
        }

        Account pending = account.orElseThrow(() -> new AppException(AuthErrorCode.ACCOUNT_NOT_FOUND));
        if (pending.getStatus() != AccountStatus.PENDING_VERIFICATION) {
            throw new AppException(AuthErrorCode.ACCOUNT_ALREADY_VERIFIED);
        }
        return otpService.sendOtp(pending.getId(), pending.getEmail(), OtpPurpose.REGISTER);
    }

    /**
     * Thứ tự kiểm tra có chủ đích: tạm khóa -> mật khẩu -> trạng thái. Trạng thái chỉ được tiết lộ
     * sau khi mật khẩu đúng, để người không biết mật khẩu không dò được tài khoản nào đang bị khóa.
     * noRollbackFor: bộ đếm đăng nhập sai phải được lưu dù method ném lỗi.
     */
    @Override
    @Transactional(noRollbackFor = AppException.class)
    public AuthTokenResponse login(LoginRequest request) {
        LoginIdentifier identifier = parseIdentifier(request.getIdentifier());
        Optional<Account> found = findByIdentifier(identifier);
        if (found.isEmpty()) {
            passwordEncoder.matches(request.getPassword(), dummyPasswordHash());
            throw new AppException(AuthErrorCode.INVALID_CREDENTIALS);
        }

        Account account = found.get();
        LocalDateTime now = TimeUtils.now();
        if (account.isLoginTemporarilyLocked(now)) {
            long seconds = Duration.between(now, account.getLoginLockedUntil()).toSeconds();
            long minutes = Math.max(1, (seconds + 59) / 60);
            throw new AppException(AuthErrorCode.LOGIN_TEMPORARILY_LOCKED, new Object[]{minutes},
                    Map.of("retryAfterSeconds", seconds));
        }

        String hash = account.hasPassword() ? account.getPasswordHash() : dummyPasswordHash();
        if (!passwordEncoder.matches(request.getPassword(), hash) || !account.hasPassword()) {
            registerFailedLogin(account, now);
            throw new AppException(AuthErrorCode.INVALID_CREDENTIALS);
        }
        account.resetLoginFailures();

        if (account.getStatus() == AccountStatus.PENDING_VERIFICATION) {
            throw new AppException(AuthErrorCode.ACCOUNT_NOT_VERIFIED);
        }
        if (account.getStatus() == AccountStatus.LOCKED) {
            throw new AppException(AuthErrorCode.ACCOUNT_LOCKED);
        }

        account.setLastLoginAt(now);
        // Tài khoản một phiên (USER): phiên cũ ở nơi khác bị đăng xuất, người đăng nhập sau được ưu tiên
        return sessionService.startSession(account, LoginMethod.LOGIN);
    }

    /**
     * Refresh token xoay vòng: mỗi lần dùng thì token cũ bị xóa, cấp token mới.
     * Token có chữ ký hợp lệ nhưng không còn trong Redis nghĩa là đã bị dùng một lần rồi:
     * có thể đã bị đánh cắp, nên thu hồi toàn bộ phiên của người đó.
     * Ngoại lệ: token của phiên đã bị thay bởi lần đăng nhập khác thì trả SESSION_REPLACED và không đụng phiên mới.
     * Làm mới giữ nguyên sid (không tạo phiên mới).
     */
    @Override
    @Transactional
    public AuthTokenResponse refresh(RefreshTokenRequest request) {
        TokenService.TokenClaims claims = tokenService.parse(request.getRefreshToken())
                .filter(c -> ApiConstants.TOKEN_TYPE_REFRESH.equals(c.getTokenType()))
                .orElseThrow(() -> new AppException(AuthErrorCode.REFRESH_TOKEN_INVALID));
        String accountId = claims.getSubject();
        sessionService.ensureCurrent(claims);

        String owner = tokenService.consumeRefreshToken(claims);
        if (owner == null) {
            log.warn("Refresh token reuse detected for account {}, revoking all sessions", accountId);
            tokenService.revokeAll(accountId);
            throw new AppException(AuthErrorCode.REFRESH_TOKEN_INVALID);
        }
        if (!owner.equals(accountId.toString())) {
            throw new AppException(AuthErrorCode.REFRESH_TOKEN_INVALID);
        }

        Account account = accountRepository.findById(accountId)
                .filter(a -> a.getDeletedAt() == null && a.isActive())
                .orElse(null);
        if (account == null) {
            tokenService.revokeAll(accountId);
            throw new AppException(AuthErrorCode.REFRESH_TOKEN_INVALID);
        }
        return sessionService.continueSession(account, claims);
    }

    @Override
    @Transactional(readOnly = true)
    public OtpSentResponse forgotPassword(ForgotPasswordRequest request) {
        LoginIdentifier identifier = parseIdentifier(request.getIdentifier());
        return sendResetPasswordOtp(identifier, findByIdentifier(identifier));
    }

    @Override
    @Transactional(readOnly = true)
    public ResetTokenResponse verifyResetOtp(VerifyResetOtpRequest request) {
        LoginIdentifier identifier = parseIdentifier(request.getIdentifier());
        // Không có tài khoản thì báo giống hệt OTP sai hạn, không lộ tài khoản có tồn tại hay không
        Account account = findByIdentifier(identifier)
                .filter(Account::isActive)
                .orElseThrow(() -> new AppException(AuthErrorCode.OTP_EXPIRED_OR_NOT_FOUND));
        otpService.verifyOtp(account.getId(), OtpPurpose.RESET_PASSWORD, request.getOtp());

        byte[] bytes = new byte[RESET_TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String resetToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Duration ttl = otpProperties.getResetTokenTtl();
        redis.opsForValue().set(RedisKeys.authResetToken(resetToken), account.getId().toString(), ttl);

        return ResetTokenResponse.builder()
                .resetToken(resetToken)
                .expiresInSeconds(ttl.toSeconds())
                .build();
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String resetKey = RedisKeys.authResetToken(request.getResetToken());
        String accountId = redis.opsForValue().get(resetKey);
        if (accountId == null) {
            throw new AppException(AuthErrorCode.RESET_TOKEN_INVALID);
        }
        AccountRules.ensurePasswordConfirmed(request.getNewPassword(), request.getConfirmNewPassword());

        Account account = accountRepository.findById(Ids.normalize(accountId))
                .filter(Account::isActive)
                .orElseThrow(() -> new AppException(AuthErrorCode.RESET_TOKEN_INVALID));
        // Không kiểm tra "trùng mật khẩu cũ" ở đây: người quên mật khẩu chưa chứng minh biết mật khẩu cũ, báo trùng sẽ
        // xác nhận giúp họ mật khẩu hiện tại. Kiểm tra đó chỉ có ở đổi mật khẩu khi đã đăng nhập (đã nhập đúng mật khẩu cũ).
        // Tài khoản tạo từ Google/Facebook chưa có mật khẩu: quên mật khẩu cũng là cách đặt mật khẩu lần đầu.

        account.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        account.setPasswordChangedAt(TimeUtils.now());
        account.resetLoginFailures();

        // Token chỉ dùng một lần; xóa sau khi đổi thành công để người dùng nhập lại được nếu lỗi ở bước trên
        redis.delete(resetKey);
        // Mất mật khẩu có thể do bị lộ: đăng xuất mọi thiết bị
        tokenService.revokeAll(account.getId());
        // Đặt lại bằng OTP email là lúc chủ email chứng minh quyền sở hữu. Liên kết Google/Facebook tạo trước đó có thể
        // của người khác (ví dụ người đặt email này vào Facebook rồi đăng ký trước, sau đó gắn thêm Google của họ):
        // gỡ hết để chỉ còn chủ email đăng nhập được; người dùng liên kết lại trong cài đặt.
        identityRepository.deleteByAccountId(account.getId());
        account.getIdentities().clear();
    }

    /**
     * Thứ tự: kiểm tra token với nhà cung cấp -> tìm liên kết -> (chưa có) tìm tài khoản cùng email -> tạo mới.
     * Chỉ tự liên kết với tài khoản sẵn có khi nhà cung cấp có thẩm quyền với email (Google: email đã xác minh,
     * @gmail.com hoặc Workspace). Email Facebook không bảo đảm đã xác minh: tự liên kết sẽ cho phép chiếm tài khoản
     * của người khác chỉ bằng cách đặt email đó vào Facebook.
     */
    @Override
    @Transactional
    public AuthTokenResponse socialLogin(SocialLoginRequest request) {
        SocialProfile profile = socialAuth.verify(request.getProvider(), request.getToken());

        Account account = identityRepository
                .findByProviderAndProviderUserId(profile.getProvider(), profile.getProviderUserId())
                .map(AccountIdentity::getAccount)
                .filter(a -> a.getDeletedAt() == null)
                .orElse(null);
        boolean created = false;
        if (account == null) {
            if (profile.getEmail() == null) {
                throw new AppException(AuthErrorCode.SOCIAL_EMAIL_REQUIRED);
            }
            Optional<Account> sameEmail = accountRepository.findByEmailAndDeletedAtIsNull(profile.getEmail());
            if (sameEmail.isPresent()) {
                account = linkExistingByEmail(sameEmail.get(), profile);
            } else {
                account = createSocialAccount(profile);
                created = true;
            }
        }

        if (account.getStatus() == AccountStatus.LOCKED) {
            throw new AppException(AuthErrorCode.ACCOUNT_LOCKED);
        }
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new AppException(AuthErrorCode.ACCOUNT_NOT_VERIFIED);
        }
        account.setLastLoginAt(TimeUtils.now());
        // Một phiên đăng nhập: y như đăng nhập bằng mật khẩu, phiên cũ ở nơi khác bị SESSION_REPLACED
        AuthTokenResponse response = sessionService.startSession(account, profile.getProvider().loginMethod());
        response.setNewAccount(created);
        return response;
    }

    private Account linkExistingByEmail(Account account, SocialProfile profile) {
        if (!profile.isEmailAuthoritative()) {
            // Đăng nhập bằng mật khẩu rồi liên kết trong phần cài đặt (POST /auth/social/link)
            throw new AppException(AuthErrorCode.SOCIAL_LINK_REQUIRED);
        }
        if (account.getStatus() == AccountStatus.LOCKED) {
            throw new AppException(AuthErrorCode.ACCOUNT_LOCKED);
        }
        if (account.getStatus() == AccountStatus.PENDING_VERIFICATION) {
            // Google đã xác minh email thay cho OTP. Mật khẩu do người đăng ký đặt khi chưa chứng minh sở hữu email:
            // có thể là người khác đăng ký thử bằng email này, nên bỏ mật khẩu đó (chủ email đặt lại sau).
            account.setEmailVerifiedAt(TimeUtils.now());
            account.setPasswordHash(null);
            account.setPasswordChangedAt(null);
            AccountStatus from = accountStatusService.changeStatus(account, AccountStatus.ACTIVE, null, account.getId());
            eventPublisher.publishAccountStatusChanged(account, from, null);
        }
        if (identityRepository.findByAccountIdAndProvider(account.getId(), profile.getProvider()).isPresent()) {
            // Tài khoản đã gắn một tài khoản Google/Facebook khác
            throw new AppException(AuthErrorCode.SOCIAL_PROVIDER_ALREADY_LINKED);
        }
        socialAuth.link(account, profile);
        return account;
    }

    private Account createSocialAccount(SocialProfile profile) {
        // Google chưa xác minh email thì không tạo tài khoản bằng email đó; Facebook: tạo nếu có email
        if (profile.getProvider() == SocialProvider.GOOGLE && !profile.isEmailVerified()) {
            throw new AppException(AuthErrorCode.SOCIAL_EMAIL_REQUIRED);
        }
        Account account = Account.builder()
                .email(profile.getEmail())
                .role(UserRole.USER)
                .status(AccountStatus.ACTIVE)
                // ck_accounts_active_needs_verified: ACTIVE phải có thời điểm xác minh email
                .emailVerifiedAt(TimeUtils.now())
                .profileCompleted(false)
                .failedLoginCount((short) 0)
                .build();
        try {
            account = accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            throw AccountRules.translateUniqueViolation(ex);
        }
        socialAuth.link(account, profile);
        eventPublisher.publishUserRegistered(account, displayName(profile));
        return account;
    }

    // Tên lấy từ nhà cung cấp làm giá trị ban đầu (người dùng sửa ở User Service); thiếu thì lấy phần trước @ của email
    private static String displayName(SocialProfile profile) {
        String name = TextUtils.trimToNull(profile.getName());
        if (name == null || name.length() < DISPLAY_NAME_MIN) {
            String email = profile.getEmail();
            name = email == null ? null : TextUtils.trimToNull(email.substring(0, email.indexOf('@')));
        }
        if (name == null || name.length() < DISPLAY_NAME_MIN) {
            return FALLBACK_DISPLAY_NAME;
        }
        return TextUtils.truncate(name, DISPLAY_NAME_MAX);
    }

    /**
     * Quên mật khẩu: tài khoản không tồn tại hoặc không ACTIVE vẫn trả response như gửi thật
     * (không gửi mail) để chống dò tài khoản.
     */
    private OtpSentResponse sendResetPasswordOtp(LoginIdentifier identifier, Optional<Account> account) {
        if (account.isPresent() && account.get().isActive()) {
            Account active = account.get();
            return otpService.sendOtp(active.getId(), active.getEmail(), OtpPurpose.RESET_PASSWORD);
        }
        String maskedEmail = identifier.isEmail()
                ? MaskUtils.maskEmail(identifier.getValue())
                : MaskUtils.fakeMaskedEmail(identifier.getValue());
        return otpService.fakeSentResponse(maskedEmail);
    }

    private void registerFailedLogin(Account account, LocalDateTime now) {
        int failures = account.getFailedLoginCount() + 1;
        if (failures >= loginProperties.getMaxFailedAttempts()) {
            account.setLoginLockedUntil(now.plus(loginProperties.getLockDuration()));
            account.setFailedLoginCount((short) 0);
        } else {
            account.setFailedLoginCount((short) failures);
        }
    }

    private Optional<Account> findByIdentifier(LoginIdentifier identifier) {
        return identifier.isEmail()
                ? accountRepository.findByEmailAndDeletedAtIsNull(identifier.getValue())
                : accountRepository.findByPhoneNumberAndDeletedAtIsNull(identifier.getValue());
    }

    private static LoginIdentifier parseIdentifier(String raw) {
        LoginIdentifier identifier = LoginIdentifier.parse(raw);
        if (identifier == null) {
            // DTO đã có @ValidIdentifier; đây là chốt chặn phòng khi service được gọi trực tiếp
            throw new AppException(CommonErrorCode.VALIDATION_FAILED);
        }
        return identifier;
    }

    private String dummyPasswordHash() {
        String hash = dummyPasswordHash;
        if (hash == null) {
            hash = passwordEncoder.encode(Ids.newId());
            dummyPasswordHash = hash;
        }
        return hash;
    }
}
