package com.hyperorder.controller;

import com.hyperorder.dto.*;
import com.hyperorder.enums.OrderStatus;
import com.hyperorder.service.OrderService;
import io.micrometer.core.annotation.Timed;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

/**
 * REST controller for order management operations.
 * All endpoints return standardized ApiResponse wrapper.
 */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Slf4j
public class OrderController {

    private final OrderService orderService;

    /**
     * Create a new order.
     * POST /api/v1/orders
     */
    @PostMapping
    @Timed(value = "order.create", description = "Time taken to create order")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ApiResponse<OrderResponse>> createOrder(
            @Valid @RequestBody CreateOrderRequest request) {
        log.info("Received create order request for customer: {}", request.getCustomerId());

        OrderResponse response = orderService.createOrder(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response));
    }

    /**
     * Get order by ID.
     * GET /api/v1/orders/{id}
     */
    @GetMapping("/{id}")
    @Timed(value = "order.get", description = "Time taken to get order")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN', 'SUPPORT')")
    public ResponseEntity<ApiResponse<OrderResponse>> getOrder(@PathVariable UUID id) {
        log.debug("Getting order: {}", id);

        OrderResponse response = orderService.getOrder(id);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Update order status.
     * PUT /api/v1/orders/{id}/status
     */
    @PutMapping("/{id}/status")
    @Timed(value = "order.updateStatus", description = "Time taken to update order status")
    @PreAuthorize("hasAnyRole('ADMIN', 'WAREHOUSE')")
    public ResponseEntity<ApiResponse<OrderResponse>> updateOrderStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateOrderStatusRequest request) {
        log.info("Updating order status - Order: {}, New Status: {}", id, request.getStatus());

        OrderResponse response = orderService.updateOrderStatus(id, request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Cancel order.
     * DELETE /api/v1/orders/{id}
     */
    @DeleteMapping("/{id}")
    @Timed(value = "order.cancel", description = "Time taken to cancel order")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ApiResponse<Void>> cancelOrder(
            @PathVariable UUID id,
            @RequestParam(required = false) String reason) {
        log.info("Cancelling order: {} - Reason: {}", id, reason);

        orderService.cancelOrder(id, reason);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    /**
     * Search orders with filters and pagination.
     * GET /api/v1/orders
     */
    @GetMapping
    @Timed(value = "order.search", description = "Time taken to search orders")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN', 'SUPPORT')")
    public ResponseEntity<ApiResponse<PageResponse<OrderResponse>>> searchOrders(
            @RequestParam(required = false) UUID customerId,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {

        log.debug("Searching orders - Customer: {}, Status: {}, Page: {}, Size: {}",
                customerId, status, page, size);

        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        PageResponse<OrderResponse> response = orderService.searchOrders(
                customerId, status, startDate, endDate, pageable);

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Get order by order number.
     * GET /api/v1/orders/number/{orderNumber}
     */
    @GetMapping("/number/{orderNumber}")
    @Timed(value = "order.getByNumber", description = "Time taken to get order by number")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN', 'SUPPORT')")
    public ResponseEntity<ApiResponse<OrderResponse>> getOrderByNumber(
            @PathVariable String orderNumber) {
        log.debug("Getting order by number: {}", orderNumber);

        OrderResponse response = orderService.getOrderByNumber(orderNumber);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
