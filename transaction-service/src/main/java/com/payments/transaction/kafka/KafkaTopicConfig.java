package com.payments.transaction.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    public static final String TRANSACTIONS_CREATED_TOPIC = "transactions.created";

    @Bean
    public NewTopic transactionsCreatedTopic() {
        return TopicBuilder.name(TRANSACTIONS_CREATED_TOPIC)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
