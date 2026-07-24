package com.payments.notification.kafka;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Retry + dead-letter-topic (DLT) handling for the "transactions.processed" consumer.
 *
 * If the callback to transaction-service fails (network blip, service down, etc.),
 * the message is retried twice with a 1-second gap, then published to
 * "transactions.processed.DLT" instead of the status update being silently lost.
 */
@Slf4j
@Configuration
public class KafkaErrorHandlingConfig {

    public static final String DLT_SUFFIX = ".DLT";

    @Bean
    public NewTopic transactionsProcessedDlt() {
        return TopicBuilder.name(KafkaTopicConfig.TRANSACTIONS_PROCESSED_TOPIC + DLT_SUFFIX)
                .partitions(3)
                .replicas(1)
                .build();
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, ex) -> {
                    log.error("Exhausted retries for record on topic={} key={}, sending to DLT. Reason: {}",
                            record.topic(), record.key(), ex.getMessage());
                    return new TopicPartition(record.topic() + DLT_SUFFIX, record.partition());
                }
        );

        FixedBackOff backOff = new FixedBackOff(1000L, 2);

        return new DefaultErrorHandler(recoverer, backOff);
    }
}
