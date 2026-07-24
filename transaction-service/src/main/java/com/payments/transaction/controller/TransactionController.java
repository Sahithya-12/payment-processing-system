package com.payments.transaction.controller;

import com.payments.transaction.dto.StatusUpdateRequest;
import com.payments.transaction.dto.TransactionRequest;
import com.payments.transaction.dto.TransactionResponse;
import com.payments.transaction.model.Transaction;
import com.payments.transaction.service.TransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    // Public-facing endpoint: client submits a payment request.
    @PostMapping("/api/v1/transactions")
    public ResponseEntity<TransactionResponse> createTransaction(@Valid @RequestBody TransactionRequest request) {
        Transaction transaction = transactionService.createTransaction(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(TransactionResponse.fromEntity(transaction));
    }

    @GetMapping("/api/v1/transactions/{transactionRef}")
    public ResponseEntity<TransactionResponse> getTransaction(@PathVariable String transactionRef) {
        Transaction transaction = transactionService.getByRef(transactionRef);
        return ResponseEntity.ok(TransactionResponse.fromEntity(transaction));
    }

    // Internal-only endpoint: called by notification-service after fraud-check-service
    // has made a decision. In production this would sit behind a private network / mTLS,
    // not be exposed publicly.
    @PutMapping("/internal/v1/transactions/{transactionRef}/status")
    public ResponseEntity<TransactionResponse> updateStatus(
            @PathVariable String transactionRef,
            @Valid @RequestBody StatusUpdateRequest request) {
        Transaction transaction = transactionService.updateStatus(transactionRef, request);
        return ResponseEntity.ok(TransactionResponse.fromEntity(transaction));
    }
}
