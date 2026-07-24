package com.payments.transaction.service;

import com.payments.transaction.dto.StatusUpdateRequest;
import com.payments.transaction.dto.TransactionRequest;
import com.payments.transaction.exception.DuplicateTransactionException;
import com.payments.transaction.kafka.TransactionCreatedEvent;
import com.payments.transaction.kafka.TransactionEventProducer;
import com.payments.transaction.model.Transaction;
import com.payments.transaction.model.TransactionStatus;
import com.payments.transaction.repository.TransactionRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final TransactionEventProducer eventProducer;

    /**
     * Creates a transaction if (and only if) transactionRef hasn't been seen before.
     * This is the idempotency guarantee: a client can safely retry the same request
     * (e.g. after a network timeout) without risking a double charge.
     */
    @Transactional
    public Transaction createTransaction(TransactionRequest request) {
        // Fast-path check first (avoids hitting the DB unique-constraint exception on the happy path).
        if (transactionRepository.existsByTransactionRef(request.getTransactionRef())) {
            log.warn("Duplicate transaction request received for ref={}", request.getTransactionRef());
            throw new DuplicateTransactionException(request.getTransactionRef());
        }

        Transaction transaction = Transaction.builder()
                .transactionRef(request.getTransactionRef())
                .senderAccountId(request.getSenderAccountId())
                .receiverAccountId(request.getReceiverAccountId())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .remarks(request.getRemarks())
                .status(TransactionStatus.PENDING)
                .build();

        // The DB-level unique constraint (see Transaction entity) is the real safety net
        // if two identical requests race each other concurrently.
        Transaction saved = transactionRepository.save(transaction);

        eventProducer.publishTransactionCreated(new TransactionCreatedEvent(
                saved.getTransactionRef(),
                saved.getSenderAccountId(),
                saved.getReceiverAccountId(),
                saved.getAmount(),
                saved.getCurrency(),
                saved.getCreatedAt()
        ));

        return saved;
    }

    public Transaction getByRef(String transactionRef) {
        return transactionRepository.findByTransactionRef(transactionRef)
                .orElseThrow(() -> new EntityNotFoundException("No transaction found with ref " + transactionRef));
    }

    /**
     * Called internally by notification-service once fraud-check-service has made a decision.
     * This closes the loop: PENDING -> APPROVED/DECLINED.
     */
    @Transactional
    public Transaction updateStatus(String transactionRef, StatusUpdateRequest request) {
        Transaction transaction = getByRef(transactionRef);
        transaction.setStatus(request.getStatus());
        if (request.getRemarks() != null) {
            transaction.setRemarks(request.getRemarks());
        }
        log.info("Updating transaction ref={} to status={}", transactionRef, request.getStatus());
        return transactionRepository.save(transaction);
    }
}
