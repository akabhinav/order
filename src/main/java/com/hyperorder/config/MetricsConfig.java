package com.hyperorder.config;

import io.micrometer.core.aop.TimedAspect;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metrics configuration for Prometheus.
 * Enables metrics collection for monitoring.
 */
@Configuration
@Slf4j
public class MetricsConfig {

    @Bean
    public TimedAspect timedAspect(MeterRegistry registry) {
        log.info("Configuring TimedAspect for metrics collection");
        return new TimedAspect(registry);
    }
}
