package com.payments.notification.service;

import com.payments.notification.model.FraudCheckResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class NotificationService {

    /**
     * Placeholder for a real notification channel (email/SMS/push).
     * Kept as a log line so the project stays runnable without extra infra —
     * swapping this for an actual email provider (e.g. SES, SendGrid) is a natural
     * next step to mention in an interview.
     */
    public void notifyUser(FraudCheckResult result) {
        if (result.getDecision() == FraudCheckResult.Decision.APPROVED) {
            log.info("[NOTIFY] Transaction {} approved. Reason: {}", result.getTransactionRef(), result.getReason());
        } else {
            log.info("[NOTIFY] Transaction {} declined. Reason: {}", result.getTransactionRef(), result.getReason());
        }
    }
}
