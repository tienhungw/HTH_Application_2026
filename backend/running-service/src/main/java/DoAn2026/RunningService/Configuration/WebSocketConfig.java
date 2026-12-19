package DoAn2026.RunningService.Configuration;

import DoAn2026.Common.Security.BlockingTokenRevocationChecker;
import DoAn2026.Common.Security.JwtAccessTokenVerifier;
import DoAn2026.Common.Security.StompAuthChannelInterceptor;
import DoAn2026.Common.Security.StompSessionRegistry;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Đẩy số liệu buổi chạy cho app bằng STOMP (simple broker, một instance). App không hỏi vị trí liên tục:
 * chỉ subscribe /user/queue/run-live và /user/queue/run-events.
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    public static final String ENDPOINT = "/ws/running";
    public static final String USER_QUEUE_PREFIX = "/user/queue/";
    public static final String APP_PREFIX = "/app/";

    private final JwtAccessTokenVerifier tokenVerifier;
    private final BlockingTokenRevocationChecker revocationChecker;
    private final StompSessionRegistry sessionRegistry;
    private final RunningProperties runningProperties;

    // WebSocket thuần, không SockJS: React Native dùng WebSocket gốc
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint(ENDPOINT).setAllowedOriginPatterns("*");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Heartbeat hai chiều để phát hiện kết nối chết (mạng di động hay rớt mà không đóng socket)
        long heartbeat = runningProperties.getStompHeartbeat().toMillis();
        ThreadPoolTaskScheduler heartbeatScheduler = new ThreadPoolTaskScheduler();
        heartbeatScheduler.setPoolSize(1);
        heartbeatScheduler.setThreadNamePrefix("stomp-heartbeat-");
        heartbeatScheduler.initialize();

        registry.enableSimpleBroker("/queue")
                .setHeartbeatValue(new long[]{heartbeat, heartbeat})
                .setTaskScheduler(heartbeatScheduler);
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    // Giữ WebSocketSession để đóng phiên cũ khi tài khoản đăng nhập ở nơi khác (SESSION_REPLACED)
    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.addDecoratorFactory(sessionRegistry);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(
                new StompAuthChannelInterceptor(tokenVerifier, revocationChecker, sessionRegistry),
                new ClientDestinationInterceptor());
    }

    /**
     * Như Social: SUBSCRIBE chỉ vào /user/queue/... (Spring đổi thành hàng đợi riêng của phiên đã xác thực,
     * không nghe được buổi chạy của người khác); SEND chỉ tới /app/... (gửi thẳng /queue/... sẽ giả được tin
     * đẩy tới người khác).
     */
    static class ClientDestinationInterceptor implements ChannelInterceptor {

        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (accessor == null || accessor.getCommand() == null) {
                return message;
            }
            String destination = accessor.getDestination();
            if (accessor.getCommand() == StompCommand.SUBSCRIBE
                    && (destination == null || !destination.startsWith(USER_QUEUE_PREFIX))) {
                throw new MessagingException("Subscription to " + destination + " is not allowed");
            }
            if (accessor.getCommand() == StompCommand.SEND
                    && (destination == null || !destination.startsWith(APP_PREFIX))) {
                throw new MessagingException("Sending to " + destination + " is not allowed");
            }
            return message;
        }
    }
}
