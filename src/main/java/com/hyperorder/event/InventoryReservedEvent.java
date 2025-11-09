package com.hyperorder.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/**
 * Event emitted when inventory is reserved.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class InventoryReservedEvent extends DomainEvent {

    private UUID orderId;
    private UUID productId;
    private Integer quantity;

    public InventoryReservedEvent(UUID orderId, UUID productId, Integer quantity) {
        super(productId, "INVENTORY");
        this.orderId = orderId;
        this.productId = productId;
        this.quantity = quantity;
    }
}
