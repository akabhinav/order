package com.hyperorder.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.web.embedded.tomcat.TomcatProtocolHandlerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.support.TaskExecutorAdapter;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.concurrent.Executors;

/**
 * Configuration for Java 21 Virtual Threads.
 * Enables virtual threads for Tomcat and async processing.
 * Virtual threads allow handling 20,000+ concurrent requests with minimal memory overhead.
 */
@Configuration
@EnableAsync
@Slf4j
public class VirtualThreadsConfig implements AsyncConfigurer {

    /**
     * Configure Tomcat to use virtual threads for request handling.
     */
    @Bean
    public TomcatProtocolHandlerCustomizer<?> protocolHandlerVirtualThreadExecutorCustomizer() {
        return protocolHandler -> {
            log.info("Configuring Tomcat with Virtual Thread executor");
            protocolHandler.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        };
    }

    /**
     * Virtual thread executor for async processing.
     * Used by @Async annotated methods.
     */
    @Bean(TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME)
    public AsyncTaskExecutor virtualThreadExecutor() {
        log.info("Creating Virtual Thread executor for async tasks");
        return new TaskExecutorAdapter(Executors.newVirtualThreadPerTaskExecutor());
    }

    @Override
    public AsyncTaskExecutor getAsyncExecutor() {
        return virtualThreadExecutor();
    }
}
