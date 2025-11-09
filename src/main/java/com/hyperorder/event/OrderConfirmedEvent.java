package com.hyperorder.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/**
 * Event emitted when an order is confirmed (payment successful).
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class OrderConfirmedEvent extends DomainEvent {

    private UUID orderId;
    private String paymentReference;

    public OrderConfirmedEvent(UUID orderId, String paymentReference) {
        super(orderId, "ORDER");
        this.orderId = orderId;
        this.paymentReference = paymentReference;
    }
}
