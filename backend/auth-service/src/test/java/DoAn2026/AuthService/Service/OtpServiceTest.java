package DoAn2026.AuthService.Service;

import DoAn2026.AuthService.Configuration.AuthProperties.OtpProperties;
import DoAn2026.AuthService.Dto.Response.OtpSentResponse;
import DoAn2026.AuthService.Enums.OtpPurpose;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    private static final String ACCOUNT_ID = "11111111-2222-3333-4444-555555555555";
    private static final OtpPurpose PURPOSE = OtpPurpose.REGISTER;
    private static final String OTP_KEY = RedisKeys.authOtp(PURPOSE.name(), ACCOUNT_ID);
    private static final String COOLDOWN_KEY = RedisKeys.authOtpCooldown(PURPOSE.name(), ACCOUNT_ID);

    @Mock
    private StringRedisTemplate redis;
    @Mock
    private HashOperations<String, Object, Object> hashOps;
    @Mock
    private ValueOperations<String, String> valueOps;
    @Mock
    private MailService mailService;

    private OtpService otpService;

    @BeforeEach
    void setUp() {
        OtpProperties properties = new OtpProperties();
        properties.setHmacSecret("test-secret");
        properties.setTtl(Duration.ofMinutes(5));
        properties.setResendCooldown(Duration.ofSeconds(60));
        properties.setMaxAttempts(5);
        otpService = new OtpService(redis, properties, mailService);
    }

    @Test
    void verify_wrongCode_decrementsRemainingAttempts() {
        when(redis.opsForHash()).thenReturn(hashOps);
        when(hashOps.entries(OTP_KEY)).thenReturn(storedOtp("not-the-right-hash", 0));
        when(hashOps.increment(OTP_KEY, OtpService.FIELD_ATTEMPTS, 1)).thenReturn(1L);
        when(hashOps.hasKey(OTP_KEY, OtpService.FIELD_CODE_HASH)).thenReturn(true);

        assertThatThrownBy(() -> otpService.verifyOtp(ACCOUNT_ID, PURPOSE, "000000"))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(AuthErrorCode.OTP_INVALID);
                    assertThat(ex.getArgs()).containsExactly(4L);
                    assertThat(ex.getDetails()).containsEntry("remainingAttempts", 4L);
                });
        verify(redis, never()).delete(OTP_KEY);
    }

    @Test
    void verify_fifthWrongCode_deletesOtp() {
        when(redis.opsForHash()).thenReturn(hashOps);
        when(hashOps.entries(OTP_KEY)).thenReturn(storedOtp("not-the-right-hash", 4));
        when(hashOps.increment(OTP_KEY, OtpService.FIELD_ATTEMPTS, 1)).thenReturn(5L);
        when(hashOps.hasKey(OTP_KEY, OtpService.FIELD_CODE_HASH)).thenReturn(true);

        assertThatThrownBy(() -> otpService.verifyOtp(ACCOUNT_ID, PURPOSE, "000000"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(AuthErrorCode.OTP_TOO_MANY_ATTEMPTS));
        verify(redis).delete(OTP_KEY);
    }

    @Test
    void verify_missingOtp_throwsExpired() {
        when(redis.opsForHash()).thenReturn(hashOps);
        when(hashOps.entries(OTP_KEY)).thenReturn(Map.of());

        assertThatThrownBy(() -> otpService.verifyOtp(ACCOUNT_ID, PURPOSE, "123456"))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(AuthErrorCode.OTP_EXPIRED_OR_NOT_FOUND));
    }

    @Test
    void send_beforeCooldownEnds_isRejectedWithRetryAfter() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.setIfAbsent(eq(COOLDOWN_KEY), anyString(), any(Duration.class))).thenReturn(false);
        when(redis.getExpire(COOLDOWN_KEY, TimeUnit.SECONDS)).thenReturn(42L);

        assertThatThrownBy(() -> otpService.sendOtp(ACCOUNT_ID, "runner@gmail.com", PURPOSE))
                .isInstanceOfSatisfying(AppException.class, ex -> {
                    assertThat(ex.getErrorCode()).isEqualTo(AuthErrorCode.OTP_RESEND_TOO_SOON);
                    assertThat(ex.getArgs()).containsExactly(42L);
                    assertThat(ex.getDetails()).containsEntry("retryAfterSeconds", 42L);
                });
        verify(mailService, never()).sendOtpEmail(anyString(), any(), anyString(), any());
        verify(redis, never()).opsForHash();
    }

    @Test
    @SuppressWarnings("unchecked")
    void send_thenVerifyCorrectCode_storesOnlyHashAndClearsKeys() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(redis.opsForHash()).thenReturn(hashOps);
        when(valueOps.setIfAbsent(eq(COOLDOWN_KEY), anyString(), any(Duration.class))).thenReturn(true);

        OtpSentResponse response = otpService.sendOtp(ACCOUNT_ID, "runner@gmail.com", PURPOSE);
        assertThat(response.getMaskedEmail()).isEqualTo("ru***@gmail.com");
        assertThat(response.getOtpExpiresInSeconds()).isEqualTo(300);

        ArgumentCaptor<Map<Object, Object>> stored = ArgumentCaptor.forClass(Map.class);
        verify(hashOps).putAll(eq(OTP_KEY), stored.capture());
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(mailService).sendOtpEmail(eq("runner@gmail.com"), eq(PURPOSE), code.capture(), any(Locale.class));

        // Redis chỉ giữ bản băm, không giữ mã gốc
        assertThat(code.getValue()).matches("^[0-9]{6}$");
        assertThat(stored.getValue().values()).doesNotContain(code.getValue());

        when(hashOps.entries(OTP_KEY)).thenReturn(stored.getValue());
        otpService.verifyOtp(ACCOUNT_ID, PURPOSE, code.getValue());
        verify(redis).delete(List.of(OTP_KEY, COOLDOWN_KEY));
    }

    private static Map<Object, Object> storedOtp(String codeHash, int attempts) {
        Map<Object, Object> map = new HashMap<>();
        map.put(OtpService.FIELD_CODE_HASH, codeHash);
        map.put(OtpService.FIELD_ATTEMPTS, String.valueOf(attempts));
        return map;
    }
}
