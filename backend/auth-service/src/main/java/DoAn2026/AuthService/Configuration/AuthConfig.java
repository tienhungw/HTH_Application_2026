package DoAn2026.AuthService.Configuration;

import DoAn2026.AuthService.Configuration.AuthProperties.AdminProperties;
import DoAn2026.AuthService.Configuration.AuthProperties.JwtProperties;
import DoAn2026.AuthService.Configuration.AuthProperties.LoginProperties;
import DoAn2026.AuthService.Configuration.AuthProperties.OtpProperties;
import DoAn2026.AuthService.Configuration.AuthProperties.SessionProperties;
import DoAn2026.AuthService.Configuration.AuthProperties.SocialProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.util.concurrent.Executor;

/**
 * Bean riêng của Auth. SecurityFilterChain dùng mặc định của common-lib (đường dẫn công khai khai báo
 * ở app.security.public-paths); StringRedisTemplate và pool cho @Scheduled do Spring Boot tự tạo.
 */
@Configuration
@EnableConfigurationProperties({JwtProperties.class, OtpProperties.class, LoginProperties.class, AdminProperties.class,
        SessionProperties.class, SocialProperties.class})
public class AuthConfig {

    public static final String MAIL_EXECUTOR = "mailExecutor";
    public static final String SOCIAL_REST_CLIENT = "socialRestClient";

    // Cost 10: khoảng 60-100ms mỗi lần băm, đủ chậm để chống brute force mà không làm chậm đăng nhập
    private static final int BCRYPT_STRENGTH = 10;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    // Gửi mail chạy trên pool riêng để SMTP chậm không giữ thread xử lý request
    @Bean(name = MAIL_EXECUTOR)
    public Executor mailExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(5);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("mail-");
        executor.initialize();
        return executor;
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    // Gọi Google (JWKS) và Facebook (Graph API): quá app.social.timeout thì trả SOCIAL_PROVIDER_UNAVAILABLE
    @Bean(SOCIAL_REST_CLIENT)
    public RestClient socialRestClient(SocialProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getTimeout());
        factory.setReadTimeout(properties.getTimeout());
        return RestClient.builder().requestFactory(factory).build();
    }
}
