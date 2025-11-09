package com.hyperorder.service;

import com.hyperorder.entity.InventoryReservation;
import com.hyperorder.entity.Product;
import com.hyperorder.enums.ReservationStatus;
import com.hyperorder.event.InventoryReservedEvent;
import com.hyperorder.exception.InsufficientInventoryException;
import com.hyperorder.exception.ProductNotFoundException;
import com.hyperorder.repository.InventoryReservationRepository;
import com.hyperorder.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Inventory service with optimistic locking for concurrent inventory updates.
 * Handles inventory reservation, release, and commit operations.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryService {

    private static final int RESERVATION_TTL_MINUTES = 10;
    private static final int MAX_RETRY_ATTEMPTS = 3;

    private final ProductRepository productRepository;
    private final InventoryReservationRepository reservationRepository;
    private final EventPublisher eventPublisher;

    /**
     * Reserve inventory for an order with optimistic locking.
     * Retries on optimistic lock failures.
     */
    @Transactional
    @Retryable(
            retryFor = {ObjectOptimisticLockingFailureException.class},
            maxAttempts = MAX_RETRY_ATTEMPTS,
            backoff = @Backoff(delay = 100, multiplier = 2)
    )
    public void reserveInventory(UUID orderId, UUID productId, int quantity) {
        log.debug("Reserving inventory - Order: {}, Product: {}, Quantity: {}",
                orderId, productId, quantity);

        // Fetch product with optimistic lock
        Product product = productRepository.findByIdWithOptimisticLock(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));

        // Check availability
        if (!product.hasAvailableQuantity(quantity)) {
            throw new InsufficientInventoryException(
                    productId, quantity, product.getAvailableQuantity());
        }

        // Reserve quantity (updates version for optimistic locking)
        product.reserveQuantity(quantity);
        productRepository.save(product);

        // Create reservation record
        InventoryReservation reservation = InventoryReservation.builder()
                .orderId(orderId)
                .productId(productId)
                .quantity(quantity)
                .status(ReservationStatus.RESERVED)
                .expiresAt(Instant.now().plus(RESERVATION_TTL_MINUTES, ChronoUnit.MINUTES))
                .build();
        reservationRepository.save(reservation);

        // Publish event
        eventPublisher.publish(new InventoryReservedEvent(orderId, productId, quantity));

        log.info("Inventory reserved - Order: {}, Product: {}, Quantity: {}",
                orderId, productId, quantity);
    }

    /**
     * Release reserved inventory (on order cancellation or expiry).
     */
    @Transactional
    @Retryable(
            retryFor = {ObjectOptimisticLockingFailureException.class},
            maxAttempts = MAX_RETRY_ATTEMPTS,
            backoff = @Backoff(delay = 100, multiplier = 2)
    )
    public void releaseInventory(UUID orderId) {
        log.debug("Releasing inventory for order: {}", orderId);

        List<InventoryReservation> reservations = reservationRepository
                .findByOrderIdAndStatus(orderId, ReservationStatus.RESERVED);

        for (InventoryReservation reservation : reservations) {
            Product product = productRepository
                    .findByIdWithOptimisticLock(reservation.getProductId())
                    .orElseThrow(() -> new ProductNotFoundException(reservation.getProductId()));

            product.releaseReservedQuantity(reservation.getQuantity());
            productRepository.save(product);

            reservation.setStatus(ReservationStatus.RELEASED);
            reservationRepository.save(reservation);

            log.info("Inventory released - Order: {}, Product: {}, Quantity: {}",
                    orderId, reservation.getProductId(), reservation.getQuantity());
        }
    }

    /**
     * Commit reserved inventory (on order confirmation).
     */
    @Transactional
    @Retryable(
            retryFor = {ObjectOptimisticLockingFailureException.class},
            maxAttempts = MAX_RETRY_ATTEMPTS,
            backoff = @Backoff(delay = 100, multiplier = 2)
    )
    public void commitInventory(UUID orderId) {
        log.debug("Committing inventory for order: {}", orderId);

        List<InventoryReservation> reservations = reservationRepository
                .findByOrderIdAndStatus(orderId, ReservationStatus.RESERVED);

        for (InventoryReservation reservation : reservations) {
            Product product = productRepository
                    .findByIdWithOptimisticLock(reservation.getProductId())
                    .orElseThrow(() -> new ProductNotFoundException(reservation.getProductId()));

            product.commitReservedQuantity(reservation.getQuantity());
            productRepository.save(product);

            reservation.setStatus(ReservationStatus.COMMITTED);
            reservationRepository.save(reservation);

            log.info("Inventory committed - Order: {}, Product: {}, Quantity: {}",
                    orderId, reservation.getProductId(), reservation.getQuantity());
        }
    }

    /**
     * Auto-release expired reservations (scheduled task).
     * Runs every minute to clean up expired reservations.
     */
    @Scheduled(fixedRate = 60000) // Every 60 seconds
    @Transactional
    public void releaseExpiredReservations() {
        try {
            List<InventoryReservation> expiredReservations = reservationRepository
                    .findExpiredReservations(ReservationStatus.RESERVED, Instant.now());

            log.info("Found {} expired reservations to release", expiredReservations.size());

            for (InventoryReservation reservation : expiredReservations) {
                try {
                    releaseInventory(reservation.getOrderId());
                } catch (Exception e) {
                    log.error("Failed to release expired reservation: {}", reservation.getId(), e);
                }
            }
        } catch (Exception e) {
            log.error("Error in scheduled task: releaseExpiredReservations", e);
        }
    }
}
