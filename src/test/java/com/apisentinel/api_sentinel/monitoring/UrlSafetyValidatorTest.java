package com.apisentinel.api_sentinel.monitoring;

import com.apisentinel.api_sentinel.config.MonitoringProperties;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlSafetyValidatorTest {

    private MonitoringProperties props(boolean allowArbitraryPublic, Set<String> allowlist) {
        return new MonitoringProperties(
                false, Duration.ofSeconds(15), 4, 65536,
                Duration.ofSeconds(3), Duration.ofSeconds(10),
                30, 86400, 500, 15000,
                false, 3, allowArbitraryPublic, Set.of(80, 443), allowlist, 10
        );
    }

    private UrlSafetyValidator validator(MonitoringProperties props, Map<String, String> dnsMap) {
        return new UrlSafetyValidator(props, host -> {
            String ip = dnsMap.get(host);
            if (ip == null) {
                throw new UnknownHostException(host);
            }
            return new InetAddress[]{InetAddress.getByName(ip)};
        });
    }

    @Test
    void allowsPublicAllowlistedHost() {
        var v = validator(props(false, Set.of("api.example.com")), Map.of("api.example.com", "93.184.216.34"));
        var target = v.validate("https://api.example.com/health");
        assertThat(target.host()).isEqualTo("api.example.com");
        assertThat(target.port()).isEqualTo(443);
    }

    @Test
    void rejectsNonAllowlistedHostWhenArbitraryDisabled() {
        var v = validator(props(false, Set.of("api.example.com")), Map.of("other.example.org", "93.184.216.34"));
        assertThatThrownBy(() -> v.validate("https://other.example.org/health"))
                .isInstanceOf(UrlSafetyValidator.UnsafeUrlException.class)
                .hasMessageContaining("allowlist");
    }

    @Test
    void allowsPublicHostWhenArbitraryEnabled() {
        var v = validator(props(true, Set.of()), Map.of("public.example.org", "93.184.216.34"));
        var target = v.validate("https://public.example.org/status");
        assertThat(target.host()).isEqualTo("public.example.org");
    }

    @Test
    void rejectsNonHttpSchemesUserInfoFragmentsAndPorts() {
        var v = validator(props(true, Set.of()), Map.of("public.example.org", "93.184.216.34"));
        assertThatThrownBy(() -> v.validate("file:///etc/passwd")).isInstanceOf(UrlSafetyValidator.UnsafeUrlException.class);
        assertThatThrownBy(() -> v.validate("gopher://public.example.org/1")).isInstanceOf(UrlSafetyValidator.UnsafeUrlException.class);
        assertThatThrownBy(() -> v.validate("http://user:pass@public.example.org/")).isInstanceOf(UrlSafetyValidator.UnsafeUrlException.class);
        assertThatThrownBy(() -> v.validate("https://public.example.org/health#frag")).isInstanceOf(UrlSafetyValidator.UnsafeUrlException.class);
        assertThatThrownBy(() -> v.validate("http://public.example.org:8080/health")).isInstanceOf(UrlSafetyValidator.UnsafeUrlException.class);
    }

    @Test
    void rejectsLoopbackPrivateLinkLocalMetadataAndIpv6BlockedRanges() {
        var v = validator(props(true, Set.of()), Map.ofEntries(
                Map.entry("loop.test", "127.0.0.1"),
                Map.entry("zero.test", "0.0.0.0"),
                Map.entry("rfc1918a.test", "10.0.0.5"),
                Map.entry("rfc1918b.test", "172.16.1.1"),
                Map.entry("rfc1918c.test", "192.168.1.10"),
                Map.entry("cgnat.test", "100.64.0.1"),
                Map.entry("imds.test", "169.254.169.254"),
                Map.entry("v6loop.test", "::1"),
                Map.entry("v6link.test", "fe80::1"),
                Map.entry("v6ula.test", "fd00:ec2::254"),
                Map.entry("v6mapped.test", "::ffff:127.0.0.1")
        ));

        for (String host : new String[]{
                "localhost", "127.0.0.1", "loop.test", "zero.test",
                "rfc1918a.test", "rfc1918b.test", "rfc1918c.test",
                "cgnat.test", "imds.test", "v6loop.test", "v6link.test",
                "v6ula.test", "v6mapped.test"
        }) {
            assertThatThrownBy(() -> v.validate("http://" + host + "/health"))
                    .as("Expected SSRF block for host %s", host)
                    .isInstanceOf(UrlSafetyValidator.UnsafeUrlException.class);
        }
    }
}
