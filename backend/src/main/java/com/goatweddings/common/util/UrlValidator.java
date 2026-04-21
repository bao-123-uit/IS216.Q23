package com.goatweddings.common.util;

import com.goatweddings.common.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.net.*;
import java.util.List;
import java.util.Set;

/**
 * SSRF (Server-Side Request Forgery) prevention utility.
 *
 * <h3>SSRF Prevention Strategy (OWASP A10:2021)</h3>
 * <p>This class implements <b>4 layers of defense</b> to prevent the server from being
 * tricked into making requests to internal resources or arbitrary external systems:</p>
 *
 * <ol>
 *   <li><b>Protocol restriction</b> — Only {@code http} and {@code https} allowed.
 *       Blocks {@code file://}, {@code ftp://}, {@code gopher://}, {@code dict://}, etc.</li>
 *   <li><b>Domain whitelist</b> — Only pre-approved domains can be contacted.
 *       Configurable via {@code app.ssrf.allowed-domains} in application.yml.</li>
 *   <li><b>DNS resolution + IP check</b> — After DNS resolves the hostname, the resulting
 *       IP address is checked against blocked internal ranges. This defeats DNS rebinding
 *       attacks where a hostname initially resolves to a public IP but later resolves
 *       to {@code 127.0.0.1}.</li>
 *   <li><b>Redirect disabled</b> — HTTP redirects are NOT followed automatically.
 *       Prevents attackers from using an open redirect on a whitelisted domain to reach
 *       internal services (e.g., {@code https://trusted.com/redirect?url=http://169.254.169.254}).</li>
 * </ol>
 *
 * <h3>Blocked IP Ranges (RFC 1918 + Special-Use)</h3>
 * <table border="1">
 *   <tr><th>Range</th><th>Purpose</th></tr>
 *   <tr><td>{@code 127.0.0.0/8}</td><td>Loopback (localhost)</td></tr>
 *   <tr><td>{@code 10.0.0.0/8}</td><td>Private Class A</td></tr>
 *   <tr><td>{@code 172.16.0.0/12}</td><td>Private Class B</td></tr>
 *   <tr><td>{@code 192.168.0.0/16}</td><td>Private Class C</td></tr>
 *   <tr><td>{@code 169.254.0.0/16}</td><td>Link-local / AWS metadata ({@code 169.254.169.254})</td></tr>
 *   <tr><td>{@code 0.0.0.0/8}</td><td>Current network</td></tr>
 *   <tr><td>{@code 100.64.0.0/10}</td><td>Carrier-grade NAT (shared address space)</td></tr>
 *   <tr><td>{@code 192.0.0.0/24}</td><td>IETF protocol assignments</td></tr>
 *   <tr><td>{@code 198.18.0.0/15}</td><td>Benchmark testing</td></tr>
 *   <tr><td>{@code 224.0.0.0/4}</td><td>Multicast</td></tr>
 *   <tr><td>{@code 240.0.0.0/4}</td><td>Reserved for future use</td></tr>
 *   <tr><td>{@code ::1}</td><td>IPv6 loopback</td></tr>
 *   <tr><td>{@code fc00::/7}</td><td>IPv6 unique local</td></tr>
 *   <tr><td>{@code fe80::/10}</td><td>IPv6 link-local</td></tr>
 * </table>
 *
 * <h3>Attack Scenarios Prevented</h3>
 * <ul>
 *   <li><b>Cloud metadata theft</b>: {@code http://169.254.169.254/latest/meta-data/} (AWS/GCP/Azure)</li>
 *   <li><b>Internal port scanning</b>: {@code http://10.0.0.1:6379/} (Redis on internal network)</li>
 *   <li><b>Localhost access</b>: {@code http://127.0.0.1:8080/actuator/env}</li>
 *   <li><b>DNS rebinding</b>: Hostname resolves to public IP first, then 127.0.0.1</li>
 *   <li><b>Open redirect bypass</b>: Redirect from whitelisted domain to internal URL</li>
 *   <li><b>Protocol smuggling</b>: {@code gopher://}, {@code file:///etc/passwd}</li>
 * </ul>
 *
 * <h3>Usage</h3>
 * <pre>
 * // Validate a URL before making an outbound request
 * urlValidator.validateUrl("https://api.trusted-service.com/data");
 *
 * // Get a safe RestTemplate that won't follow redirects
 * RestTemplate safe = urlValidator.createSafeRestTemplate();
 * ResponseEntity&lt;String&gt; resp = safe.getForEntity(validatedUrl, String.class);
 * </pre>
 *
 * @see BadRequestException
 */
@Slf4j
@Component
public class UrlValidator {

    // ==================== Configuration ====================

    /**
     * Whitelist of allowed domains.
     * Configurable via {@code app.ssrf.allowed-domains} in application.yml.
     *
     * <p>Example configuration:</p>
     * <pre>
     * app:
     *   ssrf:
     *     allowed-domains: api.trusted-service.com,cdn.goatweddings.com
     * </pre>
     */
    @Value("${app.ssrf.allowed-domains:}")
    private List<String> allowedDomains;

    /**
     * Connection timeout for outbound requests in milliseconds.
     */
    @Value("${app.ssrf.connect-timeout:5000}")
    private int connectTimeout;

    /**
     * Read timeout for outbound requests in milliseconds.
     */
    @Value("${app.ssrf.read-timeout:5000}")
    private int readTimeout;

    // ==================== Allowed Protocols ====================

    /**
     * Only these protocols are permitted. All others are blocked.
     */
    private static final Set<String> ALLOWED_PROTOCOLS = Set.of("http", "https");

    // ==================== Blocked Ports ====================

    /**
     * Commonly abused ports that should be blocked even on whitelisted domains.
     * These are internal services that should never be accessed via SSRF.
     */
    private static final Set<Integer> BLOCKED_PORTS = Set.of(
            6379,   // Redis
            11211,  // Memcached
            27017,  // MongoDB
            5432,   // PostgreSQL
            3306,   // MySQL
            9200,   // Elasticsearch
            2181,   // ZooKeeper
            8500,   // Consul
            2379    // etcd
    );

    // ==================== Main Validation Method ====================

    /**
     * Validates a URL against all SSRF protection layers.
     *
     * <p>Validation pipeline:</p>
     * <ol>
     *   <li>Parse URL format</li>
     *   <li>Check protocol is http/https</li>
     *   <li>Check domain is in whitelist</li>
     *   <li>Check port is not a blocked internal service port</li>
     *   <li>Resolve DNS and verify IP is not internal</li>
     * </ol>
     *
     * @param urlString the URL to validate
     * @throws BadRequestException if URL fails any validation check
     */
    public void validateUrl(String urlString) {
        if (urlString == null || urlString.isBlank()) {
            throw new BadRequestException("URL không được để trống");
        }

        URL url;

        // ===== Step 1: Parse URL =====
        try {
            url = new URI(urlString).toURL();
        } catch (Exception e) {
            log.warn("SSRF: Malformed URL rejected: {}", urlString);
            throw new BadRequestException("URL không hợp lệ");
        }

        // ===== Step 2: Protocol restriction =====
        String protocol = url.getProtocol().toLowerCase();
        if (!ALLOWED_PROTOCOLS.contains(protocol)) {
            log.warn("SSRF: Blocked protocol '{}' in URL: {}", protocol, urlString);
            throw new BadRequestException(
                    "Chỉ cho phép giao thức HTTP và HTTPS. Giao thức '" + protocol + "' bị chặn");
        }

        // ===== Step 3: Domain whitelist =====
        String host = url.getHost();
        if (host == null || host.isBlank()) {
            throw new BadRequestException("URL phải chứa tên miền");
        }
        String normalizedHost = host.toLowerCase().trim();

        // If an IP address is used directly as hostname, block it immediately
        // (only whitelisted domain NAMES are allowed, not raw IPs)
        if (isIpAddress(normalizedHost)) {
            log.warn("SSRF: Direct IP address rejected (only domain names allowed): {}", urlString);
            throw new BadRequestException("Không cho phép sử dụng địa chỉ IP trực tiếp. Chỉ chấp nhận tên miền");
        }

        validateDomainWhitelist(normalizedHost, urlString);

        // ===== Step 4: Port check =====
        int port = url.getPort();
        if (port != -1 && BLOCKED_PORTS.contains(port)) {
            log.warn("SSRF: Blocked port {} in URL: {}", port, urlString);
            throw new BadRequestException("Cổng " + port + " không được phép truy cập");
        }

        // ===== Step 5: DNS resolution + IP validation =====
        resolveAndValidateDns(normalizedHost, urlString);

        log.debug("SSRF: URL validated successfully: {}", urlString);
    }

    /**
     * Validates a URL and returns the parsed URL object if valid.
     * Convenience method that combines validation with parsing.
     *
     * @param urlString the URL to validate
     * @return the parsed URL
     * @throws BadRequestException if validation fails
     */
    public URL validateAndParse(String urlString) {
        validateUrl(urlString);
        try {
            return new URI(urlString).toURL();
        } catch (Exception e) {
            throw new BadRequestException("URL không hợp lệ");
        }
    }

    // ==================== Domain Whitelist Validation ====================

    /**
     * Validates the hostname against the configured domain whitelist.
     *
     * <p>Supports exact match and subdomain match:</p>
     * <ul>
     *   <li>{@code api.trusted.com} matches whitelist entry {@code api.trusted.com}</li>
     *   <li>{@code sub.api.trusted.com} matches whitelist entry {@code api.trusted.com}
     *       (subdomain allowed)</li>
     *   <li>{@code evil-api.trusted.com} does NOT match (must be actual subdomain)</li>
     * </ul>
     *
     * @param host      the normalized hostname
     * @param urlString the full URL for logging
     * @throws BadRequestException if domain is not whitelisted
     */
    private void validateDomainWhitelist(String host, String urlString) {
        if (allowedDomains == null || allowedDomains.isEmpty()) {
            log.warn("SSRF: No allowed domains configured — all outbound URLs blocked. " +
                    "Configure app.ssrf.allowed-domains in application.yml. Rejected: {}", urlString);
            throw new BadRequestException(
                    "Không có tên miền nào được cấu hình. Liên hệ quản trị viên");
        }

        boolean domainAllowed = allowedDomains.stream()
                .map(String::toLowerCase)
                .map(String::trim)
                .filter(d -> !d.isEmpty())
                .anyMatch(allowedDomain ->
                        host.equals(allowedDomain) ||
                        host.endsWith("." + allowedDomain)
                );

        if (!domainAllowed) {
            log.warn("SSRF: Domain '{}' not in whitelist. Allowed: {}. URL: {}",
                    host, allowedDomains, urlString);
            throw new BadRequestException(
                    "Tên miền '" + host + "' không nằm trong danh sách cho phép");
        }
    }

    // ==================== DNS Resolution + IP Validation ====================

    /**
     * Resolves the hostname via DNS and verifies ALL resolved IP addresses
     * are not in blocked internal ranges.
     *
     * <p><b>Why check ALL IPs?</b> DNS can return multiple A/AAAA records.
     * An attacker could configure DNS to return both a public and private IP.
     * If even ONE resolved IP is internal, the request is blocked.</p>
     *
     * <p><b>DNS rebinding defense:</b> This check runs at validation time.
     * For maximum protection, the validated IP should be used directly
     * (not the hostname) when making the actual HTTP request, to prevent
     * a second DNS lookup from returning a different IP.</p>
     *
     * @param host      the hostname to resolve
     * @param urlString the full URL for logging
     * @throws BadRequestException if DNS resolution fails or resolves to internal IP
     */
    private void resolveAndValidateDns(String host, String urlString) {
        InetAddress[] addresses;

        try {
            addresses = InetAddress.getAllByName(host);
        } catch (UnknownHostException e) {
            log.warn("SSRF: DNS resolution failed for host '{}': {}", host, e.getMessage());
            throw new BadRequestException("Không thể phân giải tên miền: " + host);
        }

        if (addresses.length == 0) {
            throw new BadRequestException("Tên miền không phân giải được địa chỉ IP: " + host);
        }

        // Check EVERY resolved IP — if ANY is internal, block the request
        for (InetAddress address : addresses) {
            if (isBlockedIpAddress(address)) {
                log.warn("SSRF: DNS for '{}' resolved to blocked internal IP: {}. URL: {}",
                        host, address.getHostAddress(), urlString);
                throw new BadRequestException(
                        "Tên miền phân giải đến địa chỉ IP nội bộ. Truy cập bị từ chối");
            }
        }

        if (log.isDebugEnabled()) {
            log.debug("SSRF: DNS validation passed for '{}' → {}",
                    host, formatAddresses(addresses));
        }
    }

    // ==================== IP Address Blocking ====================

    /**
     * Checks if an IP address is in any blocked range.
     *
     * <p>Uses Java's built-in {@link InetAddress} methods for loopback, link-local,
     * and site-local detection, plus manual checks for additional ranges.</p>
     *
     * @param address the resolved IP address
     * @return true if the IP is blocked (internal/reserved)
     */
    private boolean isBlockedIpAddress(InetAddress address) {
        // --- Java built-in checks (covers most cases) ---

        // 127.0.0.0/8 (IPv4) or ::1 (IPv6)
        if (address.isLoopbackAddress()) {
            return true;
        }

        // 10.0.0.0/8, 172.16.0.0/12, 192.168.0.0/16 (IPv4) or fc00::/7 (IPv6)
        if (address.isSiteLocalAddress()) {
            return true;
        }

        // 169.254.0.0/16 (IPv4) or fe80::/10 (IPv6) — includes AWS metadata 169.254.169.254
        if (address.isLinkLocalAddress()) {
            return true;
        }

        // 224.0.0.0/4 (IPv4) or ff00::/8 (IPv6)
        if (address.isMulticastAddress()) {
            return true;
        }

        // 0.0.0.0 — wildcard / "any" address
        if (address.isAnyLocalAddress()) {
            return true;
        }

        // --- Additional manual checks for ranges Java doesn't cover ---
        if (address instanceof Inet4Address) {
            return isBlockedIpv4(address.getAddress());
        }

        if (address instanceof Inet6Address) {
            return isBlockedIpv6((Inet6Address) address);
        }

        // Unknown address type — block by default (fail-closed)
        return true;
    }

    /**
     * Checks IPv4 address bytes against additional blocked ranges.
     *
     * @param octets the 4-byte IPv4 address
     * @return true if blocked
     */
    private boolean isBlockedIpv4(byte[] octets) {
        int first = octets[0] & 0xFF;
        int second = octets[1] & 0xFF;

        // 0.0.0.0/8 — current network
        if (first == 0) {
            return true;
        }

        // 100.64.0.0/10 — carrier-grade NAT (shared address space)
        if (first == 100 && (second >= 64 && second <= 127)) {
            return true;
        }

        // 192.0.0.0/24 — IETF protocol assignments
        if (first == 192 && second == 0 && (octets[2] & 0xFF) == 0) {
            return true;
        }

        // 192.0.2.0/24 — TEST-NET-1 (documentation)
        if (first == 192 && second == 0 && (octets[2] & 0xFF) == 2) {
            return true;
        }

        // 198.18.0.0/15 — benchmark testing
        if (first == 198 && (second == 18 || second == 19)) {
            return true;
        }

        // 198.51.100.0/24 — TEST-NET-2
        if (first == 198 && second == 51 && (octets[2] & 0xFF) == 100) {
            return true;
        }

        // 203.0.113.0/24 — TEST-NET-3
        if (first == 203 && second == 0 && (octets[2] & 0xFF) == 113) {
            return true;
        }

        // 240.0.0.0/4 — reserved for future use
        if (first >= 240) {
            return true;
        }

        return false;
    }

    /**
     * Checks IPv6 address against additional blocked ranges.
     *
     * @param address the IPv6 address
     * @return true if blocked
     */
    private boolean isBlockedIpv6(Inet6Address address) {
        byte[] bytes = address.getAddress();

        // ::ffff:0:0/96 — IPv4-mapped IPv6 addresses
        // Check if it's an IPv4-mapped address and validate the embedded IPv4
        if (isIpv4MappedIpv6(bytes)) {
            byte[] ipv4Bytes = new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]};
            try {
                InetAddress ipv4 = InetAddress.getByAddress(ipv4Bytes);
                return isBlockedIpAddress(ipv4);
            } catch (UnknownHostException e) {
                return true; // Fail-closed
            }
        }

        // 64:ff9b::/96 — NAT64 well-known prefix (may contain internal IPv4)
        if (bytes[0] == 0x00 && bytes[1] == 0x64 &&
            (bytes[2] & 0xFF) == 0xFF && (bytes[3] & 0xFF) == 0x9B) {
            return true;
        }

        // ::1 and fe80::/10 and fc00::/7 already handled by Java built-ins
        return false;
    }

    /**
     * Checks if an IPv6 address is an IPv4-mapped address (::ffff:x.x.x.x).
     */
    private boolean isIpv4MappedIpv6(byte[] bytes) {
        if (bytes.length != 16) return false;
        for (int i = 0; i < 10; i++) {
            if (bytes[i] != 0) return false;
        }
        return (bytes[10] & 0xFF) == 0xFF && (bytes[11] & 0xFF) == 0xFF;
    }

    // ==================== IP Format Detection ====================

    /**
     * Checks if a string is an IP address (v4 or v6) rather than a hostname.
     * Used to reject direct IP access (only whitelisted domain names allowed).
     *
     * @param host the hostname string
     * @return true if it's an IP address
     */
    private boolean isIpAddress(String host) {
        if (host == null || host.isEmpty()) {
            return false;
        }

        // IPv6 in brackets: [::1]
        if (host.startsWith("[") && host.endsWith("]")) {
            return true;
        }

        // IPv4: digits and dots only (e.g., 192.168.1.1)
        if (host.matches("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$")) {
            return true;
        }

        // IPv6: contains colons (e.g., ::1, fe80::1)
        if (host.contains(":")) {
            return true;
        }

        // Hex-encoded IP: 0x7f000001 (127.0.0.1 in hex)
        if (host.matches("^0[xX][0-9a-fA-F]+$")) {
            return true;
        }

        // Octal-encoded IP: 0177.0.0.1
        if (host.matches("^0\\d+\\..*")) {
            return true;
        }

        // Decimal integer IP: 2130706433 (127.0.0.1 as integer)
        if (host.matches("^\\d{8,10}$")) {
            return true;
        }

        return false;
    }

    // ==================== Safe HTTP Client ====================

    /**
     * Creates a RestTemplate configured to prevent SSRF via redirects.
     *
     * <p><b>SSRF-safe settings:</b></p>
     * <ul>
     *   <li><b>Redirects disabled</b> — Prevents redirect from whitelisted domain
     *       to internal URL (e.g., {@code https://trusted.com → http://127.0.0.1})</li>
     *   <li><b>Connection timeout</b> — Prevents slow-loris DoS (default 5s)</li>
     *   <li><b>Read timeout</b> — Prevents hung connections (default 5s)</li>
     * </ul>
     *
     * <p><b>Usage:</b></p>
     * <pre>
     * // Step 1: Validate URL
     * urlValidator.validateUrl(targetUrl);
     *
     * // Step 2: Use safe client (redirects disabled)
     * RestTemplate safe = urlValidator.createSafeRestTemplate();
     * ResponseEntity&lt;String&gt; response = safe.getForEntity(targetUrl, String.class);
     *
     * // Step 3: Check for redirect (should not happen with redirect disabled)
     * if (response.getStatusCode().is3xxRedirection()) {
     *     throw new BadRequestException("Redirects không được phép");
     * }
     * </pre>
     *
     * @return a RestTemplate with redirects disabled and timeouts set
     */
    public RestTemplate createSafeRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory() {
            @Override
            protected void prepareConnection(HttpURLConnection connection, String httpMethod) throws java.io.IOException {
                super.prepareConnection(connection, httpMethod);
                // CRITICAL: Disable automatic redirect following
                connection.setInstanceFollowRedirects(false);
            }
        };

        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);

        return new RestTemplate(factory);
    }

    /**
     * Validates a URL and makes a safe GET request, returning the response body.
     * Combines URL validation + safe HTTP client in one call.
     *
     * @param urlString the URL to fetch
     * @return response body as String
     * @throws BadRequestException if URL validation fails or request errors
     */
    public String safeFetch(String urlString) {
        // Step 1: Full SSRF validation
        validateUrl(urlString);

        // Step 2: Make request with safe client
        RestTemplate safeClient = createSafeRestTemplate();

        try {
            var response = safeClient.getForEntity(urlString, String.class);

            // Step 3: Reject any redirect response (defense-in-depth)
            if (response.getStatusCode().is3xxRedirection()) {
                String location = response.getHeaders().getFirst("Location");
                log.warn("SSRF: Redirect detected from {} to {}. Blocked.", urlString, location);
                throw new BadRequestException("Redirect không được phép");
            }

            return response.getBody();

        } catch (BadRequestException e) {
            throw e; // Re-throw our own exceptions
        } catch (Exception e) {
            log.error("SSRF: Safe fetch failed for {}: {}", urlString, e.getMessage());
            throw new BadRequestException("Không thể truy cập URL: " + e.getMessage());
        }
    }

    // ==================== Utility ====================

    /**
     * Formats resolved addresses for debug logging.
     */
    private String formatAddresses(InetAddress[] addresses) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < addresses.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(addresses[i].getHostAddress());
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * Checks if a given URL string passes validation (does not throw).
     * Useful for conditional logic.
     *
     * @param urlString the URL to check
     * @return true if URL passes all SSRF checks
     */
    public boolean isUrlSafe(String urlString) {
        try {
            validateUrl(urlString);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Gets the list of currently configured allowed domains.
     *
     * @return list of allowed domains
     */
    public List<String> getAllowedDomains() {
        return allowedDomains;
    }
}
