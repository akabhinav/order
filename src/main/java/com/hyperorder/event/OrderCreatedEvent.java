package com.hyperorder.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Event emitted when a new order is created.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class OrderCreatedEvent extends DomainEvent {

    private UUID orderId;
    private String orderNumber;
    private UUID customerId;
    private BigDecimal totalAmount;
    private String currency;

    public OrderCreatedEvent(UUID orderId, String orderNumber, UUID customerId, BigDecimal totalAmount) {
        super(orderId, "ORDER");
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.customerId = customerId;
        this.totalAmount = totalAmount;
        this.currency = "USD";
    }
}
