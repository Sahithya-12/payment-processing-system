package com.payments.transaction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TransactionRequest {

    // Idempotency key — the CLIENT generates this (e.g. UUID) and reuses it
    // if it needs to safely retry the same logical transaction.
    @NotBlank(message = "transactionRef is required")
    private String transactionRef;

    @NotBlank(message = "senderAccountId is required")
    private String senderAccountId;

    @NotBlank(message = "receiverAccountId is required")
    private String receiverAccountId;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than zero")
    private BigDecimal amount;

    @NotBlank(message = "currency is required")
    private String currency;

    private String remarks;
}
