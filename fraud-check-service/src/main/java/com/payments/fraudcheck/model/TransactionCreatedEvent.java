package com.payments.fraudcheck.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Mirrors transaction-service's TransactionCreatedEvent.
 * (In a larger system this would live in a shared library / schema registry
 * instead of being duplicated — kept simple here for a single-repo demo project.)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TransactionCreatedEvent {
    private String transactionRef;
    private String senderAccountId;
    private String receiverAccountId;
    private BigDecimal amount;
    private String currency;
    private Instant createdAt;
}
