package com.payments.transaction.dto;

import com.payments.transaction.model.TransactionStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StatusUpdateRequest {

    @NotNull(message = "status is required")
    private TransactionStatus status;

    private String remarks;
}
