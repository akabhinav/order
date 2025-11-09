package com.hyperorder.enums;

/**
 * Payment status enumeration.
 */
public enum PaymentStatus {
    PENDING,        // Payment not yet processed
    AUTHORIZED,     // Payment authorized but not captured
    CAPTURED,       // Payment captured successfully
    FAILED,         // Payment failed
    REFUNDED,       // Payment refunded
    PARTIALLY_REFUNDED  // Partial refund issued
}
