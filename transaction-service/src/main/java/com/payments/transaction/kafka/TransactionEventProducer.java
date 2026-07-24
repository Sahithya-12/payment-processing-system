package com.payments.transaction.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionEventProducer {

    private final KafkaTemplate<String, TransactionCreatedEvent> kafkaTemplate;

    public void publishTransactionCreated(TransactionCreatedEvent event) {
        // Keying by transactionRef ensures events for the same transaction
        // always land on the same partition and are processed in order.
        kafkaTemplate.send(KafkaTopicConfig.TRANSACTIONS_CREATED_TOPIC, event.getTransactionRef(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish TransactionCreatedEvent for ref={}", event.getTransactionRef(), ex);
                    } else {
                        log.info("Published TransactionCreatedEvent ref={} to partition={}",
                                event.getTransactionRef(), result.getRecordMetadata().partition());
                    }
                });
    }
}
