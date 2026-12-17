package DoAn2026.Common.Configuration;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.EventOutbox;
import DoAn2026.Common.Event.EventPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.JacksonUtils;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.ExponentialBackOff;

import java.util.HashMap;
import java.util.Map;

/**
 * Producer/consumer Kafka dùng chung và EventPublisher, chỉ nạp khi service có spring-kafka.
 * Chạy trước KafkaAutoConfiguration để thay producerFactory/kafkaTemplate/consumerFactory mặc định.
 */
@EnableKafka
@AutoConfiguration(before = KafkaAutoConfiguration.class)
@ConditionalOnClass(name = "org.springframework.kafka.core.KafkaTemplate")
public class CommonKafkaAutoConfiguration {

    @Bean
    public ProducerFactory<String, Object> producerFactory(KafkaProperties props,
                                                           ObjectProvider<ObjectMapper> objectMapper) {
        Map<String, Object> config = new HashMap<>(props.buildProducerProperties(null));
        config.put(ProducerConfig.ACKS_CONFIG, "all");
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

        // Dùng ObjectMapper của Spring để LocalDateTime ghi dạng chuỗi ISO-8601 kèm +07:00 (VietnamTimeModule).
        // Serializer truyền thẳng instance nên cấu hình bằng setter; không đặt thêm key JsonSerializer.*
        // trong map (spring-kafka báo lỗi khi cấu hình cả hai cách)
        JsonSerializer<Object> valueSerializer = new JsonSerializer<>(
                objectMapper.getIfAvailable(JacksonUtils::enhancedObjectMapper));
        // Không gắn header kiểu Java: consumer (kể cả service Python) đọc theo JSON thuần
        valueSerializer.setAddTypeInfo(false);
        return new DefaultKafkaProducerFactory<>(config, new StringSerializer(), valueSerializer);
    }

    @Bean
    public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    @Bean
    public ConsumerFactory<String, Object> consumerFactory(KafkaProperties props,
                                                           ObjectProvider<ObjectMapper> objectMapper) {
        Map<String, Object> config = new HashMap<>(props.buildConsumerProperties(null));
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        // Luôn đọc thành EventEnvelope, payload dạng Map; listener tự gọi payloadAs(...).
        // Truyền ObjectMapper của Spring (có VietnamTimeModule) để occurredAt "…+07:00" / "…Z" đọc được thành
        // LocalDateTime; vì truyền instance nên không đặt các key JsonDeserializer.* trong map.
        @SuppressWarnings("rawtypes")
        JsonDeserializer<EventEnvelope> json = new JsonDeserializer<>(EventEnvelope.class,
                objectMapper.getIfAvailable(JacksonUtils::enhancedObjectMapper), false);
        json.addTrustedPackages("DoAn2026.*");
        @SuppressWarnings("unchecked")
        Deserializer<Object> value = (Deserializer<Object>) (Deserializer<?>) new ErrorHandlingDeserializer<>(json);
        return new DefaultKafkaConsumerFactory<>(config, new ErrorHandlingDeserializer<>(new StringDeserializer()), value);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, Object> kafkaListenerContainerFactory(
            ConsumerFactory<String, Object> consumerFactory,
            KafkaTemplate<String, Object> kafkaTemplate) {
        ConcurrentKafkaListenerContainerFactory<String, Object> factory = new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.RECORD);

        // Hết lượt thử lại thì đẩy sang <topic>.DLT; partition âm để Kafka tự chọn (DLT chỉ có 1 partition)
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, ex) -> new TopicPartition(record.topic() + KafkaTopics.DLT_SUFFIX, -1));

        // Thử lại sau 1s, 2s, 4s, ... tổng tối đa 30s
        ExponentialBackOff backOff = new ExponentialBackOff(1_000L, 2.0);
        backOff.setMaxElapsedTime(30_000L);
        factory.setCommonErrorHandler(new DefaultErrorHandler(recoverer, backOff));
        return factory;
    }

    @Bean
    @ConditionalOnMissingBean
    public EventPublisher eventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                         @Value("${spring.application.name:unknown}") String serviceName,
                                         ObjectProvider<EventOutbox> outbox) {
        return new EventPublisher(kafkaTemplate, serviceName, outbox.getIfAvailable());
    }
}
