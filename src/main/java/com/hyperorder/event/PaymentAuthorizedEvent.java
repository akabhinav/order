package com.hyperorder.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Event emitted when payment is authorized.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class PaymentAuthorizedEvent extends DomainEvent {

    private UUID orderId;
    private BigDecimal amount;
    private String authorizationCode;

    public PaymentAuthorizedEvent(UUID orderId, BigDecimal amount, String authorizationCode) {
        super(orderId, "PAYMENT");
        this.orderId = orderId;
        this.amount = amount;
        this.authorizationCode = authorizationCode;
    }
}
