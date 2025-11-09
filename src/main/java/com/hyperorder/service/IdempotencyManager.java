package com.hyperorder.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Idempotency manager using Redis for deduplication.
 * Stores idempotency keys with responses for 24 hours.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IdempotencyManager {

    private static final String IDEMPOTENCY_KEY_PREFIX = "idempotency:";
    private static final Duration TTL = Duration.ofHours(24);

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Check if request with this idempotency key already exists.
     */
    public <T> Optional<T> checkIdempotency(String idempotencyKey, Class<T> responseType) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }

        try {
            String key = IDEMPOTENCY_KEY_PREFIX + idempotencyKey;
            Object cachedResponse = redisTemplate.opsForValue().get(key);

            if (cachedResponse != null) {
                log.info("Idempotent request detected: {}", idempotencyKey);
                T response = objectMapper.convertValue(cachedResponse, responseType);
                return Optional.of(response);
            }
        } catch (Exception e) {
            log.error("Error checking idempotency for key: {}", idempotencyKey, e);
        }

        return Optional.empty();
    }

    /**
     * Store response for idempotency key.
     */
    public void storeResponse(String idempotencyKey, Object response) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return;
        }

        try {
            String key = IDEMPOTENCY_KEY_PREFIX + idempotencyKey;
            redisTemplate.opsForValue().set(key, response, TTL);
            log.debug("Stored idempotency response for key: {}", idempotencyKey);
        } catch (Exception e) {
            log.error("Error storing idempotency response for key: {}", idempotencyKey, e);
            // Don't fail the request if Redis is down
        }
    }

    /**
     * Remove idempotency key (for cleanup or retry scenarios).
     */
    public void removeIdempotency(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return;
        }

        try {
            String key = IDEMPOTENCY_KEY_PREFIX + idempotencyKey;
            redisTemplate.delete(key);
            log.debug("Removed idempotency key: {}", idempotencyKey);
        } catch (Exception e) {
            log.error("Error removing idempotency key: {}", idempotencyKey, e);
        }
    }
}
