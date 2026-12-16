package DoAn2026.AuthService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Client.SocialProfile;
import DoAn2026.AuthService.Configuration.AuthProperties.JwtProperties;
import DoAn2026.AuthService.Configuration.AuthProperties.SessionProperties;
import DoAn2026.AuthService.Dto.Request.RefreshTokenRequest;
import DoAn2026.AuthService.Dto.Request.SocialLoginRequest;
import DoAn2026.AuthService.Dto.Response.AuthTokenResponse;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Entity.AccountIdentity;
import DoAn2026.AuthService.Entity.LoginHistory;
import DoAn2026.AuthService.Enums.LoginMethod;
import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.AuthService.Event.AuthEventPublisher;
import DoAn2026.AuthService.Repository.AccountIdentityRepository;
import DoAn2026.AuthService.Repository.AccountRepository;
import DoAn2026.AuthService.Repository.LoginHistoryRepository;
import DoAn2026.AuthService.Service.Impl.AuthServiceImpl;
import DoAn2026.AuthService.Service.Impl.SocialTestFixtures;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Enums.UserRole;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.SessionErrorCode;
import DoAn2026.Common.Security.TokenStatus;
import io.jsonwebtoken.Jwts;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Kịch bản một phiên đăng nhập với TokenService/SessionService thật và Redis giả lập trong bộ nhớ.
 * Kiểm tra access token bằng đúng luật Gateway dùng (TokenStatus.evaluate trên 3 khóa Redis).
 */
class SingleSessionScenarioTest {

    private static KeyPair keyPair;

    private final Map<String, String> values = new HashMap<>();
    private final Map<String, Set<String>> sets = new HashMap<>();

    private TokenService tokenService;
    private SessionService sessionService;
    private AuthServiceImpl authService;
    private AuthEventPublisher eventPublisher;
    private LoginHistoryRepository loginHistoryRepository;
    private AccountRepository accountRepository;
    private AccountIdentityRepository identityRepository;
    private SocialTestFixtures.FakeVerifier google;

    @BeforeAll
    static void keys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
    }

    @BeforeEach
    void setUp() {
        JwtProperties jwt = new JwtProperties();
        jwt.setPrivateKey(Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded()));
        jwt.setPublicKey(Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()));
        jwt.setAccessTokenTtl(Duration.ofMinutes(15));
        jwt.setRefreshTokenTtl(Duration.ofDays(7));
        StringRedisTemplate redis = fakeRedis();
        tokenService = new TokenService(jwt, redis);
        eventPublisher = mock(AuthEventPublisher.class);
        loginHistoryRepository = mock(LoginHistoryRepository.class);
        accountRepository = mock(AccountRepository.class);
        sessionService = new SessionService(tokenService, new SessionProperties(), loginHistoryRepository, eventPublisher);
        identityRepository = mock(AccountIdentityRepository.class);
        google = SocialTestFixtures.verifier(SocialProvider.GOOGLE);
        authService = SocialTestFixtures.authService(accountRepository, mock(PasswordEncoder.class), tokenService,
                sessionService, mock(OtpService.class), mock(AccountStatusService.class), eventPublisher, redis,
                identityRepository, List.of(google));
    }

    @Test
    void loginB_replacesLoginA_forAccessRefreshAndKeepsB() {
        Account user = account(UserRole.USER);
        AuthTokenResponse a = sessionService.startSession(user, LoginMethod.LOGIN);
        AuthTokenResponse b = sessionService.startSession(user, LoginMethod.LOGIN);

        // A và B cấp trong cùng một giây: luật sid vẫn phân biệt được, không chặn nhầm B
        assertThat(gatewayStatus(a.getAccessToken())).isEqualTo(TokenStatus.SESSION_REPLACED);
        assertThat(gatewayStatus(b.getAccessToken())).isEqualTo(TokenStatus.VALID);

        // Refresh của A: SESSION_REPLACED, không bị coi là dùng lại token (không thu hồi phiên B)
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(a.getRefreshToken())))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(SessionErrorCode.SESSION_REPLACED);
        assertThat(values).doesNotContainKey(RedisKeys.authRevokedBefore(user.getId()));

        // B làm mới bình thường, giữ nguyên sid; A không sống lại
        AuthTokenResponse b2 = authService.refresh(new RefreshTokenRequest(b.getRefreshToken()));
        assertThat(sid(b2.getAccessToken())).isEqualTo(sid(b.getAccessToken()));
        assertThat(gatewayStatus(b2.getAccessToken())).isEqualTo(TokenStatus.VALID);
        assertThat(gatewayStatus(a.getAccessToken())).isEqualTo(TokenStatus.SESSION_REPLACED);
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(a.getRefreshToken())))
                .isInstanceOf(AppException.class);

        // Event đổi phiên mang sid cũ để running/social đóng WebSocket, social xóa push token; lịch sử ghi 2 lần
        verify(eventPublisher).publishSessionReplaced(eq(user.getId()), eq(sid(b.getAccessToken())),
                eq(sid(a.getAccessToken())), any());
        verify(loginHistoryRepository, times(2)).save(any());
    }

    @Test
    void admin_mayKeepTwoSessions() {
        Account admin = account(UserRole.ADMIN);
        AuthTokenResponse first = sessionService.startSession(admin, LoginMethod.LOGIN);
        AuthTokenResponse second = sessionService.startSession(admin, LoginMethod.LOGIN);

        assertThat(gatewayStatus(first.getAccessToken())).isEqualTo(TokenStatus.VALID);
        assertThat(gatewayStatus(second.getAccessToken())).isEqualTo(TokenStatus.VALID);
        assertThat(authService.refresh(new RefreshTokenRequest(first.getRefreshToken()))).isNotNull();
        assertThat(authService.refresh(new RefreshTokenRequest(second.getRefreshToken()))).isNotNull();
        verify(eventPublisher, never()).publishSessionReplaced(any(), anyString(), any(), any());
    }

    @Test
    void legacyAccessTokenWithoutSid_isStillAccepted() {
        Account user = account(UserRole.USER);
        sessionService.startSession(user, LoginMethod.LOGIN);

        assertThat(gatewayStatus(legacyToken(user, ApiConstants.TOKEN_TYPE_ACCESS))).isEqualTo(TokenStatus.VALID);
    }

    @Test
    void legacyRefreshToken_migratesToNewSession() {
        Account user = account(UserRole.USER);
        String legacyJti = UUID.randomUUID().toString();
        values.put(RedisKeys.authRefreshToken(legacyJti), user.getId().toString());

        AuthTokenResponse migrated = authService.refresh(new RefreshTokenRequest(
                legacyToken(user, ApiConstants.TOKEN_TYPE_REFRESH, legacyJti)));

        assertThat(sid(migrated.getAccessToken())).isNotNull();
        assertThat(values.get(RedisKeys.authActiveSession(user.getId()))).isEqualTo(sid(migrated.getAccessToken()));
        verify(eventPublisher).publishSessionReplaced(eq(user.getId()), anyString(), isNull(), any());
    }

    // ------------------------------------------------------------------ helpers

    private TokenStatus gatewayStatus(String accessToken) {
        TokenService.TokenClaims claims = tokenService.parse(accessToken).orElseThrow();
        return TokenStatus.evaluate(
                values.get(RedisKeys.authBlacklist(claims.getJti())),
                values.get(RedisKeys.authRevokedBefore(claims.getSubject())),
                values.get(RedisKeys.authActiveSession(claims.getSubject())),
                claims.getSessionId(), claims.getIssuedAt().getEpochSecond());
    }

    private String sid(String token) {
        return tokenService.parse(token).orElseThrow().getSessionId();
    }

    @Test
    void googleLogin_replacesPasswordSessionLikeNormalLogin() {
        Account user = account(UserRole.USER);
        AuthTokenResponse a = sessionService.startSession(user, LoginMethod.LOGIN);
        google.token("google-id-token", SocialProfile.builder()
                .providerUserId("google-sub-1").email("runner@gmail.com").emailVerified(true).emailAuthoritative(true)
                .build());
        when(identityRepository.findByProviderAndProviderUserId(SocialProvider.GOOGLE, "google-sub-1"))
                .thenReturn(Optional.of(AccountIdentity.builder()
                        .account(user).provider(SocialProvider.GOOGLE).providerUserId("google-sub-1").build()));

        AuthTokenResponse b = authService.socialLogin(new SocialLoginRequest(SocialProvider.GOOGLE, "google-id-token"));

        assertThat(b.isNewAccount()).isFalse();
        assertThat(gatewayStatus(a.getAccessToken())).isEqualTo(TokenStatus.SESSION_REPLACED);
        assertThat(gatewayStatus(b.getAccessToken())).isEqualTo(TokenStatus.VALID);
        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest(a.getRefreshToken())))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(SessionErrorCode.SESSION_REPLACED);
        ArgumentCaptor<LoginHistory> history = ArgumentCaptor.forClass(LoginHistory.class);
        verify(loginHistoryRepository, times(2)).save(history.capture());
        assertThat(history.getAllValues()).extracting(LoginHistory::getMethod)
                .containsExactly(LoginMethod.LOGIN, LoginMethod.GOOGLE);
    }

    private Account account(UserRole role) {
        Account account = Account.builder()
                .id(UUID.randomUUID().toString())
                .email("runner@gmail.com")
                .phoneNumber("+84912345678")
                .role(role)
                .status(AccountStatus.ACTIVE)
                .build();
        lenient().when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        return account;
    }

    private static String legacyToken(Account account, String type) {
        return legacyToken(account, type, UUID.randomUUID().toString());
    }

    // Token như bản trước khi nâng cấp: không có claim sid
    private static String legacyToken(Account account, String type, String jti) {
        LocalDateTime now = TimeUtils.now();
        return Jwts.builder()
                .issuer(ApiConstants.JWT_ISSUER)
                .subject(account.getId().toString())
                .id(jti)
                .claim(ApiConstants.CLAIM_ROLE, account.getRole().name())
                .claim(ApiConstants.CLAIM_TOKEN_TYPE, type)
                .issuedAt(TimeUtils.toDate(now))
                .expiration(TimeUtils.toDate(now.plusSeconds(900)))
                .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
    }

    // Tham số varargs sau key: Mockito có thể truyền dạng mảng hoặc đã trải phẳng
    private static List<String> rest(Object[] args) {
        List<String> result = new ArrayList<>();
        for (int k = 1; k < args.length; k++) {
            if (args[k] instanceof Object[] array) {
                for (Object o : array) {
                    result.add((String) o);
                }
            } else {
                result.add((String) args[k]);
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private StringRedisTemplate fakeRedis() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        SetOperations<String, String> setOps = mock(SetOperations.class);
        lenient().when(redis.opsForValue()).thenReturn(ops);
        lenient().when(redis.opsForSet()).thenReturn(setOps);
        lenient().when(ops.get(anyString())).thenAnswer(i -> values.get(i.<String>getArgument(0)));
        lenient().doAnswer(i -> values.put(i.getArgument(0), i.getArgument(1)))
                .when(ops).set(anyString(), anyString(), any(Duration.class));
        lenient().when(ops.getAndDelete(anyString())).thenAnswer(i -> values.remove(i.<String>getArgument(0)));
        lenient().when(ops.getAndSet(anyString(), anyString()))
                .thenAnswer(i -> values.put(i.getArgument(0), i.getArgument(1)));
        lenient().when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenAnswer(i -> values.putIfAbsent(i.getArgument(0), i.getArgument(1)) == null);
        lenient().when(ops.multiGet(anyList())).thenAnswer(i -> {
            List<String> result = new ArrayList<>();
            for (String key : i.<List<String>>getArgument(0)) {
                result.add(values.get(key));
            }
            return result;
        });
        lenient().when(setOps.add(anyString(), any(String[].class))).thenAnswer(i -> {
            Object[] args = i.getArguments();
            sets.computeIfAbsent((String) args[0], k -> new HashSet<>()).addAll(rest(args));
            return 1L;
        });
        lenient().when(setOps.members(anyString()))
                .thenAnswer(i -> new HashSet<>(sets.getOrDefault(i.<String>getArgument(0), Set.of())));
        lenient().when(setOps.remove(anyString(), any(Object[].class))).thenAnswer(i -> {
            Object[] args = i.getArguments();
            Set<String> set = sets.get((String) args[0]);
            if (set != null) {
                set.removeAll(rest(args));
            }
            return 1L;
        });
        lenient().when(redis.expire(anyString(), any(Duration.class))).thenReturn(true);
        lenient().when(redis.delete(anyString())).thenAnswer(i -> {
            String key = i.getArgument(0);
            return values.remove(key) != null | sets.remove(key) != null;
        });
        lenient().when(redis.delete(anyCollection())).thenAnswer(i -> {
            long n = 0;
            for (Object key : i.<Collection<?>>getArgument(0)) {
                n += values.remove(key) != null ? 1 : 0;
            }
            return n;
        });
        return redis;
    }
}
