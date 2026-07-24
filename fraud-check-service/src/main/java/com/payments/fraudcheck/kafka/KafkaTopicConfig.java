package com.payments.fraudcheck.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    public static final String TRANSACTIONS_CREATED_TOPIC = "transactions.created";
    public static final String TRANSACTIONS_PROCESSED_TOPIC = "transactions.processed";

    @Bean
    public NewTopic transactionsProcessedTopic() {
        return TopicBuilder.name(TRANSACTIONS_PROCESSED_TOPIC)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
