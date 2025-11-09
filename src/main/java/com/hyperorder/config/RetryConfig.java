package com.hyperorder.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;

/**
 * Configuration for Spring Retry.
 * Enables retry mechanism for transient failures and optimistic locking conflicts.
 */
@Configuration
@EnableRetry
@Slf4j
public class RetryConfig {

    public RetryConfig() {
        log.info("Retry mechanism enabled for optimistic locking and transient failures");
    }
}
