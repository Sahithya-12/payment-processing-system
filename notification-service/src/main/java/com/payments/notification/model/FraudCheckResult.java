package com.payments.notification.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FraudCheckResult {
    private String transactionRef;
    private Decision decision;
    private String reason;

    public enum Decision {
        APPROVED,
        DECLINED
    }
}
