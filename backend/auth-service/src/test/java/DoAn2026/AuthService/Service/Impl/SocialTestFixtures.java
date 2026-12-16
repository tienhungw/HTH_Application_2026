package DoAn2026.AuthService.Service.Impl;

import DoAn2026.AuthService.Client.SocialProfile;
import DoAn2026.AuthService.Client.SocialTokenVerifier;
import DoAn2026.AuthService.Configuration.AuthProperties.LoginProperties;
import DoAn2026.AuthService.Configuration.AuthProperties.OtpProperties;
import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.AuthService.Event.AuthEventPublisher;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.AuthService.Repository.AccountIdentityRepository;
import DoAn2026.AuthService.Repository.AccountRepository;
import DoAn2026.AuthService.Service.AccountStatusService;
import DoAn2026.AuthService.Service.OtpService;
import DoAn2026.AuthService.Service.SessionService;
import DoAn2026.AuthService.Service.TokenService;
import DoAn2026.Common.Exception.AppException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dựng AuthServiceImpl/SocialAuthSupport cho test ở gói khác (SocialAuthSupport là package-private) và bộ kiểm tra
 * token giả: không gọi Google/Facebook thật.
 */
public final class SocialTestFixtures {
    private SocialTestFixtures() {}

    public static AuthServiceImpl authService(AccountRepository accountRepository, PasswordEncoder passwordEncoder,
                                              TokenService tokenService, SessionService sessionService,
                                              OtpService otpService, AccountStatusService accountStatusService,
                                              AuthEventPublisher eventPublisher, StringRedisTemplate redis,
                                              AccountIdentityRepository identityRepository,
                                              List<SocialTokenVerifier> verifiers) {
        return new AuthServiceImpl(accountRepository, passwordEncoder, tokenService, sessionService, otpService,
                accountStatusService, eventPublisher, redis, new LoginProperties(), new OtpProperties(),
                identityRepository, new SocialAuthSupport(verifiers, identityRepository));
    }

    static SocialAuthSupport socialAuth(AccountIdentityRepository identityRepository, SocialTokenVerifier... verifiers) {
        return new SocialAuthSupport(List.of(verifiers), identityRepository);
    }

    /**
     * Bộ kiểm tra giả: token đã đăng ký trả profile tương ứng, token khác trả SOCIAL_TOKEN_INVALID (như sai aud/app).
     */
    public static FakeVerifier verifier(SocialProvider provider) {
        return new FakeVerifier(provider);
    }

    public static final class FakeVerifier implements SocialTokenVerifier {
        private final SocialProvider provider;
        private final Map<String, SocialProfile> tokens = new HashMap<>();
        private boolean enabled = true;

        private FakeVerifier(SocialProvider provider) {
            this.provider = provider;
        }

        public FakeVerifier token(String token, SocialProfile profile) {
            profile.setProvider(provider);
            tokens.put(token, profile);
            return this;
        }

        public FakeVerifier disabled() {
            enabled = false;
            return this;
        }

        @Override
        public SocialProvider provider() {
            return provider;
        }

        @Override
        public boolean isEnabled() {
            return enabled;
        }

        @Override
        public SocialProfile verify(String token) {
            SocialProfile profile = tokens.get(token);
            if (profile == null) {
                throw new AppException(AuthErrorCode.SOCIAL_TOKEN_INVALID);
            }
            // Bản sao: service chuẩn hóa email trên đối tượng trả về
            return SocialProfile.builder()
                    .provider(profile.getProvider())
                    .providerUserId(profile.getProviderUserId())
                    .email(profile.getEmail())
                    .emailVerified(profile.isEmailVerified())
                    .emailAuthoritative(profile.isEmailAuthoritative())
                    .name(profile.getName())
                    .pictureUrl(profile.getPictureUrl())
                    .build();
        }
    }
}
