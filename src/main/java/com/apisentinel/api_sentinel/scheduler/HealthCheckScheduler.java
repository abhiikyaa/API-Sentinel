package com.apisentinel.api_sentinel.scheduler;

import com.apisentinel.api_sentinel.config.MonitoringProperties;
import com.apisentinel.api_sentinel.monitoring.HealthCheckRunner;
import com.apisentinel.api_sentinel.repository.MonitoredApiRepository;
import com.apisentinel.api_sentinel.security.LogSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Component
public class HealthCheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(HealthCheckScheduler.class);

    private final MonitoredApiRepository apiRepository;
    private final HealthCheckRunner checkRunner;
    private final Executor monitoringTaskExecutor;
    private final MonitoringProperties props;
    private final Set<Long> inFlightApiIds = ConcurrentHashMap.newKeySet();

    public HealthCheckScheduler(MonitoredApiRepository apiRepository,
                                HealthCheckRunner checkRunner,
                                @Qualifier("monitoringTaskExecutor") Executor monitoringTaskExecutor,
                                MonitoringProperties props) {
        this.apiRepository = apiRepository;
        this.checkRunner = checkRunner;
        this.monitoringTaskExecutor = monitoringTaskExecutor;
        this.props = props;
    }

    @Scheduled(fixedDelayString = "${sentinel.monitoring.poll-interval:PT15S}")
    public void dispatchDueChecks() {
        int batchSize = Math.max(10, props.maxConcurrentChecks() * 2);
        List<Long> dueIds;
        try {
            dueIds = apiRepository.findDueEnabledIds(Instant.now(), PageRequest.of(0, batchSize));
        } catch (RuntimeException ex) {
            log.error("Failed to query due endpoints: {}", LogSanitizer.sanitize(ex.getClass().getSimpleName()));
            return;
        }

        for (Long apiId : dueIds) {
            if (!inFlightApiIds.add(apiId)) {
                continue; // Prevent overlapping checks for the same endpoint
            }
            try {
                monitoringTaskExecutor.execute(() -> {
                    try {
                        checkRunner.executeAndRecord(apiId);
                    } catch (RuntimeException ex) {
                        log.warn("Isolated health-check error for apiId={}: {}",
                                apiId, LogSanitizer.sanitize(ex.getClass().getSimpleName()));
                    } finally {
                        inFlightApiIds.remove(apiId);
                    }
                });
            } catch (RejectedExecutionException ex) {
                inFlightApiIds.remove(apiId);
                log.warn("Monitoring executor saturated; deferring remaining due checks");
                break;
            }
        }
    }

    public int inFlightCount() {
        return inFlightApiIds.size();
    }
}
