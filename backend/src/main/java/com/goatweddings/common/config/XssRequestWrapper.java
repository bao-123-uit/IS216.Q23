package com.goatweddings.common.config;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.owasp.encoder.Encode;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * HttpServletRequest wrapper that sanitizes all user input to prevent XSS attacks.
 *
 * <p>Sanitizes:</p>
 * <ul>
 *   <li>Query parameters (getParameter, getParameterValues, getParameterMap)</li>
 *   <li>HTTP headers</li>
 *   <li>Request body (JSON payloads)</li>
 * </ul>
 *
 * <p>Uses OWASP Encoder for HTML encoding of output-bound data,
 * and regex stripping for dangerous input patterns.</p>
 *
 * @see XssFilter
 */
public class XssRequestWrapper extends HttpServletRequestWrapper {

    private final byte[] sanitizedBody;

    public XssRequestWrapper(HttpServletRequest request) {
        super(request);
        this.sanitizedBody = sanitizeBody(request);
    }

    // ==================== Parameter Sanitization ====================

    @Override
    public String getParameter(String name) {
        String value = super.getParameter(name);
        return sanitize(value);
    }

    @Override
    public String[] getParameterValues(String name) {
        String[] values = super.getParameterValues(name);
        if (values == null) {
            return null;
        }
        return Arrays.stream(values)
                .map(this::sanitize)
                .toArray(String[]::new);
    }

    @Override
    public Map<String, String[]> getParameterMap() {
        Map<String, String[]> originalMap = super.getParameterMap();
        Map<String, String[]> sanitizedMap = new LinkedHashMap<>();

        for (Map.Entry<String, String[]> entry : originalMap.entrySet()) {
            String[] sanitizedValues = Arrays.stream(entry.getValue())
                    .map(this::sanitize)
                    .toArray(String[]::new);
            sanitizedMap.put(entry.getKey(), sanitizedValues);
        }

        return Collections.unmodifiableMap(sanitizedMap);
    }

    // ==================== Header Sanitization ====================

    @Override
    public String getHeader(String name) {
        String value = super.getHeader(name);
        return sanitize(value);
    }

    @Override
    public Enumeration<String> getHeaders(String name) {
        Enumeration<String> headers = super.getHeaders(name);
        if (headers == null) {
            return null;
        }

        List<String> sanitizedHeaders = new ArrayList<>();
        while (headers.hasMoreElements()) {
            sanitizedHeaders.add(sanitize(headers.nextElement()));
        }
        return Collections.enumeration(sanitizedHeaders);
    }

    // ==================== Body Sanitization ====================

    @Override
    public ServletInputStream getInputStream() throws IOException {
        if (sanitizedBody == null) {
            return super.getInputStream();
        }

        ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(sanitizedBody);
        return new ServletInputStream() {
            @Override
            public boolean isFinished() {
                return byteArrayInputStream.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener readListener) {
                // Not needed for synchronous processing
            }

            @Override
            public int read() {
                return byteArrayInputStream.read();
            }
        };
    }

    @Override
    public BufferedReader getReader() throws IOException {
        if (sanitizedBody == null) {
            return super.getReader();
        }
        return new BufferedReader(
                new InputStreamReader(new ByteArrayInputStream(sanitizedBody), StandardCharsets.UTF_8));
    }

    // ==================== Sanitization Logic ====================

    /**
     * Strips dangerous XSS patterns from input.
     * Uses a multi-layered approach:
     * <ol>
     *   <li>Strip script tags and their content</li>
     *   <li>Strip event handlers (onclick, onerror, etc.)</li>
     *   <li>Strip javascript: / vbscript: / data: protocols</li>
     *   <li>Strip dangerous HTML tags (iframe, object, embed, etc.)</li>
     *   <li>Encode remaining value with OWASP Encoder for HTML context</li>
     * </ol>
     *
     * @param value the raw input string
     * @return sanitized string, or null if input was null
     */
    private String sanitize(String value) {
        if (value == null) {
            return null;
        }

        String sanitized = value;

        // 1. Remove null bytes
        sanitized = sanitized.replaceAll("\0", "");

        // 2. Strip <script>...</script> tags and content (case-insensitive, multiline)
        sanitized = sanitized.replaceAll("(?is)<script[^>]*>.*?</script>", "");

        // 3. Strip standalone <script> tags (unclosed)
        sanitized = sanitized.replaceAll("(?i)</?script[^>]*>", "");

        // 4. Strip event handlers: on*="..." or on*='...'
        sanitized = sanitized.replaceAll("(?i)\\bon\\w+\\s*=\\s*([\"'])(.*?)\\1", "");
        sanitized = sanitized.replaceAll("(?i)\\bon\\w+\\s*=\\s*[^\\s>]+", "");

        // 5. Strip javascript:, vbscript:, data: protocols
        sanitized = sanitized.replaceAll("(?i)javascript\\s*:", "");
        sanitized = sanitized.replaceAll("(?i)vbscript\\s*:", "");
        sanitized = sanitized.replaceAll("(?i)data\\s*:[^,]*,", "");

        // 6. Strip dangerous tags (iframe, object, embed, form, base, meta, link, svg, math)
        sanitized = sanitized.replaceAll(
                "(?i)</?\\s*(iframe|object|embed|form|base|meta|link|svg|math|applet)[^>]*>", "");

        // 7. Strip expression(...) CSS injection
        sanitized = sanitized.replaceAll("(?i)expression\\s*\\(", "");

        // 8. Strip eval(...) / Function(...) / setTimeout/setInterval with string arg
        sanitized = sanitized.replaceAll("(?i)(eval|Function|setTimeout|setInterval)\\s*\\(", "");

        // 9. Encode for HTML context using OWASP Encoder
        sanitized = Encode.forHtml(sanitized);

        return sanitized;
    }

    /**
     * Reads and sanitizes the request body for JSON content types.
     * Only processes application/json content; other types pass through unchanged.
     *
     * @param request the original request
     * @return sanitized body bytes, or null if body should not be modified
     */
    private byte[] sanitizeBody(HttpServletRequest request) {
        String contentType = request.getContentType();

        // Only sanitize JSON request bodies
        if (contentType == null || !contentType.toLowerCase().contains("application/json")) {
            return null;
        }

        try {
            // Read raw bytes from InputStream with explicit UTF-8 to avoid
            // ISO-8859-1 default decoding that corrupts multi-byte characters (e.g. Vietnamese)
            byte[] bodyBytes;
            try (InputStream inputStream = request.getInputStream()) {
                bodyBytes = inputStream.readAllBytes();
            }

            if (bodyBytes.length == 0) {
                return null;
            }

            String rawBody = new String(bodyBytes, StandardCharsets.UTF_8);

            // Sanitize string values inside JSON while preserving JSON structure
            String sanitizedBody = sanitizeJsonStrings(rawBody);
            return sanitizedBody.getBytes(StandardCharsets.UTF_8);

        } catch (IOException e) {
            // If we can't read the body, let it pass through unchanged
            return null;
        }
    }

    /**
     * Sanitizes string values within a JSON body.
     * Targets values inside double-quoted JSON strings while preserving JSON structure.
     * Strips XSS patterns (script tags, event handlers, dangerous protocols) from values.
     *
     * @param json the raw JSON string
     * @return JSON string with sanitized values
     */
    private String sanitizeJsonStrings(String json) {
        // Process JSON string values: match "key" : "value" patterns
        // and sanitize only the value part with strip-only rules (no HTML encoding,
        // because Jackson will handle serialization)
        StringBuilder result = new StringBuilder();
        boolean inString = false;
        boolean escaped = false;
        int i = 0;

        while (i < json.length()) {
            char c = json.charAt(i);

            if (escaped) {
                result.append(c);
                escaped = false;
                i++;
                continue;
            }

            if (c == '\\' && inString) {
                result.append(c);
                escaped = true;
                i++;
                continue;
            }

            if (c == '"') {
                if (!inString) {
                    // Start of string — find the end to extract and sanitize
                    int endIndex = findStringEnd(json, i + 1);
                    if (endIndex > i) {
                        String stringContent = json.substring(i + 1, endIndex);
                        String sanitizedContent = stripXssPatterns(stringContent);
                        result.append('"').append(sanitizedContent).append('"');
                        i = endIndex + 1;
                        continue;
                    }
                }
                inString = !inString;
            }

            result.append(c);
            i++;
        }

        return result.toString();
    }

    /**
     * Finds the closing quote of a JSON string, respecting escape sequences.
     *
     * @param json  the JSON string
     * @param start the position after the opening quote
     * @return position of the closing quote, or -1 if not found
     */
    private int findStringEnd(String json, int start) {
        boolean esc = false;
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (esc) {
                esc = false;
                continue;
            }
            if (c == '\\') {
                esc = true;
                continue;
            }
            if (c == '"') {
                return i;
            }
        }
        return -1;
    }

    /**
     * Strips dangerous XSS patterns from a string WITHOUT HTML-encoding.
     * Used for JSON body values where encoding would break the JSON structure.
     *
     * @param value the raw string value
     * @return string with XSS patterns removed
     */
    private String stripXssPatterns(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }

        String stripped = value;
        stripped = stripped.replaceAll("\0", "");
        stripped = stripped.replaceAll("(?is)<script[^>]*>.*?</script>", "");
        stripped = stripped.replaceAll("(?i)</?script[^>]*>", "");
        stripped = stripped.replaceAll("(?i)\\bon\\w+\\s*=\\s*([\"'])(.*?)\\1", "");
        stripped = stripped.replaceAll("(?i)\\bon\\w+\\s*=\\s*[^\\s>]+", "");
        stripped = stripped.replaceAll("(?i)javascript\\s*:", "");
        stripped = stripped.replaceAll("(?i)vbscript\\s*:", "");
        stripped = stripped.replaceAll(
                "(?i)</?\\s*(iframe|object|embed|form|base|meta|link|svg|math|applet)[^>]*>", "");
        stripped = stripped.replaceAll("(?i)expression\\s*\\(", "");
        stripped = stripped.replaceAll("(?i)(eval|Function|setTimeout|setInterval)\\s*\\(", "");

        return stripped;
    }
}
