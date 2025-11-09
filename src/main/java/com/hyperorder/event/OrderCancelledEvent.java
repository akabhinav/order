package com.hyperorder.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/**
 * Event emitted when an order is cancelled.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class OrderCancelledEvent extends DomainEvent {

    private UUID orderId;
    private String reason;

    public OrderCancelledEvent(UUID orderId, String reason) {
        super(orderId, "ORDER");
        this.orderId = orderId;
        this.reason = reason;
    }
}
