package com.hyperorder;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * HyperOrder - High-Performance Order Processing System
 *
 * Main application class for the HyperOrder system.
 * Designed to handle 20,000+ orders/second with Java 21 Virtual Threads.
 *
 * @author HyperOrder Team
 * @version 1.0.0
 */
@SpringBootApplication
@EnableCaching
@EnableAsync
@EnableScheduling
@EnableJpaAuditing
public class HyperOrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(HyperOrderApplication.class, args);
    }
}
