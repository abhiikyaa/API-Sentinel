package com.apisentinel.api_sentinel.monitoring;

import com.apisentinel.api_sentinel.config.MonitoringProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Defense-in-depth URL and SSRF validator.
 * - Permits only http / https schemes without user-info components or fragments.
 * - Enforces configured port allowlist.
 * - Enforces host allowlist unless allowArbitraryPublicHosts is explicitly true.
 * - Resolves DNS and rejects loopback, private, link-local, multicast, unspecified,
 *   reserved, CGNAT (100.64.0.0/10), IPv6 ULA/link-local/mapped, and cloud metadata IPs.
 */
@Component
public class UrlSafetyValidator {

    private final MonitoringProperties props;
    private final DnsResolver dnsResolver;

    @Autowired
    public UrlSafetyValidator(MonitoringProperties props) {
        this(props, InetAddress::getAllByName);
    }

    UrlSafetyValidator(MonitoringProperties props, DnsResolver dnsResolver) {
        this.props = props;
        this.dnsResolver = dnsResolver;
    }

    public ValidatedTarget validate(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank() || rawUrl.length() > 2048) {
            throw new UnsafeUrlException("URL is empty or exceeds maximum length");
        }
        String trimmed = rawUrl.trim();
        if (containsControlChars(trimmed)) {
            throw new UnsafeUrlException("URL contains disallowed control characters");
        }

        final URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException ex) {
            throw new UnsafeUrlException("Malformed URL");
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new UnsafeUrlException("Only HTTP and HTTPS schemes are permitted");
        }
        if (uri.getRawUserInfo() != null) {
            throw new UnsafeUrlException("URL user-info credentials are not permitted");
        }
        if (uri.getRawFragment() != null) {
            throw new UnsafeUrlException("URL fragments are not permitted");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new UnsafeUrlException("URL host is required");
        }
        String normalizedHost = stripBrackets(host).toLowerCase(Locale.ROOT);
        if (normalizedHost.equals("localhost") || normalizedHost.endsWith(".localhost") || normalizedHost.endsWith(".local")) {
            throw new UnsafeUrlException("Localhost and local domains are not permitted");
        }

        int port = uri.getPort();
        int effectivePort = port == -1 ? (scheme.equals("https") ? 443 : 80) : port;
        if (!props.allowedPorts().contains(effectivePort)) {
            throw new UnsafeUrlException("Port is not permitted by monitoring policy");
        }

        if (!props.allowArbitraryPublicHosts()) {
            if (!isHostAllowlisted(normalizedHost)) {
                throw new UnsafeUrlException("Host is not in the approved monitoring allowlist");
            }
        }

        InetAddress[] resolved;
        try {
            resolved = dnsResolver.resolve(normalizedHost);
        } catch (UnknownHostException ex) {
            throw new UnsafeUrlException("Target host could not be resolved");
        }
        if (resolved == null || resolved.length == 0) {
            throw new UnsafeUrlException("Target host resolved to no addresses");
        }

        List<InetAddress> addresses = Arrays.asList(resolved);
        for (InetAddress address : addresses) {
            if (isBlockedAddress(address)) {
                throw new UnsafeUrlException("Target IP address is blocked by SSRF policy");
            }
        }

        return new ValidatedTarget(uri, normalizedHost, effectivePort, addresses.get(0));
    }

    private boolean isHostAllowlisted(String normalizedHost) {
        if (props.allowedHosts().isEmpty()) {
            return false;
        }
        for (String allowed : props.allowedHosts()) {
            if (normalizedHost.equals(allowed)) {
                return true;
            }
        }
        return false;
    }

    static boolean isBlockedAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }

        byte[] raw = address.getAddress();
        if (address instanceof Inet4Address) {
            return isBlockedIpv4(raw);
        }
        if (address instanceof Inet6Address) {
            return isBlockedIpv6(raw);
        }
        return true;
    }

    private static boolean isBlockedIpv4(byte[] b) {
        int o0 = b[0] & 0xFF;
        int o1 = b[1] & 0xFF;
        int o2 = b[2] & 0xFF;

        if (o0 == 0) return true;                            // 0.0.0.0/8 unspecified
        if (o0 == 10) return true;                           // 10.0.0.0/8 private
        if (o0 == 100 && o1 >= 64 && o1 <= 127) return true; // 100.64.0.0/10 CGNAT
        if (o0 == 127) return true;                          // 127.0.0.0/8 loopback
        if (o0 == 169 && o1 == 254) return true;             // 169.254.0.0/16 link-local & cloud metadata
        if (o0 == 172 && o1 >= 16 && o1 <= 31) return true;  // 172.16.0.0/12 private
        if (o0 == 192 && o1 == 0 && o2 == 0) return true;    // 192.0.0.0/24 IETF protocol
        if (o0 == 192 && o1 == 0 && o2 == 2) return true;    // 192.0.2.0/24 TEST-NET-1
        if (o0 == 192 && o1 == 168) return true;             // 192.168.0.0/16 private
        if (o0 == 198 && (o1 == 18 || o1 == 19)) return true;// 198.18.0.0/15 benchmarking
        if (o0 == 198 && o1 == 51 && o2 == 100) return true; // 198.51.100.0/24 TEST-NET-2
        if (o0 == 203 && o1 == 0 && o2 == 113) return true;  // 203.0.113.0/24 TEST-NET-3
        if (o0 >= 224) return true;                          // multicast & reserved (224.0.0.0/4, 240.0.0.0/4)
        return false;
    }

    private static boolean isBlockedIpv6(byte[] b) {
        int b0 = b[0] & 0xFF;
        int b1 = b[1] & 0xFF;

        // Unique local address fc00::/7
        if ((b0 & 0xFE) == 0xFC) {
            return true;
        }
        // Link-local fe80::/10
        if (b0 == 0xFE && (b1 & 0xC0) == 0x80) {
            return true;
        }
        // AWS IPv6 IMDS fd00:ec2::254 (already covered by fc00::/7)
        // IPv4-mapped IPv6 ::ffff:0:0/96
        boolean isIpv4Mapped = true;
        for (int i = 0; i < 10; i++) {
            if (b[i] != 0) {
                isIpv4Mapped = false;
                break;
            }
        }
        if (isIpv4Mapped && (b[10] & 0xFF) == 0xFF && (b[11] & 0xFF) == 0xFF) {
            byte[] ipv4 = Arrays.copyOfRange(b, 12, 16);
            return isBlockedIpv4(ipv4);
        }
        // IPv4-compatible IPv6 ::a.b.c.d
        boolean isIpv4Compatible = true;
        for (int i = 0; i < 12; i++) {
            if (b[i] != 0) {
                isIpv4Compatible = false;
                break;
            }
        }
        if (isIpv4Compatible) {
            return true;
        }
        // Documentation 2001:db8::/32
        if (b0 == 0x20 && b1 == 0x01 && (b[2] & 0xFF) == 0x0D && (b[3] & 0xFF) == 0xB8) {
            return true;
        }
        // NAT64 64:ff9b::/96 (could embed private IPv4)
        if (b0 == 0x00 && b1 == 0x64 && (b[2] & 0xFF) == 0xFF && (b[3] & 0xFF) == 0x9B) {
            return true;
        }
        return false;
    }

    private static String stripBrackets(String host) {
        if (host.startsWith("[") && host.endsWith("]")) {
            return host.substring(1, host.length() - 1);
        }
        return host;
    }

    private static boolean containsControlChars(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c <= 0x1F || c == 0x7F) {
                return true;
            }
        }
        return false;
    }

    @FunctionalInterface
    interface DnsResolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    public record ValidatedTarget(URI uri, String host, int port, InetAddress resolvedAddress) {
    }

    public static class UnsafeUrlException extends RuntimeException {
        public UnsafeUrlException(String message) {
            super(message);
        }
    }
}
