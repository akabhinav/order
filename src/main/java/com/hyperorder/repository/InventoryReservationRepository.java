package com.hyperorder.repository;

import com.hyperorder.entity.InventoryReservation;
import com.hyperorder.enums.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Repository for InventoryReservation entity.
 */
@Repository
public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, UUID> {

    List<InventoryReservation> findByOrderId(UUID orderId);

    List<InventoryReservation> findByProductId(UUID productId);

    List<InventoryReservation> findByStatus(ReservationStatus status);

    @Query("SELECT ir FROM InventoryReservation ir WHERE ir.status = :status AND ir.expiresAt < :now")
    List<InventoryReservation> findExpiredReservations(
            @Param("status") ReservationStatus status,
            @Param("now") Instant now
    );

    @Query("SELECT ir FROM InventoryReservation ir WHERE ir.orderId = :orderId AND ir.status = :status")
    List<InventoryReservation> findByOrderIdAndStatus(
            @Param("orderId") UUID orderId,
            @Param("status") ReservationStatus status
    );
}
