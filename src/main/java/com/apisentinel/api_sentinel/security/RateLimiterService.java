package com.apisentinel.api_sentinel.security;

import com.apisentinel.api_sentinel.config.SecurityProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class RateLimiterService {

    private final int loginMaxAttempts;
    private final Duration loginWindow;
    private final int apiMaxPerMinute;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimiterService(SecurityProperties props) {
        this.loginMaxAttempts = props.loginMaxAttempts();
        this.loginWindow = props.loginWindow();
        this.apiMaxPerMinute = props.apiMaxRequestsPerMinute();
    }

    public boolean allowLoginAttempt(String key) {
        return allow("login:" + key, loginMaxAttempts, loginWindow);
    }

    public boolean allowApiRequest(String key) {
        return allow("api:" + key, apiMaxPerMinute, Duration.ofMinutes(1));
    }

    public void resetLoginAttempts(String key) {
        buckets.remove("login:" + key);
    }

    private boolean allow(String bucketKey, int limit, Duration window) {
        Instant now = Instant.now();
        if (buckets.size() > 10_000) {
            buckets.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt));
        }
        Bucket bucket = buckets.compute(bucketKey, (k, existing) -> {
            if (existing == null || now.isAfter(existing.expiresAt)) {
                return new Bucket(now.plus(window), new AtomicInteger(0));
            }
            return existing;
        });
        return bucket.count.incrementAndGet() <= limit;
    }

    private record Bucket(Instant expiresAt, AtomicInteger count) {
    }
}
