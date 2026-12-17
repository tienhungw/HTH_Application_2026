package DoAn2026.Common.Configuration;

import DoAn2026.Common.Event.OutboxRelay;
import DoAn2026.Common.Event.OutboxStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transactional Outbox, chỉ bật ở service đặt app.outbox.enabled=true. Service đó phải có bảng outbox_events
 * (migration của từng service). Không bật thì EventPublisher gửi thẳng sau commit.
 */
@AutoConfiguration
@ConditionalOnClass(name = {
        "org.springframework.kafka.core.KafkaTemplate",
        "org.springframework.jdbc.core.JdbcTemplate"})
@ConditionalOnProperty(name = "app.outbox.enabled", havingValue = "true")
public class CommonOutboxAutoConfiguration {

    @Bean
    public OutboxRelay outboxRelay(JdbcTemplate jdbcTemplate, KafkaTemplate<String, Object> kafkaTemplate,
                                   PlatformTransactionManager transactionManager, ObjectMapper objectMapper) {
        return new OutboxRelay(new OutboxStore(jdbcTemplate), kafkaTemplate,
                new TransactionTemplate(transactionManager), objectMapper);
    }
}
