package com.payments.notification.kafka;

import com.payments.notification.client.TransactionServiceClient;
import com.payments.notification.model.FraudCheckResult;
import com.payments.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class FraudResultListener {

    private final TransactionServiceClient transactionServiceClient;
    private final NotificationService notificationService;

    @KafkaListener(
            topics = KafkaTopicConfig.TRANSACTIONS_PROCESSED_TOPIC,
            groupId = "notification-service"
    )
    public void onTransactionProcessed(FraudCheckResult result) {
        log.info("Received fraud-check result for ref={}: {}", result.getTransactionRef(), result.getDecision());

        // Close the loop: tell transaction-service the final status.
        transactionServiceClient.updateStatus(
                result.getTransactionRef(),
                result.getDecision().name(),
                result.getReason()
        );

        // Simulate notifying the end user.
        notificationService.notifyUser(result);
    }
}
