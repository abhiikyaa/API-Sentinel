package com.apisentinel.api_sentinel.monitoring;

import com.apisentinel.api_sentinel.config.MonitoringProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Performs bounded outbound health checks with:
 * - DNS/SSRF revalidation right before connecting (and on every hop if redirects enabled)
 * - Redirects disabled by default
 * - Strict connect and overall request timeouts
 * - Response body size cap (no unbounded memory reads)
 * - Monotonic clock latency measurement (System.nanoTime)
 * - Minimal allowlisted headers (never forwards user cookies or Authorization)
 */
@Component
public class SafeHttpMonitoringClient {

    private static final String USER_AGENT = "API-Sentinel-HealthMonitor/1.0";

    private final MonitoringProperties props;
    private final UrlSafetyValidator urlSafetyValidator;
    private final HttpClient httpClient;

    public SafeHttpMonitoringClient(MonitoringProperties props, UrlSafetyValidator urlSafetyValidator) {
        this.props = props;
        this.urlSafetyValidator = urlSafetyValidator;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(props.connectTimeout())
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public HealthCheckOutcome execute(String targetUrl,
                                      String httpMethod,
                                      int timeoutMs,
                                      String expectedStatusCodes,
                                      String expectedBodySubstring) {
        Instant startedAt = Instant.now();
        long startNano = System.nanoTime();
        int effectiveTimeoutMs = Math.min(timeoutMs, (int) props.requestTimeout().toMillis());
        ExpectedStatusPolicy statusPolicy = ExpectedStatusPolicy.parse(expectedStatusCodes);

        try {
            String currentUrl = targetUrl;
            int redirectsRemaining = props.allowRedirects() ? props.maxRedirects() : 0;

            while (true) {
                // Re-resolve and revalidate DNS/IP immediately before each request hop
                UrlSafetyValidator.ValidatedTarget target = urlSafetyValidator.validate(currentUrl);

                HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                        .uri(target.uri())
                        .timeout(Duration.ofMillis(effectiveTimeoutMs))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "*/*");

                if ("HEAD".equalsIgnoreCase(httpMethod)) {
                    reqBuilder.method("HEAD", HttpRequest.BodyPublishers.noBody());
                } else {
                    reqBuilder.GET();
                }

                HttpResponse<InputStream> response = httpClient.send(
                        reqBuilder.build(),
                        HttpResponse.BodyHandlers.ofInputStream()
                );

                int statusCode = response.statusCode();
                if (isRedirect(statusCode)) {
                    closeQuietly(response.body());
                    if (!props.allowRedirects()) {
                        long latencyMs = elapsedMs(startNano);
                        return statusPolicy.matches(statusCode)
                                ? HealthCheckOutcome.healthy(startedAt, latencyMs, statusCode)
                                : HealthCheckOutcome.unhealthy(startedAt, latencyMs, statusCode,
                                        "REDIRECT_DISALLOWED", "Redirect response rejected by policy (HTTP " + statusCode + ")");
                    }
                    if (redirectsRemaining <= 0) {
                        return HealthCheckOutcome.unhealthy(startedAt, elapsedMs(startNano), statusCode,
                                "TOO_MANY_REDIRECTS", "Maximum redirect hops exceeded");
                    }
                    String location = response.headers().firstValue("Location").orElse(null);
                    if (location == null || location.isBlank()) {
                        return HealthCheckOutcome.unhealthy(startedAt, elapsedMs(startNano), statusCode,
                                "INVALID_REDIRECT", "Redirect missing Location header");
                    }
                    URI resolved = target.uri().resolve(location.trim());
                    currentUrl = resolved.toString();
                    redirectsRemaining--;
                    continue;
                }

                String bodySnippet = readBoundedBody(response.body(), props.maxResponseBytes());
                long latencyMs = elapsedMs(startNano);

                if (!statusPolicy.matches(statusCode)) {
                    return HealthCheckOutcome.unhealthy(startedAt, latencyMs, statusCode,
                            "UNEXPECTED_STATUS", "Unexpected HTTP status " + statusCode);
                }
                if (expectedBodySubstring != null && !expectedBodySubstring.isBlank()
                        && !"HEAD".equalsIgnoreCase(httpMethod)
                        && !bodySnippet.contains(expectedBodySubstring)) {
                    return HealthCheckOutcome.unhealthy(startedAt, latencyMs, statusCode,
                            "CONTENT_MISMATCH", "Expected response content check failed");
                }
                return HealthCheckOutcome.healthy(startedAt, latencyMs, statusCode);
            }
        } catch (UrlSafetyValidator.UnsafeUrlException ex) {
            return HealthCheckOutcome.unhealthy(startedAt, elapsedMs(startNano), null,
                    "SSRF_POLICY_BLOCKED", ex.getMessage());
        } catch (HttpTimeoutException ex) {
            return HealthCheckOutcome.unhealthy(startedAt, elapsedMs(startNano), null,
                    "TIMEOUT", "Target request timed out");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return HealthCheckOutcome.unhealthy(startedAt, elapsedMs(startNano), null,
                    "INTERRUPTED", "Health check interrupted");
        } catch (IOException ex) {
            return HealthCheckOutcome.unhealthy(startedAt, elapsedMs(startNano), null,
                    "NETWORK_ERROR", "Target connection or I/O failure");
        } catch (IllegalArgumentException ex) {
            return HealthCheckOutcome.unhealthy(startedAt, elapsedMs(startNano), null,
                    "INVALID_REQUEST", "Invalid monitoring request configuration");
        }
    }

    private static boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }

    private static String readBoundedBody(InputStream stream, int maxBytes) throws IOException {
        if (stream == null) {
            return "";
        }
        try (InputStream in = stream) {
            byte[] buffer = in.readNBytes(maxBytes);
            return new String(buffer, StandardCharsets.UTF_8);
        }
    }

    private static void closeQuietly(InputStream stream) {
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static long elapsedMs(long startNano) {
        return TimeUnit.NANOSECONDS.toMillis(Math.max(0L, System.nanoTime() - startNano));
    }
}
