package DoAn2026.Common.Configuration;

import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.ProcessedEvent;
import DoAn2026.Common.Event.ProcessedEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * Chống xử lý trùng event Kafka cho service có JPA: đăng ký gói DoAn2026.Common.Event vào danh sách gói
 * auto-configuration để Spring Boot quét được entity ProcessedEvent và ProcessedEventRepository cùng với gói của
 * service (không cần @EntityScan/@EnableJpaRepositories ở từng service). Phải chạy trước Hibernate và Spring Data JPA
 * vì hai auto-configuration đó đọc danh sách gói lúc khởi tạo.
 */
@AutoConfiguration(beforeName = {
        "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration",
        "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration"})
@ConditionalOnClass(name = {
        "jakarta.persistence.EntityManager",
        "org.springframework.data.jpa.repository.JpaRepository"})
@AutoConfigurationPackage(basePackageClasses = ProcessedEvent.class)
public class CommonEventAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public IdempotentEventHandler idempotentEventHandler(ProcessedEventRepository processedEventRepository,
                                                         ObjectMapper objectMapper) {
        return new IdempotentEventHandler(processedEventRepository, objectMapper);
    }
}
