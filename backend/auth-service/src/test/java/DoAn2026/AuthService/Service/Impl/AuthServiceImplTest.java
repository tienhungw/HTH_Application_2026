package DoAn2026.AuthService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Configuration.AuthProperties.LoginProperties;
import DoAn2026.AuthService.Configuration.AuthProperties.OtpProperties;
import DoAn2026.AuthService.Dto.Request.LoginRequest;
import DoAn2026.AuthService.Dto.Request.RefreshTokenRequest;
import DoAn2026.AuthService.Dto.Request.RegisterRequest;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Event.AuthEventPublisher;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.AuthService.Repository.AccountIdentityRepository;
import DoAn2026.AuthService.Repository.AccountRepository;
import DoAn2026.AuthService.Service.AccountStatusService;
import DoAn2026.AuthService.Service.OtpService;
import DoAn2026.AuthService.Service.SessionService;
import DoAn2026.AuthService.Service.TokenService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import DoAn2026.Common.Exception.AppException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private TokenService tokenService;
    @Mock
    private SessionService sessionService;
    @Mock
    private OtpService otpService;
    @Mock
    private AccountStatusService accountStatusService;
    @Mock
    private AuthEventPublisher eventPublisher;
    @Mock
    private StringRedisTemplate redis;

    @Mock
    private AccountIdentityRepository identityRepository;

    private LoginProperties loginProperties;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        loginProperties = new LoginProperties();
        loginProperties.setMaxFailedAttempts(5);
        loginProperties.setLockDuration(Duration.ofMinutes(15));
        authService = new AuthServiceImpl(accountRepository, passwordEncoder, tokenService, sessionService, otpService,
                accountStatusService, eventPublisher, redis, loginProperties, new OtpProperties(), identityRepository,
                SocialTestFixtures.socialAuth(identityRepository));
    }

    @Test
    void register_duplicateEmail_throwsEmailAlreadyExists() {
        RegisterRequest request = RegisterRequest.builder()
                .email("  NguyenVanA@Gmail.com ")
                .phoneNumber("0912345678")
                .displayName("Nguyễn Văn A")
                .password("Password123")
                .confirmPassword("Password123")
                .build();
        // Email phải được chuẩn hóa trước khi kiểm tra trùng
        when(accountRepository.existsByEmailAndDeletedAtIsNull("nguyenvana@gmail.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.EMAIL_ALREADY_EXISTS);

        verify(accountRepository, never()).saveAndFlush(any());
        verify(otpService, never()).sendOtp(any(), anyString(), any());
    }

    @Test
    void login_wrongPasswordFiveTimes_temporarilyLocksAccount() {
        Account account = activeAccount();
        when(accountRepository.findByEmailAndDeletedAtIsNull("runner@gmail.com")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("WrongPass1", account.getPasswordHash())).thenReturn(false);
        LoginRequest request = new LoginRequest("runner@gmail.com", "WrongPass1");

        for (int i = 1; i <= 5; i++) {
            assertErrorCode(() -> authService.login(request), AuthErrorCode.INVALID_CREDENTIALS);
        }

        // Lần thứ 5 đặt mốc khóa và reset bộ đếm
        assertThat(account.getLoginLockedUntil()).isAfter(TimeUtils.now().plus(Duration.ofMinutes(14)));
        assertThat(account.getFailedLoginCount()).isZero();

        // Trong thời gian khóa, kể cả mật khẩu đúng cũng bị từ chối
        assertErrorCode(() -> authService.login(new LoginRequest("runner@gmail.com", "Password123")),
                AuthErrorCode.LOGIN_TEMPORARILY_LOCKED);
        verify(tokenService, never()).issueTokens(any(), any());
    }

    @Test
    void login_correctPasswordButNotVerified_throwsAccountNotVerified() {
        Account account = activeAccount();
        account.setStatus(AccountStatus.PENDING_VERIFICATION);
        account.setFailedLoginCount((short) 3);
        when(accountRepository.findByPhoneNumberAndDeletedAtIsNull("+84912345678")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("Password123", account.getPasswordHash())).thenReturn(true);

        assertErrorCode(() -> authService.login(new LoginRequest("0912 345 678", "Password123")),
                AuthErrorCode.ACCOUNT_NOT_VERIFIED);

        // Mật khẩu đúng nên bộ đếm sai được reset, nhưng không cấp token
        assertThat(account.getFailedLoginCount()).isZero();
        verify(tokenService, never()).issueTokens(any(), any());
    }

    @Test
    void refresh_reusedToken_revokesAllSessions() {
        String accountId = UUID.randomUUID().toString();
        TokenService.TokenClaims claims = TokenService.TokenClaims.builder()
                .subject(accountId)
                .jti("old-jti")
                .tokenType(ApiConstants.TOKEN_TYPE_REFRESH)
                .expiresAt(java.time.Instant.now().plus(Duration.ofDays(1)))
                .build();
        when(tokenService.parse("stolen-token")).thenReturn(Optional.of(claims));
        // Chữ ký hợp lệ nhưng không còn trong Redis: token đã được dùng trước đó
        when(tokenService.consumeRefreshToken(claims)).thenReturn(null);

        assertErrorCode(() -> authService.refresh(new RefreshTokenRequest("stolen-token")),
                AuthErrorCode.REFRESH_TOKEN_INVALID);

        verify(tokenService).revokeAll(accountId);
        verify(tokenService, never()).issueTokens(any(), any());
    }

    @Test
    void refresh_accessTokenInsteadOfRefreshToken_isRejectedWithoutRevoking() {
        TokenService.TokenClaims accessClaims = TokenService.TokenClaims.builder()
                .subject(UUID.randomUUID().toString())
                .jti("jti")
                .tokenType(ApiConstants.TOKEN_TYPE_ACCESS)
                .build();
        when(tokenService.parse("access-token")).thenReturn(Optional.of(accessClaims));

        assertErrorCode(() -> authService.refresh(new RefreshTokenRequest("access-token")),
                AuthErrorCode.REFRESH_TOKEN_INVALID);
        verify(tokenService, never()).revokeAll(any());
    }

    private static Account activeAccount() {
        return Account.builder()
                .id(UUID.randomUUID().toString())
                .email("runner@gmail.com")
                .phoneNumber("+84912345678")
                .passwordHash("$2a$10$hash")
                .role(UserRole.USER)
                .status(AccountStatus.ACTIVE)
                .emailVerifiedAt(TimeUtils.now())
                .failedLoginCount((short) 0)
                .build();
    }

    private static void assertErrorCode(Runnable action, AuthErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(expected);
    }
}
