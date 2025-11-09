package com.hyperorder.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/**
 * Shipping address entity.
 */
@Entity
@Table(name = "shipping_addresses", indexes = {
        @Index(name = "idx_shipping_addresses_customer_id", columnList = "customer_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShippingAddress {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(nullable = false)
    private String street;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private String state;

    @Column(name = "zip_code", nullable = false, length = 20)
    private String zipCode;

    @Column(nullable = false)
    private String country;

    @Column(name = "phone_number", length = 20)
    private String phoneNumber;
}
