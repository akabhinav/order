package com.hyperorder.exception;

import java.util.UUID;

/**
 * Exception thrown when there's insufficient inventory.
 */
public class InsufficientInventoryException extends RuntimeException {

    public InsufficientInventoryException(UUID productId, int requested, int available) {
        super(String.format("Insufficient inventory for product %s. Requested: %d, Available: %d",
                productId, requested, available));
    }

    public InsufficientInventoryException(String message) {
        super(message);
    }
}
