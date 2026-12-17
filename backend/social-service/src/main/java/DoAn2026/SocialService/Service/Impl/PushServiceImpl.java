package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Client.PushSender.PushMessage;
import DoAn2026.SocialService.Client.PushSender;
import DoAn2026.SocialService.Configuration.SocialConfig;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import DoAn2026.SocialService.Dto.Request.RegisterPushTokenRequest;
import DoAn2026.SocialService.Dto.Request.UnregisterPushTokenRequest;
import DoAn2026.SocialService.Entity.PushToken;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Repository.PushTokenRepository;
import DoAn2026.SocialService.Service.PushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Gửi push và quản lý token push. Gộp PushTokenServiceImpl và lớp PushService cũ.
 */
@Slf4j
@Service
public class PushServiceImpl implements PushService {

    private static final Pattern EXPO_TOKEN = Pattern.compile("^Expo(nent)?PushToken\\[[A-Za-z0-9_-]+\\]$");

    private final PushTokenRepository tokenRepository;
    private final PushSender pushSender;
    private final PushProperties pushProperties;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public PushServiceImpl(PushTokenRepository tokenRepository,
                           PushSender pushSender,
                           PushProperties pushProperties,
                           Clock clock,
                           PlatformTransactionManager transactionManager) {
        this.tokenRepository = tokenRepository;
        this.pushSender = pushSender;
        this.pushProperties = pushProperties;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * Hai request cùng token chạy song song (app gọi lại khi mạng chập chờn): unique ux_push_tokens_token chặn
     * một bên; bên đó chạy lại trong transaction mới, lúc này đọc được dòng vừa tạo và gán lại.
     */
    @Override
    public void register(RegisterPushTokenRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        String token = request.getToken().trim();
        if (PushProperties.PROVIDER_EXPO.equalsIgnoreCase(pushProperties.getProvider())
                && !EXPO_TOKEN.matcher(token).matches()) {
            throw new AppException(SocialErrorCode.PUSH_TOKEN_INVALID);
        }
        try {
            transaction.executeWithoutResult(status -> upsert(me, token, request));
        } catch (DataIntegrityViolationException e) {
            transaction.executeWithoutResult(status -> upsert(me, token, request));
        }
    }

    @Override
    @Transactional
    public void unregister(UnregisterPushTokenRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        tokenRepository.findByToken(request.getToken().trim())
                .filter(t -> t.getUserId().equals(me))
                .ifPresent(tokenRepository::delete);
    }

    @Override
    @Transactional
    public int removeTokensBefore(String userId, LocalDateTime before) {
        int removed = tokenRepository.deleteByUserIdAndLastUsedAtBefore(userId, before);
        if (removed > 0) {
            log.info("Removed {} push token(s) of user {} after login on another device", removed, userId);
        }
        return removed;
    }

    private void upsert(String me, String token, RegisterPushTokenRequest request) {
        LocalDateTime now = TimeUtils.now(clock);
        String deviceName = TextUtils.trimToNull(request.getDeviceName());
        PushToken existing = tokenRepository.findByToken(token).orElse(null);
        if (existing == null) {
            tokenRepository.saveAndFlush(PushToken.builder()
                    .userId(me)
                    .token(token)
                    .platform(request.getPlatform())
                    .deviceName(deviceName)
                    .lastUsedAt(now)
                    .build());
        } else {
            if (!existing.getUserId().equals(me)) {
                // Người trước không đăng xuất trên máy này: không để họ tiếp tục nhận push của máy
                log.info("Push token reassigned from user {} to user {}", existing.getUserId(), me);
            }
            existing.setUserId(me);
            existing.setPlatform(request.getPlatform());
            existing.setDeviceName(deviceName);
            existing.setLastUsedAt(now);
        }
        removeOldestOverLimit(me);
    }

    // Quá giới hạn thiết bị thì bỏ token lâu không dùng nhất (thường là máy cũ đã gỡ app)
    private void removeOldestOverLimit(String me) {
        List<PushToken> tokens = tokenRepository.findByUserIdOrderByLastUsedAtAsc(me);
        int excess = tokens.size() - pushProperties.getMaxTokensPerUser();
        if (excess > 0) {
            tokenRepository.deleteAll(tokens.subList(0, excess));
        }
    }

    // ---------- Gửi push (trước đây lớp PushService) ----------

    @Override
    @Async(SocialConfig.PUSH_EXECUTOR)
    public void sendToUsers(Collection<String> userIds, String title, String body, Map<String, String> data) {
        if (userIds.isEmpty()) {
            return;
        }
        try {
            List<PushToken> tokens = tokenRepository.findByUserIdIn(userIds);
            if (tokens.isEmpty()) {
                return;
            }
            List<PushMessage> messages = new ArrayList<>(tokens.size());
            for (PushToken token : tokens) {
                messages.add(new PushMessage(token.getToken(), title, body, data));
            }
            List<String> invalid = pushSender.send(messages);
            if (!invalid.isEmpty()) {
                removeTokens(invalid);
            }
        } catch (Exception e) {
            log.warn("Push delivery failed: {}", e.getMessage());
        }
    }

    private void removeTokens(Collection<String> tokens) {
        int removed = tokenRepository.deleteByTokenIn(tokens);
        log.info("Removed {} unregistered push token(s)", removed);
    }
}
