package DoAn2026.RunningService.Configuration;

import DoAn2026.Common.Security.BlockingTokenRevocationChecker;
import DoAn2026.Common.Security.StompSessionRegistry;
import DoAn2026.Common.Security.JwtAccessTokenVerifier;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.ClientProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.DeviceServiceClientProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.JwtProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RouteServiceClientProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.SocialServiceClientProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.UserServiceClientProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.util.concurrent.Executor;

/**
 * Bean riêng của Running. SecurityFilterChain dùng mặc định của common-lib (REST đã được Gateway xác thực);
 * WebSocket xác thực ở khung CONNECT (WebSocketConfig).
 */
@Slf4j
@Configuration
@EnableConfigurationProperties({JwtProperties.class, DeviceServiceClientProperties.class,
        UserServiceClientProperties.class, RouteServiceClientProperties.class, SocialServiceClientProperties.class,
        RunningProperties.class})
public class RunningConfig {

    public static final String DEVICE_SERVICE_REST_CLIENT = "deviceServiceRestClient";
    public static final String USER_SERVICE_REST_CLIENT = "userServiceRestClient";
    public static final String ROUTE_SERVICE_REST_CLIENT = "routeServiceRestClient";
    public static final String SOCIAL_SERVICE_REST_CLIENT = "socialServiceRestClient";
    public static final String INTEGRATION_EXECUTOR = "integrationExecutor";

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public JwtAccessTokenVerifier jwtAccessTokenVerifier(JwtProperties properties) {
        JwtAccessTokenVerifier verifier = new JwtAccessTokenVerifier(properties.getPublicKey());
        if (!verifier.isConfigured()) {
            log.error("JWT_PUBLIC_KEY is not set: every WebSocket (STOMP) connection will be rejected");
        }
        return verifier;
    }

    @Bean
    public BlockingTokenRevocationChecker blockingTokenRevocationChecker(StringRedisTemplate redis) {
        return new BlockingTokenRevocationChecker(redis);
    }

    // Phiên STOMP đang mở theo userId + sid: đóng phiên cũ khi tài khoản đăng nhập ở nơi khác (auth.session-replaced)
    @Bean
    public StompSessionRegistry stompSessionRegistry() {
        return new StompSessionRegistry();
    }

    // Gọi HTTP không quan trọng (ghi nhận tuyến được chọn) chạy ở pool riêng, không giữ thread xử lý request
    @Bean(name = INTEGRATION_EXECUTOR)
    public Executor integrationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("integration-");
        executor.initialize();
        return executor;
    }

    @Bean(DEVICE_SERVICE_REST_CLIENT)
    public RestClient deviceServiceRestClient(RestClient.Builder builder, DeviceServiceClientProperties properties) {
        return restClient(builder, properties);
    }

    @Bean(USER_SERVICE_REST_CLIENT)
    public RestClient userServiceRestClient(RestClient.Builder builder, UserServiceClientProperties properties) {
        return restClient(builder, properties);
    }

    @Bean(ROUTE_SERVICE_REST_CLIENT)
    public RestClient routeServiceRestClient(RestClient.Builder builder, RouteServiceClientProperties properties) {
        return restClient(builder, properties);
    }

    @Bean(SOCIAL_SERVICE_REST_CLIENT)
    public RestClient socialServiceRestClient(RestClient.Builder builder, SocialServiceClientProperties properties) {
        return restClient(builder, properties);
    }

    // RestClient.Builder của Spring Boot: dùng ObjectMapper của ứng dụng (có VietnamTimeModule), đọc được
    // timestamp "…+07:00" của ApiResponse. RestClient.builder() tĩnh dùng ObjectMapper mặc định → lỗi đọc response.
    private static RestClient restClient(RestClient.Builder builder, ClientProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getTimeout());
        factory.setReadTimeout(properties.getTimeout());
        return builder.clone().baseUrl(properties.getBaseUrl()).requestFactory(factory).build();
    }
}
