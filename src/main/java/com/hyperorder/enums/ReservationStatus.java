package com.hyperorder.enums;

/**
 * Inventory reservation status.
 */
public enum ReservationStatus {
    RESERVED,       // Inventory reserved temporarily
    COMMITTED,      // Reservation committed (order confirmed)
    RELEASED        // Reservation released (order cancelled/expired)
}
