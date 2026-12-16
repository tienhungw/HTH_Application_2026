package DoAn2026.DeviceService.Configuration;

import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.MqttProperties;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.UserServiceClientProperties;
import DoAn2026.DeviceService.Utils.StripedExecutor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Clock;

/**
 * Bean riêng của Device. SecurityFilterChain dùng mặc định của common-lib; StringRedisTemplate do Spring Boot tạo.
 */
@Configuration
@EnableConfigurationProperties({MqttProperties.class, DeviceProperties.class, UserServiceClientProperties.class})
public class DeviceConfig {

    public static final String USER_SERVICE_REST_CLIENT = "userServiceRestClient";

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    // Mỗi thiết bị luôn rơi vào cùng một worker: bản tin của một thiết bị xử lý tuần tự, thiết bị khác chạy song song
    @Bean(destroyMethod = "shutdown")
    public StripedExecutor ingestExecutor(MqttProperties properties) {
        return new StripedExecutor("mqtt-ingest-", properties.getIngestWorkers(), properties.getIngestQueueCapacity());
    }

    // RestClient.Builder của Spring Boot: dùng ObjectMapper của ứng dụng (có VietnamTimeModule), đọc được
    // timestamp "…+07:00" của ApiResponse. RestClient.builder() tĩnh dùng ObjectMapper mặc định → lỗi đọc response.
    @Bean(USER_SERVICE_REST_CLIENT)
    public RestClient userServiceRestClient(RestClient.Builder builder, UserServiceClientProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getTimeout());
        factory.setReadTimeout(properties.getTimeout());
        return builder.clone()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(factory)
                .build();
    }
}
