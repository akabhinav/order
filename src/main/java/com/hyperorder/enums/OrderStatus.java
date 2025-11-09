package com.hyperorder.enums;

/**
 * Order status enumeration representing the lifecycle of an order.
 */
public enum OrderStatus {
    PENDING,        // Order created, awaiting confirmation
    CONFIRMED,      // Payment confirmed
    PROCESSING,     // Order being prepared
    SHIPPED,        // Order dispatched
    DELIVERED,      // Order delivered to customer
    CANCELLED,      // Order cancelled
    REFUNDED        // Order refunded
}
