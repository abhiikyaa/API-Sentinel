package com.apisentinel.api_sentinel.scheduler;

import com.apisentinel.api_sentinel.config.MonitoringProperties;
import com.apisentinel.api_sentinel.monitoring.HealthCheckRunner;
import com.apisentinel.api_sentinel.repository.MonitoredApiRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HealthCheckSchedulerTest {

    private final MonitoringProperties props = new MonitoringProperties(
            true, Duration.ofSeconds(15), 2, 65536,
            Duration.ofSeconds(3), Duration.ofSeconds(10),
            30, 86400, 500, 15000,
            false, 3, false, Set.of(80, 443), Set.of(), 10
    );

    @Test
    void preventsOverlappingChecksAndIsolatesFailures() throws InterruptedException {
        MonitoredApiRepository repo = mock(MonitoredApiRepository.class);
        HealthCheckRunner runner = mock(HealthCheckRunner.class);
        when(repo.findDueEnabledIds(any(Instant.class), any(Pageable.class))).thenReturn(List.of(1L, 2L));

        CountDownLatch api1Started = new CountDownLatch(1);
        CountDownLatch releaseApi1 = new CountDownLatch(1);
        AtomicInteger api1Calls = new AtomicInteger();

        doAnswer(inv -> {
            api1Calls.incrementAndGet();
            api1Started.countDown();
            releaseApi1.await(5, TimeUnit.SECONDS);
            return null;
        }).when(runner).executeAndRecord(1L);

        doThrow(new RuntimeException("simulated failure")).when(runner).executeAndRecord(2L);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            HealthCheckScheduler scheduler = new HealthCheckScheduler(repo, runner, pool, props);
            scheduler.dispatchDueChecks();
            assertThat(api1Started.await(5, TimeUnit.SECONDS)).isTrue();

            // Dispatch again while api 1 is still running — must NOT overlap
            scheduler.dispatchDueChecks();
            releaseApi1.countDown();

            pool.shutdown();
            assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();

            assertThat(api1Calls.get()).isEqualTo(1);
            assertThat(scheduler.inFlightCount()).isZero();
        } finally {
            pool.shutdownNow();
        }
    }
}
