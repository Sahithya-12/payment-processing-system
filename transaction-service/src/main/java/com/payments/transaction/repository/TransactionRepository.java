package com.payments.transaction.repository;

import com.payments.transaction.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByTransactionRef(String transactionRef);

    boolean existsByTransactionRef(String transactionRef);

    // Used by the fraud engine's velocity check (see fraud-check-service):
    // count how many transactions a sender made recently.
    List<Transaction> findBySenderAccountIdOrderByCreatedAtDesc(String senderAccountId);
}
