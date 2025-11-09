package com.hyperorder.exception;

/**
 * Exception thrown when a duplicate order is detected (idempotency).
 */
public class DuplicateOrderException extends RuntimeException {

    public DuplicateOrderException(String idempotencyKey) {
        super("Duplicate order detected with idempotency key: " + idempotencyKey);
    }
}
