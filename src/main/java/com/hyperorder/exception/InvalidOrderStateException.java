package com.hyperorder.exception;

import com.hyperorder.enums.OrderStatus;

/**
 * Exception thrown when an invalid order state transition is attempted.
 */
public class InvalidOrderStateException extends RuntimeException {

    public InvalidOrderStateException(OrderStatus currentStatus, OrderStatus newStatus) {
        super(String.format("Invalid state transition from %s to %s", currentStatus, newStatus));
    }

    public InvalidOrderStateException(String message) {
        super(message);
    }
}
