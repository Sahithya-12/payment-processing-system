package com.payments.fraudcheck.kafka;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Retry + dead-letter-topic (DLT) handling for the "transactions.created" consumer.
 *
 * Spring Boot auto-detects a single CommonErrorHandler bean (DefaultErrorHandler implements it)
 * and wires it into the autoconfigured Kafka listener container factory automatically —
 * no need to manually attach it to @KafkaListener.
 *
 * Behavior: on failure, the message is retried twice with a 1-second gap. If it still fails
 * (e.g. malformed payload, an unexpected exception in the rule engine), it is published to
 * "transactions.created.DLT" instead of being silently dropped or endlessly reprocessed.
 */
@Slf4j
@Configuration
public class KafkaErrorHandlingConfig {

    public static final String DLT_SUFFIX = ".DLT";

    @Bean
    public NewTopic transactionsCreatedDlt() {
        return TopicBuilder.name(KafkaTopicConfig.TRANSACTIONS_CREATED_TOPIC + DLT_SUFFIX)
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
                    return new org.apache.kafka.common.TopicPartition(record.topic() + DLT_SUFFIX, record.partition());
                }
        );

        // Retry twice, 1 second apart, before giving up and publishing to the DLT.
        FixedBackOff backOff = new FixedBackOff(1000L, 2);

        return new DefaultErrorHandler(recoverer, backOff);
    }
}
