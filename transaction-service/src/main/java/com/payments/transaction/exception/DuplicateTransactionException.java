package com.payments.transaction.exception;

public class DuplicateTransactionException extends RuntimeException {
    public DuplicateTransactionException(String transactionRef) {
        super("Transaction with ref '" + transactionRef + "' already exists");
    }
}
