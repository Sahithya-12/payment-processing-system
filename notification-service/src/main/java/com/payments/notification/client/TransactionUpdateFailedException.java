package com.payments.notification.client;

public class TransactionUpdateFailedException extends RuntimeException {
    public TransactionUpdateFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
