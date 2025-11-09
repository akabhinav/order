package com.hyperorder.repository;

import com.hyperorder.entity.OrderEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for OrderEvent entity (event sourcing).
 */
@Repository
public interface OrderEventRepository extends JpaRepository<OrderEvent, UUID> {

    @Query("SELECT oe FROM OrderEvent oe WHERE oe.aggregateId = :aggregateId ORDER BY oe.eventVersion ASC")
    List<OrderEvent> findByAggregateIdOrderByEventVersionAsc(@Param("aggregateId") UUID aggregateId);

    @Query("SELECT oe FROM OrderEvent oe WHERE oe.eventType = :eventType ORDER BY oe.createdAt DESC")
    List<OrderEvent> findByEventTypeOrderByCreatedAtDesc(@Param("eventType") String eventType);

    @Query("SELECT oe FROM OrderEvent oe WHERE oe.aggregateId = :aggregateId AND oe.eventVersion > :afterVersion ORDER BY oe.eventVersion ASC")
    List<OrderEvent> findByAggregateIdAfterVersion(
            @Param("aggregateId") UUID aggregateId,
            @Param("afterVersion") Integer afterVersion
    );
}
