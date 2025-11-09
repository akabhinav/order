package com.hyperorder.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Base class for all domain events.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public abstract class DomainEvent {

    private UUID eventId;
    private String eventType;
    private UUID aggregateId;
    private String aggregateType;
    private Integer version;
    private Instant timestamp;
    private UUID userId;
    private UUID correlationId;
    private UUID causationId;
    private Map<String, Object> metadata;

    public DomainEvent(UUID aggregateId, String aggregateType) {
        this.eventId = UUID.randomUUID();
        this.aggregateId = aggregateId;
        this.aggregateType = aggregateType;
        this.eventType = this.getClass().getSimpleName();
        this.timestamp = Instant.now();
    }
}
