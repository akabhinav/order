package com.hyperorder.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Product entity with inventory tracking.
 * Uses optimistic locking for concurrent inventory updates.
 */
@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_products_sku", columnList = "sku", unique = true),
        @Index(name = "idx_products_is_active", columnList = "is_active")
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String sku;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "available_quantity", nullable = false)
    @Builder.Default
    private Integer availableQuantity = 0;

    @Column(name = "reserved_quantity")
    @Builder.Default
    private Integer reservedQuantity = 0;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Check if sufficient quantity is available.
     */
    public boolean hasAvailableQuantity(int requestedQuantity) {
        return isActive && availableQuantity >= requestedQuantity;
    }

    /**
     * Reserve quantity (decrement available, increment reserved).
     */
    public void reserveQuantity(int quantity) {
        if (!hasAvailableQuantity(quantity)) {
            throw new IllegalStateException("Insufficient quantity available");
        }
        this.availableQuantity -= quantity;
        this.reservedQuantity += quantity;
    }

    /**
     * Release reserved quantity (increment available, decrement reserved).
     */
    public void releaseReservedQuantity(int quantity) {
        if (reservedQuantity < quantity) {
            throw new IllegalStateException("Insufficient reserved quantity");
        }
        this.availableQuantity += quantity;
        this.reservedQuantity -= quantity;
    }

    /**
     * Commit reserved quantity (just decrement reserved).
     */
    public void commitReservedQuantity(int quantity) {
        if (reservedQuantity < quantity) {
            throw new IllegalStateException("Insufficient reserved quantity");
        }
        this.reservedQuantity -= quantity;
    }
}
