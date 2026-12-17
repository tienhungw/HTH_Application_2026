package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.CommonErrorCode;
import DoAn2026.Common.Security.StompAuthChannelInterceptor.StompPrincipal;
import DoAn2026.SocialService.Dto.Realtime.TypingEvent;
import DoAn2026.SocialService.Dto.Realtime.TypingRequest;
import DoAn2026.SocialService.Entity.Conversation;
import DoAn2026.SocialService.Repository.ConversationRepository;
import DoAn2026.SocialService.Service.RealtimePublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nhận khung STOMP từ client. Chỉ có "đang nhập": không lưu database, chỉ chuyển tiếp cho người kia.
 */
@Slf4j
@Controller
public class ChatStompController {

    // App gửi typing mỗi lần gõ phím: giới hạn mỗi người 1 sự kiện/giây/cuộc trò chuyện
    static final long TYPING_MIN_INTERVAL_MILLIS = 1_000;
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final ConversationRepository conversationRepository;
    private final RealtimePublisher realtimePublisher;
    private final MessageSource messageSource;
    private final Clock clock;
    private final Map<String, Long> lastTypingAt = new ConcurrentHashMap<>();

    public ChatStompController(ConversationRepository conversationRepository,
                               RealtimePublisher realtimePublisher,
                               MessageSource messageSource,
                               Clock clock) {
        this.conversationRepository = conversationRepository;
        this.realtimePublisher = realtimePublisher;
        this.messageSource = messageSource;
        this.clock = clock;
    }

    @MessageMapping("/chats.typing")
    public void typing(@Payload TypingRequest request, Principal principal) {
        if (request == null || request.getConversationId() == null || request.getTyping() == null) {
            throw new AppException(CommonErrorCode.VALIDATION_FAILED);
        }
        String me = userIdOf(principal);
        if (!allow(me, request.getConversationId())) {
            return;
        }
        // Không phải thành viên thì bỏ qua im lặng: không cho dò cuộc trò chuyện của người khác
        Conversation conversation = conversationRepository.findById(request.getConversationId())
                .filter(c -> c.isParticipant(me))
                .orElse(null);
        if (conversation == null) {
            return;
        }
        realtimePublisher.send(conversation.otherParticipant(me), RealtimePublisher.TYPING,
                new TypingEvent(conversation.getId(), me, request.getTyping()));
    }

    @MessageExceptionHandler
    @SendToUser(destinations = RealtimePublisher.ERRORS, broadcast = false)
    public ApiResponse<Object> handleError(Exception ex) {
        if (ex instanceof AppException appException) {
            String key = appException.getErrorCode().getMessageKey();
            return ApiResponse.error(appException.getErrorCode().getCode(),
                    messageSource.getMessage(key, appException.getArgs(), key, LocaleContextHolder.getLocale()));
        }
        log.warn("STOMP handler error: {}", ex.getMessage());
        String key = CommonErrorCode.INTERNAL_ERROR.getMessageKey();
        return ApiResponse.error(CommonErrorCode.INTERNAL_ERROR.getCode(),
                messageSource.getMessage(key, null, key, LocaleContextHolder.getLocale()));
    }

    boolean allow(String userId, String conversationId) {
        long now = clock.millis();
        if (lastTypingAt.size() > MAX_TRACKED_KEYS) {
            // Dọn mốc cũ để bộ nhớ không tăng mãi
            lastTypingAt.entrySet().removeIf(e -> now - e.getValue() > TYPING_MIN_INTERVAL_MILLIS);
        }
        String key = userId + ":" + conversationId;
        Long previous = lastTypingAt.get(key);
        if (previous != null && now - previous < TYPING_MIN_INTERVAL_MILLIS) {
            return false;
        }
        lastTypingAt.put(key, now);
        return true;
    }

    private static String userIdOf(Principal principal) {
        if (principal instanceof StompPrincipal stompPrincipal) {
            return stompPrincipal.getUserId();
        }
        throw new AppException(CommonErrorCode.UNAUTHENTICATED);
    }
}
