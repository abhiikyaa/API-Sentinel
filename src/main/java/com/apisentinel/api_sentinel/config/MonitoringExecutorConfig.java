package com.apisentinel.api_sentinel.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Configuration
public class MonitoringExecutorConfig {

    @Bean(name = "monitoringTaskExecutor")
    public Executor monitoringTaskExecutor(MonitoringProperties props) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        int max = props.maxConcurrentChecks();
        executor.setCorePoolSize(Math.min(2, max));
        executor.setMaxPoolSize(max);
        executor.setQueueCapacity(Math.max(16, max * 4));
        executor.setThreadNamePrefix("sentinel-check-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(prefix = "sentinel.monitoring", name = "scheduler-enabled", havingValue = "true", matchIfMissing = true)
    static class SchedulingActivation {
    }
}
