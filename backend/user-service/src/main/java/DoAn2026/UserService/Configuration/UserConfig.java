package DoAn2026.UserService.Configuration;

import DoAn2026.Common.Exception.CommonErrorCode;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.UserService.Configuration.UserProperties.CloudinaryProperties;
import DoAn2026.UserService.Configuration.UserProperties.EmergencyContactProperties;
import DoAn2026.UserService.Exception.UserErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Clock;
import java.util.concurrent.Executor;

/**
 * Bean riêng của User: Cloudinary, cache danh mục bệnh lý, pool chạy nền cho tác vụ ảnh.
 */
@Slf4j
@Configuration
@EnableCaching
@EnableConfigurationProperties({CloudinaryProperties.class, EmergencyContactProperties.class})
public class UserConfig {

    /**
     * Cache trong bộ nhớ cho danh mục bệnh lý: gần như không đổi, nhưng màn hình onboarding gọi liên tục.
     * Danh mục chỉ thay đổi qua Flyway nên khởi động lại service là đủ để làm mới cache.
     */
    public static final String MEDICAL_CONDITIONS_CACHE = "medicalConditions";

    public static final String MEDIA_EXECUTOR = "mediaExecutor";

    @Bean
    public CacheManager cacheManager() {
        return new ConcurrentMapCacheManager(MEDICAL_CONDITIONS_CACHE);
    }

    // Xóa ảnh trên Cloudinary chạy nền: gọi HTTP ra ngoài không được làm chậm request của người dùng
    @Bean(name = MEDIA_EXECUTOR)
    public Executor mediaExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(3);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("media-");
        executor.initialize();
        return executor;
    }

    // Chưa cấu hình: API avatar trả INTERNAL_ERROR như trước; ảnh sai thư mục/cloud trả INVALID_AVATAR
    @Bean
    public CloudinaryClient cloudinaryClient(CloudinaryProperties properties,
                                             @Qualifier(MEDIA_EXECUTOR) Executor mediaExecutor) {
        if (!properties.isConfigured()) {
            log.warn("Cloudinary is not configured (CLOUDINARY_CLOUD_NAME / API_KEY / API_SECRET): avatar APIs will be unavailable");
        }
        return new CloudinaryClient(CloudinaryClient.newCloudinary(properties), properties, Clock.systemUTC(),
                mediaExecutor, CommonErrorCode.INTERNAL_ERROR, UserErrorCode.INVALID_AVATAR);
    }
}
