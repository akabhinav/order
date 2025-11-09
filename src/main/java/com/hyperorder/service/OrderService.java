package com.hyperorder.service;

import com.hyperorder.dto.CreateOrderRequest;
import com.hyperorder.dto.OrderResponse;
import com.hyperorder.dto.PageResponse;
import com.hyperorder.dto.UpdateOrderStatusRequest;
import com.hyperorder.entity.Order;
import com.hyperorder.entity.OrderItem;
import com.hyperorder.entity.Product;
import com.hyperorder.entity.ShippingAddress;
import com.hyperorder.enums.OrderStatus;
import com.hyperorder.enums.PaymentStatus;
import com.hyperorder.event.OrderCancelledEvent;
import com.hyperorder.event.OrderConfirmedEvent;
import com.hyperorder.event.OrderCreatedEvent;
import com.hyperorder.exception.InvalidOrderStateException;
import com.hyperorder.exception.OrderNotFoundException;
import com.hyperorder.exception.ProductNotFoundException;
import com.hyperorder.repository.OrderRepository;
import com.hyperorder.repository.ProductRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Order service - main orchestration service for order processing.
 * Handles order creation, updates, queries, and status transitions.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;
    private final PaymentService paymentService;
    private final EventPublisher eventPublisher;
    private final IdempotencyManager idempotencyManager;
    private final MeterRegistry meterRegistry;

    /**
     * Create a new order with idempotency support.
     * Process: Validate → Reserve Inventory → Authorize Payment → Create Order
     */
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        Timer.Sample timer = Timer.start(meterRegistry);

        try {
            log.info("Creating order for customer: {}", request.getCustomerId());

            // Check idempotency
            if (request.getIdempotencyKey() != null) {
                var cachedResponse = idempotencyManager.checkIdempotency(
                        request.getIdempotencyKey(), OrderResponse.class);
                if (cachedResponse.isPresent()) {
                    log.info("Returning cached order response for idempotency key: {}",
                            request.getIdempotencyKey());
                    return cachedResponse.get();
                }
            }

            // Check if idempotency key already exists in database
            if (request.getIdempotencyKey() != null) {
                orderRepository.findByIdempotencyKey(request.getIdempotencyKey())
                        .ifPresent(existingOrder -> {
                            log.info("Order already exists with idempotency key: {}",
                                    request.getIdempotencyKey());
                            throw new RuntimeException("Duplicate idempotency key");
                        });
            }

            // 1. Validate products and calculate prices
            Map<UUID, Product> productMap = validateAndFetchProducts(request);

            // 2. Calculate order totals
            BigDecimal subtotal = calculateSubtotal(request, productMap);
            BigDecimal tax = calculateTax(subtotal);
            BigDecimal shipping = calculateShipping(request);
            BigDecimal total = subtotal.add(tax).add(shipping);

            // 3. Create order entity
            Order order = buildOrder(request, subtotal, tax, shipping, total);
            order = orderRepository.save(order);

            // 4. Reserve inventory (with optimistic locking and retry)
            for (CreateOrderRequest.OrderItemRequest itemReq : request.getItems()) {
                inventoryService.reserveInventory(order.getId(), itemReq.getProductId(), itemReq.getQuantity());
            }

            // 5. Authorize payment
            try {
                String authCode = paymentService.authorizePayment(
                        order.getId(),
                        total,
                        request.getPaymentMethod().getType(),
                        request.getPaymentMethod().getToken(),
                        request.getIdempotencyKey()
                );

                order.setPaymentReference(authCode);
                order.setPaymentStatus(PaymentStatus.AUTHORIZED);

            } catch (Exception e) {
                log.error("Payment authorization failed, releasing inventory for order: {}", order.getId());
                inventoryService.releaseInventory(order.getId());
                order.setStatus(OrderStatus.CANCELLED);
                order.setPaymentStatus(PaymentStatus.FAILED);
                orderRepository.save(order);
                throw e;
            }

            // 6. Update order status and save
            order.setStatus(OrderStatus.CONFIRMED);
            order.setPaymentStatus(PaymentStatus.AUTHORIZED);
            order.setEstimatedDelivery(Instant.now().plus(7, ChronoUnit.DAYS));
            order = orderRepository.save(order);

            // 7. Commit inventory reservations
            inventoryService.commitInventory(order.getId());

            // 8. Publish events
            eventPublisher.publish(new OrderCreatedEvent(
                    order.getId(), order.getOrderNumber(), order.getCustomerId(), order.getTotal()));
            eventPublisher.publish(new OrderConfirmedEvent(
                    order.getId(), order.getPaymentReference()));

            // 9. Convert to response
            OrderResponse response = convertToResponse(order);

            // Store in idempotency cache
            if (request.getIdempotencyKey() != null) {
                idempotencyManager.storeResponse(request.getIdempotencyKey(), response);
            }

            // Metrics
            timer.stop(meterRegistry.timer("order.create.duration"));
            meterRegistry.counter("order.created.count").increment();

            log.info("Order created successfully: {}", order.getOrderNumber());
            return response;

        } catch (Exception e) {
            meterRegistry.counter("order.create.error.count").increment();
            log.error("Failed to create order", e);
            throw e;
        }
    }

    /**
     * Get order by ID.
     */
    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        return convertToResponse(order);
    }

    /**
     * Get order by order number.
     */
    @Transactional(readOnly = true)
    public OrderResponse getOrderByNumber(String orderNumber) {
        Order order = orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));
        return convertToResponse(order);
    }

    /**
     * Update order status with validation.
     */
    @Transactional
    public OrderResponse updateOrderStatus(UUID orderId, UpdateOrderStatusRequest request) {
        log.info("Updating order status - Order: {}, New Status: {}", orderId, request.getStatus());

        Order order = orderRepository.findByIdWithOptimisticLock(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        validateStatusTransition(order.getStatus(), request.getStatus());

        OrderStatus oldStatus = order.getStatus();
        order.setStatus(request.getStatus());

        // Handle specific status transitions
        if (request.getStatus() == OrderStatus.CANCELLED) {
            handleCancellation(order, request.getReason());
        }

        order = orderRepository.save(order);

        log.info("Order status updated - Order: {}, Old Status: {}, New Status: {}",
                orderId, oldStatus, request.getStatus());

        return convertToResponse(order);
    }

    /**
     * Cancel order.
     */
    @Transactional
    public void cancelOrder(UUID orderId, String reason) {
        log.info("Cancelling order: {} - Reason: {}", orderId, reason);

        Order order = orderRepository.findByIdWithOptimisticLock(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        if (order.getStatus() == OrderStatus.DELIVERED || order.getStatus() == OrderStatus.CANCELLED) {
            throw new InvalidOrderStateException(
                    "Cannot cancel order in status: " + order.getStatus());
        }

        handleCancellation(order, reason);
        orderRepository.save(order);

        log.info("Order cancelled successfully: {}", orderId);
    }

    /**
     * Search orders with pagination.
     */
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> searchOrders(UUID customerId, OrderStatus status,
                                                     Instant startDate, Instant endDate,
                                                     Pageable pageable) {
        Page<Order> orderPage;

        if (customerId != null && status != null) {
            orderPage = orderRepository.findByCustomerIdAndStatus(customerId, status, pageable);
        } else if (customerId != null && startDate != null && endDate != null) {
            orderPage = orderRepository.findByCustomerIdAndCreatedAtBetween(
                    customerId, startDate, endDate, pageable);
        } else if (customerId != null) {
            orderPage = orderRepository.findByCustomerId(customerId, pageable);
        } else if (status != null) {
            orderPage = orderRepository.findByStatus(status, pageable);
        } else if (startDate != null && endDate != null) {
            orderPage = orderRepository.findByCreatedAtBetween(startDate, endDate, pageable);
        } else {
            orderPage = orderRepository.findAll(pageable);
        }

        List<OrderResponse> content = orderPage.getContent().stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());

        return PageResponse.<OrderResponse>builder()
                .content(content)
                .pageNumber(orderPage.getNumber())
                .pageSize(orderPage.getSize())
                .totalElements(orderPage.getTotalElements())
                .totalPages(orderPage.getTotalPages())
                .last(orderPage.isLast())
                .first(orderPage.isFirst())
                .build();
    }

    // Private helper methods

    private Map<UUID, Product> validateAndFetchProducts(CreateOrderRequest request) {
        List<UUID> productIds = request.getItems().stream()
                .map(CreateOrderRequest.OrderItemRequest::getProductId)
                .toList();

        List<Product> products = productRepository.findByIdInAndIsActiveTrue(productIds);

        if (products.size() != productIds.size()) {
            Set<UUID> foundIds = products.stream().map(Product::getId).collect(Collectors.toSet());
            Set<UUID> missingIds = productIds.stream()
                    .filter(id -> !foundIds.contains(id))
                    .collect(Collectors.toSet());
            throw new ProductNotFoundException("Products not found: " + missingIds);
        }

        return products.stream().collect(Collectors.toMap(Product::getId, p -> p));
    }

    private BigDecimal calculateSubtotal(CreateOrderRequest request, Map<UUID, Product> productMap) {
        return request.getItems().stream()
                .map(item -> {
                    Product product = productMap.get(item.getProductId());
                    return product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal calculateTax(BigDecimal subtotal) {
        // Simple tax calculation (10%)
        return subtotal.multiply(BigDecimal.valueOf(0.10)).setScale(2, BigDecimal.ROUND_HALF_UP);
    }

    private BigDecimal calculateShipping(CreateOrderRequest request) {
        // Flat shipping rate
        return BigDecimal.valueOf(10.00);
    }

    private Order buildOrder(CreateOrderRequest request, BigDecimal subtotal,
                             BigDecimal tax, BigDecimal shipping, BigDecimal total) {
        // Build shipping address
        ShippingAddress shippingAddress = ShippingAddress.builder()
                .customerId(request.getCustomerId())
                .street(request.getShippingAddress().getStreet())
                .city(request.getShippingAddress().getCity())
                .state(request.getShippingAddress().getState())
                .zipCode(request.getShippingAddress().getZipCode())
                .country(request.getShippingAddress().getCountry())
                .phoneNumber(request.getShippingAddress().getPhoneNumber())
                .build();

        // Build order
        Order order = Order.builder()
                .orderNumber(generateOrderNumber())
                .customerId(request.getCustomerId())
                .status(OrderStatus.PENDING)
                .subtotal(subtotal)
                .tax(tax)
                .shipping(shipping)
                .total(total)
                .paymentStatus(PaymentStatus.PENDING)
                .paymentMethod(request.getPaymentMethod().getType())
                .shippingAddress(shippingAddress)
                .metadata(request.getMetadata())
                .idempotencyKey(request.getIdempotencyKey())
                .build();

        // Add order items
        for (CreateOrderRequest.OrderItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new ProductNotFoundException(itemReq.getProductId()));

            OrderItem orderItem = OrderItem.builder()
                    .productId(product.getId())
                    .productName(product.getName())
                    .productSku(product.getSku())
                    .quantity(itemReq.getQuantity())
                    .unitPrice(product.getPrice())
                    .build();

            order.addItem(orderItem);
        }

        return order;
    }

    private String generateOrderNumber() {
        return "ORD-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    private void validateStatusTransition(OrderStatus currentStatus, OrderStatus newStatus) {
        Map<OrderStatus, Set<OrderStatus>> allowedTransitions = Map.of(
                OrderStatus.PENDING, Set.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED),
                OrderStatus.CONFIRMED, Set.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED),
                OrderStatus.PROCESSING, Set.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED),
                OrderStatus.SHIPPED, Set.of(OrderStatus.DELIVERED),
                OrderStatus.DELIVERED, Set.of(),
                OrderStatus.CANCELLED, Set.of()
        );

        if (!allowedTransitions.getOrDefault(currentStatus, Set.of()).contains(newStatus)) {
            throw new InvalidOrderStateException(currentStatus, newStatus);
        }
    }

    private void handleCancellation(Order order, String reason) {
        // Release inventory
        inventoryService.releaseInventory(order.getId());

        // Refund payment if captured
        if (order.getPaymentStatus() == PaymentStatus.CAPTURED) {
            paymentService.refundPayment(order.getId(), order.getPaymentReference(), order.getTotal());
            order.setPaymentStatus(PaymentStatus.REFUNDED);
        }

        order.setStatus(OrderStatus.CANCELLED);

        // Publish event
        eventPublisher.publish(new OrderCancelledEvent(order.getId(), reason));
    }

    private OrderResponse convertToResponse(Order order) {
        List<OrderResponse.OrderItemResponse> items = order.getItems().stream()
                .map(item -> OrderResponse.OrderItemResponse.builder()
                        .id(item.getId())
                        .productId(item.getProductId())
                        .productName(item.getProductName())
                        .productSku(item.getProductSku())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .totalPrice(item.getTotalPrice())
                        .build())
                .collect(Collectors.toList());

        OrderResponse.ShippingAddressResponse address = null;
        if (order.getShippingAddress() != null) {
            address = OrderResponse.ShippingAddressResponse.builder()
                    .street(order.getShippingAddress().getStreet())
                    .city(order.getShippingAddress().getCity())
                    .state(order.getShippingAddress().getState())
                    .zipCode(order.getShippingAddress().getZipCode())
                    .country(order.getShippingAddress().getCountry())
                    .phoneNumber(order.getShippingAddress().getPhoneNumber())
                    .build();
        }

        return OrderResponse.builder()
                .orderId(order.getId())
                .orderNumber(order.getOrderNumber())
                .customerId(order.getCustomerId())
                .status(order.getStatus())
                .subtotal(order.getSubtotal())
                .tax(order.getTax())
                .shipping(order.getShipping())
                .discount(order.getDiscount())
                .total(order.getTotal())
                .currency(order.getCurrency())
                .paymentStatus(order.getPaymentStatus())
                .paymentMethod(order.getPaymentMethod())
                .shippingAddress(address)
                .items(items)
                .metadata(order.getMetadata())
                .estimatedDelivery(order.getEstimatedDelivery())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }
}
