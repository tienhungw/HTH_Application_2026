package DoAn2026.ClubService.Configuration;

import DoAn2026.ClubService.Configuration.ClubServiceProperties.CloudinaryProperties;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.ClubProperties;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.RunningServiceClientProperties;
import DoAn2026.ClubService.Configuration.ClubServiceProperties.SocialServiceClientProperties;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.Common.Media.CloudinaryClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Clock;

/**
 * Bean riêng của Club. SecurityFilterChain dùng mặc định của common-lib (REST đã được Gateway xác thực).
 */
@Slf4j
@Configuration
@EnableConfigurationProperties({CloudinaryProperties.class, SocialServiceClientProperties.class, ClubProperties.class,
        RunningServiceClientProperties.class})
public class ClubConfig {

    public static final String SOCIAL_SERVICE_REST_CLIENT = "socialServiceRestClient";
    public static final String RUNNING_SERVICE_REST_CLIENT = "runningServiceRestClient";

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    // Xóa ảnh chạy nền trên luồng riêng (trước đây @Async), không đăng ký thành bean Executor để không đổi cách
    // các @Async khác của service chọn executor
    @Bean
    public CloudinaryClient cloudinaryClient(CloudinaryProperties properties, Clock clock) {
        if (!properties.isConfigured()) {
            log.warn("Cloudinary is not configured: club avatar uploads are unavailable");
        }
        return new CloudinaryClient(CloudinaryClient.newCloudinary(properties), properties, clock,
                new SimpleAsyncTaskExecutor("cloudinary-delete-"),
                ClubErrorCode.MEDIA_UPLOAD_UNAVAILABLE, ClubErrorCode.INVALID_MEDIA);
    }

    // RestClient.Builder của Spring Boot: dùng ObjectMapper của ứng dụng (có VietnamTimeModule), đọc được
    // timestamp "…+07:00" của ApiResponse. RestClient.builder() tĩnh dùng ObjectMapper mặc định → lỗi đọc response.
    @Bean(RUNNING_SERVICE_REST_CLIENT)
    public RestClient runningServiceRestClient(RestClient.Builder builder, RunningServiceClientProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getTimeout());
        factory.setReadTimeout(properties.getTimeout());
        return builder.clone().baseUrl(properties.getBaseUrl()).requestFactory(factory).build();
    }

    @Bean(SOCIAL_SERVICE_REST_CLIENT)
    public RestClient socialServiceRestClient(RestClient.Builder builder, SocialServiceClientProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getTimeout());
        factory.setReadTimeout(properties.getTimeout());
        return builder.clone().baseUrl(properties.getBaseUrl()).requestFactory(factory).build();
    }
}
