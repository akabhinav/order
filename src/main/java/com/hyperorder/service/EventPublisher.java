package com.hyperorder.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyperorder.entity.OrderEvent;
import com.hyperorder.event.DomainEvent;
import com.hyperorder.repository.OrderEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Event publisher service for publishing domain events.
 * Events are persisted to the database and can be published to message queue.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventPublisher {

    private final OrderEventRepository orderEventRepository;
    private final ObjectMapper objectMapper;

    /**
     * Publish a domain event (synchronously persist, async publish).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void publish(DomainEvent event) {
        try {
            // Persist event to database (event sourcing)
            OrderEvent orderEvent = OrderEvent.builder()
                    .aggregateId(event.getAggregateId())
                    .aggregateType(event.getAggregateType())
                    .eventType(event.getEventType())
                    .eventVersion(event.getVersion() != null ? event.getVersion() : 1)
                    .payload(convertToMap(event))
                    .metadata(event.getMetadata())
                    .correlationId(event.getCorrelationId())
                    .causationId(event.getCausationId())
                    .createdBy(event.getUserId())
                    .build();

            orderEventRepository.save(orderEvent);
            log.info("Event persisted: {} for aggregate: {}", event.getEventType(), event.getAggregateId());

            // Publish to message queue asynchronously (fire and forget)
            publishToQueue(event);

        } catch (Exception e) {
            log.error("Failed to publish event: {}", event.getEventType(), e);
            throw new RuntimeException("Event publishing failed", e);
        }
    }

    /**
     * Async publish to message queue.
     */
    @Async("virtualThreadExecutor")
    public void publishToQueue(DomainEvent event) {
        try {
            // TODO: Implement actual message queue publishing (Kafka, RabbitMQ, etc.)
            // For now, just log
            log.info("Publishing event to queue: {} for aggregate: {}",
                    event.getEventType(), event.getAggregateId());

            // Simulate async processing
            // kafkaTemplate.send("order-events", event.getAggregateId().toString(), event);

        } catch (Exception e) {
            log.error("Failed to publish event to queue: {}", event.getEventType(), e);
            // Don't throw - this is fire and forget
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> convertToMap(Object object) {
        try {
            return objectMapper.convertValue(object, Map.class);
        } catch (Exception e) {
            log.error("Failed to convert object to map", e);
            return new HashMap<>();
        }
    }
}
