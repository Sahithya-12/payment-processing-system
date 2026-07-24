package com.payments.fraudcheck.kafka;

import com.payments.fraudcheck.model.FraudCheckResult;
import com.payments.fraudcheck.model.TransactionCreatedEvent;
import com.payments.fraudcheck.service.FraudRuleEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionEventListener {

    private final FraudRuleEngine fraudRuleEngine;
    private final KafkaTemplate<String, FraudCheckResult> kafkaTemplate;

    @KafkaListener(
            topics = KafkaTopicConfig.TRANSACTIONS_CREATED_TOPIC,
            groupId = "fraud-check-service"
    )
    public void onTransactionCreated(TransactionCreatedEvent event) {
        log.info("Received transaction for fraud check: ref={} amount={}", event.getTransactionRef(), event.getAmount());

        FraudCheckResult result = fraudRuleEngine.evaluate(event);

        log.info("Fraud check decision for ref={}: {} ({})", result.getTransactionRef(), result.getDecision(), result.getReason());

        kafkaTemplate.send(KafkaTopicConfig.TRANSACTIONS_PROCESSED_TOPIC, result.getTransactionRef(), result);
    }
}
