package DoAn2026.SocialService.Configuration;

import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Security.BlockingTokenRevocationChecker;
import DoAn2026.Common.Security.JwtAccessTokenVerifier;
import DoAn2026.Common.Security.StompSessionRegistry;
import DoAn2026.SocialService.Client.AndroidGatewaySmsSender;
import DoAn2026.SocialService.Client.EsmsSmsSender;
import DoAn2026.SocialService.Client.ExpoPushSender;
import DoAn2026.SocialService.Client.LogPushSender;
import DoAn2026.SocialService.Client.LogSmsSender;
import DoAn2026.SocialService.Client.PushSender;
import DoAn2026.SocialService.Client.SmsSender;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.CloudinaryProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.JwtProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.RunningServiceClientProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SmsProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.SocialProperties;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.UserServiceClientProperties;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.Executor;

/**
 * Bean riêng của Social. SecurityFilterChain dùng mặc định của common-lib (REST đã được Gateway xác thực);
 * WebSocket xác thực ở khung CONNECT (WebSocketConfig).
 */
@Slf4j
@Configuration
@EnableConfigurationProperties({JwtProperties.class, CloudinaryProperties.class, UserServiceClientProperties.class,
        RunningServiceClientProperties.class, PushProperties.class, SmsProperties.class, SocialProperties.class})
public class SocialConfig {

    public static final String PUSH_EXECUTOR = "pushExecutor";
    public static final String USER_SERVICE_REST_CLIENT = "userServiceRestClient";
    public static final String RUNNING_SERVICE_REST_CLIENT = "runningServiceRestClient";
    private static final String EXPO_BASE_URL = "https://exp.host";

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

    // Gửi push gọi HTTP ra ngoài: pool riêng để Expo chậm không giữ thread xử lý request hay listener Kafka
    @Bean(name = PUSH_EXECUTOR)
    public Executor pushExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("push-");
        executor.initialize();
        return executor;
    }

    // Xóa tệp chạy nền trên luồng riêng (trước đây @Async), không đăng ký thành bean Executor để không đổi cách
    // các @Async khác của service chọn executor
    @Bean
    public CloudinaryClient cloudinaryClient(CloudinaryProperties properties, Clock clock) {
        if (!properties.isConfigured()) {
            log.warn("Cloudinary is not configured: chat media, article cover and report attachment uploads are unavailable");
        }
        return new CloudinaryClient(CloudinaryClient.newCloudinary(properties), properties, clock,
                new SimpleAsyncTaskExecutor("cloudinary-delete-"),
                SocialErrorCode.MEDIA_UPLOAD_UNAVAILABLE, SocialErrorCode.INVALID_MEDIA);
    }

    @Bean(USER_SERVICE_REST_CLIENT)
    public RestClient userServiceRestClient(RestClient.Builder builder, UserServiceClientProperties properties) {
        return restClient(builder, properties.getBaseUrl(), properties.getTimeout());
    }

    @Bean(RUNNING_SERVICE_REST_CLIENT)
    public RestClient runningServiceRestClient(RestClient.Builder builder, RunningServiceClientProperties properties) {
        return restClient(builder, properties.getBaseUrl(), properties.getTimeout());
    }

    @Bean
    public PushSender pushSender(PushProperties properties, ObjectMapper objectMapper) {
        if (PushProperties.PROVIDER_EXPO.equalsIgnoreCase(properties.getProvider())) {
            log.info("Push provider: Expo");
            return new ExpoPushSender(restClient(EXPO_BASE_URL, Duration.ofSeconds(10)), properties, objectMapper);
        }
        log.info("Push provider: LOG (notifications are only written to the log)");
        return new LogPushSender();
    }

    @Bean
    public SmsSender smsSender(SmsProperties properties, ObjectMapper objectMapper) {
        if (SmsProperties.PROVIDER_ESMS.equalsIgnoreCase(properties.getProvider())) {
            log.info("SMS provider: eSMS (fixed-number SMS, type 8)");
            return new EsmsSmsSender(restClient(properties.getBaseUrl(), properties.getTimeout()), properties, objectMapper);
        }
        if (SmsProperties.PROVIDER_ANDROID_GATEWAY.equalsIgnoreCase(properties.getProvider())) {
            log.info("SMS provider: Android phone (SMS Gateway for Android)");
            String baseUrl = AndroidGatewaySmsSender.normalizeBaseUrl(properties.getGatewayUrl());
            return new AndroidGatewaySmsSender(restClient(baseUrl, properties.getTimeout()), properties, objectMapper);
        }
        log.info("SMS provider: LOG (SOS SMS are only written to the log)");
        return new LogSmsSender();
    }

    // RestClient.Builder của Spring Boot: dùng ObjectMapper của ứng dụng (có VietnamTimeModule), đọc được
    // timestamp "…+07:00" của ApiResponse. RestClient.builder() tĩnh dùng ObjectMapper mặc định → lỗi đọc response.
    // Dịch vụ bên ngoài (Expo, eSMS, SMS Gateway): không đọc ApiResponse của hệ thống, giữ RestClient mặc định như trước
    private static RestClient restClient(String baseUrl, Duration timeout) {
        return restClient(RestClient.builder(), baseUrl, timeout);
    }

    private static RestClient restClient(RestClient.Builder builder, String baseUrl, Duration timeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        return builder.clone().baseUrl(baseUrl).requestFactory(factory).build();
    }
}
