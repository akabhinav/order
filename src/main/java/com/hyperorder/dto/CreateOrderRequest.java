package com.hyperorder.dto;

import com.hyperorder.enums.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Request DTO for creating a new order.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateOrderRequest {

    @NotNull(message = "Customer ID is required")
    private UUID customerId;

    @NotEmpty(message = "Order must contain at least one item")
    @Size(max = 50, message = "Maximum 50 items per order")
    @Valid
    private List<OrderItemRequest> items;

    @NotNull(message = "Shipping address is required")
    @Valid
    private ShippingAddressRequest shippingAddress;

    @NotNull(message = "Payment method is required")
    @Valid
    private PaymentMethodRequest paymentMethod;

    private Map<String, Object> metadata;

    @Size(max = 100, message = "Idempotency key too long")
    private String idempotencyKey;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItemRequest {

        @NotNull(message = "Product ID is required")
        private UUID productId;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 100, message = "Maximum 100 quantity per item")
        private Integer quantity;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ShippingAddressRequest {

        @NotBlank(message = "Street is required")
        @Size(max = 255, message = "Street too long")
        private String street;

        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City name too long")
        private String city;

        @NotBlank(message = "State is required")
        @Size(max = 100, message = "State name too long")
        private String state;

        @NotBlank(message = "Zip code is required")
        @Pattern(regexp = "^[0-9]{5,10}$", message = "Invalid zip code")
        private String zipCode;

        @NotBlank(message = "Country is required")
        @Size(max = 100, message = "Country name too long")
        private String country;

        @Pattern(regexp = "^[+]?[0-9]{10,15}$", message = "Invalid phone number")
        private String phoneNumber;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentMethodRequest {

        @NotNull(message = "Payment method type is required")
        private PaymentMethod type;

        @NotBlank(message = "Payment token is required")
        private String token;
    }
}
