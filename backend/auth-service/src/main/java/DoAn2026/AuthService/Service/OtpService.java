package DoAn2026.AuthService.Service;

import DoAn2026.AuthService.Configuration.AuthProperties.OtpProperties;
import DoAn2026.AuthService.Dto.Response.OtpSentResponse;
import DoAn2026.AuthService.Enums.OtpPurpose;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.AuthService.Utils.MaskUtils;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Utils.TransactionUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * OTP 6 chữ số lưu trong Redis hash auth:otp:{purpose}:{accountId} (codeHash, attempts).
 * Chỉ lưu HMAC của mã: lộ Redis cũng không đọc được mã đang chờ.
 */
@Service
@RequiredArgsConstructor
public class OtpService {

    static final String FIELD_CODE_HASH = "codeHash";
    static final String FIELD_ATTEMPTS = "attempts";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int CODE_BOUND = 1_000_000;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;
    private final OtpProperties properties;
    private final MailService mailService;

    public OtpSentResponse sendOtp(String accountId, String email, OtpPurpose purpose) {
        // SET NX nguyên tử: hai request gửi lại cùng lúc thì chỉ một request được gửi mã
        String cooldownKey = RedisKeys.authOtpCooldown(purpose.name(), accountId);
        Boolean acquired = redis.opsForValue().setIfAbsent(cooldownKey, "1", properties.getResendCooldown());
        if (!Boolean.TRUE.equals(acquired)) {
            Long ttl = redis.getExpire(cooldownKey, TimeUnit.SECONDS);
            long retryAfter = (ttl == null || ttl < 1) ? 1 : ttl;
            throw new AppException(AuthErrorCode.OTP_RESEND_TOO_SOON, new Object[]{retryAfter},
                    Map.of("retryAfterSeconds", retryAfter));
        }

        String code = String.format("%06d", RANDOM.nextInt(CODE_BOUND));
        String otpKey = RedisKeys.authOtp(purpose.name(), accountId);
        // Ghi đè hash cũ: mã mới vô hiệu hóa mã gửi trước đó và reset số lần thử
        redis.opsForHash().putAll(otpKey, Map.of(
                FIELD_CODE_HASH, hash(accountId, purpose, code),
                FIELD_ATTEMPTS, "0"));
        redis.expire(otpKey, properties.getTtl());

        // Chỉ gửi mail sau khi transaction commit, tránh gửi mã cho tài khoản bị rollback
        Locale locale = LocaleContextHolder.getLocale();
        TransactionUtils.runAfterCommit(() -> mailService.sendOtpEmail(email, purpose, code, locale));

        return buildResponse(MaskUtils.maskEmail(email));
    }

    public void verifyOtp(String accountId, OtpPurpose purpose, String code) {
        String otpKey = RedisKeys.authOtp(purpose.name(), accountId);
        Map<Object, Object> entries = redis.opsForHash().entries(otpKey);
        if (entries == null || entries.isEmpty()) {
            throw new AppException(AuthErrorCode.OTP_EXPIRED_OR_NOT_FOUND);
        }

        String expected = (String) entries.get(FIELD_CODE_HASH);
        String actual = hash(accountId, purpose, code);
        // So sánh thời gian hằng để không lộ thông tin qua thời gian phản hồi
        if (expected != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8))) {
            redis.delete(List.of(otpKey, RedisKeys.authOtpCooldown(purpose.name(), accountId)));
            return;
        }

        // HINCRBY nguyên tử: nhiều request đoán mã song song vẫn bị đếm đúng
        Long attempts = redis.opsForHash().increment(otpKey, FIELD_ATTEMPTS, 1);
        if (!Boolean.TRUE.equals(redis.opsForHash().hasKey(otpKey, FIELD_CODE_HASH))) {
            // Key vừa hết hạn giữa hai lệnh, HINCRBY đã tạo hash mới không có TTL: dọn đi
            redis.delete(otpKey);
            throw new AppException(AuthErrorCode.OTP_EXPIRED_OR_NOT_FOUND);
        }
        int maxAttempts = properties.getMaxAttempts();
        long used = attempts == null ? maxAttempts : attempts;
        if (used >= maxAttempts) {
            redis.delete(otpKey);
            throw new AppException(AuthErrorCode.OTP_TOO_MANY_ATTEMPTS);
        }
        long remaining = maxAttempts - used;
        throw new AppException(AuthErrorCode.OTP_INVALID, new Object[]{remaining},
                Map.of("remainingAttempts", remaining));
    }

    public OtpSentResponse fakeSentResponse(String maskedEmail) {
        return buildResponse(maskedEmail);
    }

    private OtpSentResponse buildResponse(String maskedEmail) {
        return OtpSentResponse.builder()
                .maskedEmail(maskedEmail)
                .otpExpiresInSeconds(properties.getTtl().toSeconds())
                .resendAvailableInSeconds(properties.getResendCooldown().toSeconds())
                .build();
    }

    // Gắn accountId và purpose vào dữ liệu băm để mã của tài khoản/mục đích này không dùng được cho cái khác
    private String hash(String accountId, OtpPurpose purpose, String code) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(properties.getHmacSecret().getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            byte[] digest = mac.doFinal((accountId + ":" + purpose.name() + ":" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot compute OTP HMAC", e);
        }
    }
}
