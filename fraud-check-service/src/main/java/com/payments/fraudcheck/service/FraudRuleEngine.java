package com.payments.fraudcheck.service;

import com.payments.fraudcheck.model.FraudCheckResult;
import com.payments.fraudcheck.model.TransactionCreatedEvent;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Deliberately simple rule engine — two rules are enough to demonstrate the pattern
 * without over-engineering a demo project:
 *
 *  1. Amount threshold  -> flag single transactions above a limit for manual review (declined here for simplicity)
 *  2. Velocity check    -> flag if the same sender makes too many transactions in a short window
 *
 * NOTE: velocity state is kept in-memory (ConcurrentHashMap) for simplicity.
 * In a real system this would live in Redis so it's shared across service instances
 * and survives restarts — that's a natural "how would you scale this?" talking point.
 */
@Component
public class FraudRuleEngine {

    private static final BigDecimal HIGH_VALUE_THRESHOLD = new BigDecimal("100000");
    private static final int MAX_TRANSACTIONS_PER_WINDOW = 5;
    private static final Duration VELOCITY_WINDOW = Duration.ofMinutes(1);

    // sender -> recent transaction timestamps
    private final Map<String, List<Instant>> recentTransactionsBySender = new ConcurrentHashMap<>();

    public FraudCheckResult evaluate(TransactionCreatedEvent event) {
        FraudCheckResult highValueResult = checkHighValue(event);
        if (highValueResult != null) {
            return highValueResult;
        }

        FraudCheckResult velocityResult = checkVelocity(event);
        if (velocityResult != null) {
            return velocityResult;
        }

        return new FraudCheckResult(event.getTransactionRef(), FraudCheckResult.Decision.APPROVED, "Passed all fraud checks");
    }

    private FraudCheckResult checkHighValue(TransactionCreatedEvent event) {
        if (event.getAmount().compareTo(HIGH_VALUE_THRESHOLD) > 0) {
            return new FraudCheckResult(
                    event.getTransactionRef(),
                    FraudCheckResult.Decision.DECLINED,
                    "Amount exceeds high-value threshold of " + HIGH_VALUE_THRESHOLD
            );
        }
        return null;
    }

    private FraudCheckResult checkVelocity(TransactionCreatedEvent event) {
        String sender = event.getSenderAccountId();
        Instant now = Instant.now();

        List<Instant> timestamps = recentTransactionsBySender.computeIfAbsent(sender, k -> new CopyOnWriteArrayList<>());

        // Drop anything outside the rolling window before counting.
        timestamps.removeIf(ts -> Duration.between(ts, now).compareTo(VELOCITY_WINDOW) > 0);

        if (timestamps.size() >= MAX_TRANSACTIONS_PER_WINDOW) {
            return new FraudCheckResult(
                    event.getTransactionRef(),
                    FraudCheckResult.Decision.DECLINED,
                    "Too many transactions from sender " + sender + " within " + VELOCITY_WINDOW
            );
        }

        timestamps.add(now);
        return null;
    }
}
