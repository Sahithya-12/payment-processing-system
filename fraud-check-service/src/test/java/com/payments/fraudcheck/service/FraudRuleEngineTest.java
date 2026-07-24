package com.payments.fraudcheck.service;

import com.payments.fraudcheck.model.FraudCheckResult;
import com.payments.fraudcheck.model.TransactionCreatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure unit tests — no Spring context needed, since FraudRuleEngine has no external
 * dependencies. Each test targets one rule in isolation.
 */
class FraudRuleEngineTest {

    private FraudRuleEngine ruleEngine;

    @BeforeEach
    void setUp() {
        ruleEngine = new FraudRuleEngine();
    }

    @Test
    void approvesNormalTransaction() {
        TransactionCreatedEvent event = buildEvent("txn-1", "acc-A", new BigDecimal("500.00"));

        FraudCheckResult result = ruleEngine.evaluate(event);

        assertEquals(FraudCheckResult.Decision.APPROVED, result.getDecision());
        assertEquals("txn-1", result.getTransactionRef());
    }

    @Test
    void declinesTransactionAboveHighValueThreshold() {
        TransactionCreatedEvent event = buildEvent("txn-2", "acc-A", new BigDecimal("250000.00"));

        FraudCheckResult result = ruleEngine.evaluate(event);

        assertEquals(FraudCheckResult.Decision.DECLINED, result.getDecision());
        assertTrue(result.getReason().contains("high-value threshold"));
    }

    @Test
    void approvesTransactionExactlyAtThreshold() {
        // Rule uses compareTo > 0, so a transaction exactly at the threshold should still be approved.
        TransactionCreatedEvent event = buildEvent("txn-3", "acc-A", new BigDecimal("100000.00"));

        FraudCheckResult result = ruleEngine.evaluate(event);

        assertEquals(FraudCheckResult.Decision.APPROVED, result.getDecision());
    }

    @Test
    void declinesSixthTransactionFromSameSenderWithinWindow() {
        String sender = "acc-velocity-test";

        // First 5 transactions from this sender should all be approved.
        for (int i = 1; i <= 5; i++) {
            TransactionCreatedEvent event = buildEvent("txn-v" + i, sender, new BigDecimal("50.00"));
            FraudCheckResult result = ruleEngine.evaluate(event);
            assertEquals(FraudCheckResult.Decision.APPROVED, result.getDecision(),
                    "Transaction #" + i + " should be approved");
        }

        // The 6th transaction within the same rolling window should be declined.
        TransactionCreatedEvent sixthEvent = buildEvent("txn-v6", sender, new BigDecimal("50.00"));
        FraudCheckResult sixthResult = ruleEngine.evaluate(sixthEvent);

        assertEquals(FraudCheckResult.Decision.DECLINED, sixthResult.getDecision());
        assertTrue(sixthResult.getReason().contains("Too many transactions"));
    }

    @Test
    void velocityCheckIsIndependentPerSender() {
        // Five transactions from acc-A should not affect acc-B's own count.
        for (int i = 1; i <= 5; i++) {
            ruleEngine.evaluate(buildEvent("txn-a" + i, "acc-A", new BigDecimal("50.00")));
        }

        FraudCheckResult resultForDifferentSender = ruleEngine.evaluate(
                buildEvent("txn-b1", "acc-B", new BigDecimal("50.00")));

        assertEquals(FraudCheckResult.Decision.APPROVED, resultForDifferentSender.getDecision());
    }

    private TransactionCreatedEvent buildEvent(String ref, String senderAccountId, BigDecimal amount) {
        return new TransactionCreatedEvent(ref, senderAccountId, "acc-receiver", amount, "USD", Instant.now());
    }
}
