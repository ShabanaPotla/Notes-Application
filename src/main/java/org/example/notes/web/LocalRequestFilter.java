package org.example.notes.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Local request guard: security hardening, no REQ (D-7). Traced to CON-001 (local-only use) and the project security
 * rules, not to REQ-033 (A-005).
 *
 * <p>First filter in the chain. Sets {@code Content-Security-Policy}, {@code X-Content-Type-Options: nosniff} on every
 * response and {@code Cache-Control: no-store} on {@code /api/} responses. Rejects with a 400 {@link ApiError} the
 * requests whose Host is not an allowed local host on the real local port, or, for unsafe methods, whose Origin is not
 * the local origin (DNS rebinding and cross-site writes, R-10).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class LocalRequestFilter extends OncePerRequestFilter {

    static final String REJECTION_MESSAGE = "Request rejected: unexpected Host or Origin header";
    static final String CSP = "default-src 'self'; frame-ancestors 'none'";

    private final Set<String> allowedHosts;
    private final ObjectMapper objectMapper;

    public LocalRequestFilter(@Value("${notes.allowed-hosts:127.0.0.1,localhost}") List<String> allowedHosts,
                              ObjectMapper objectMapper) {
        this.allowedHosts = allowedHosts.stream()
                .map(h -> h.trim().toLowerCase(Locale.ROOT))
                .filter(h -> !h.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("Content-Security-Policy", CSP);
        response.setHeader("X-Content-Type-Options", "nosniff");
        if (request.getRequestURI().startsWith("/api/")) {
            response.setHeader("Cache-Control", "no-store");
        }
        if (!isAllowed(request)) {
            reject(response);
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isAllowed(HttpServletRequest request) {
        int localPort = request.getLocalPort();
        if (!hostMatches(request.getHeader("Host"), localPort)) {
            return false;
        }
        if (isSafeMethod(request.getMethod())) {
            return true;
        }
        Enumeration<String> origins = request.getHeaders("Origin");
        if (origins == null || !origins.hasMoreElements()) {
            return true;
        }
        String origin = origins.nextElement();
        if (origins.hasMoreElements()) {
            return false;
        }
        return originMatches(origin, localPort);
    }

    private static boolean isSafeMethod(String method) {
        return HttpMethod.GET.name().equals(method) || HttpMethod.HEAD.name().equals(method)
                || HttpMethod.OPTIONS.name().equals(method);
    }

    private boolean originMatches(String origin, int localPort) {
        if (origin == null || origin.isBlank()) {
            return false;
        }
        try {
            URI uri = new URI(origin);
            if (!"http".equalsIgnoreCase(uri.getScheme()) || uri.getRawPath() == null
                    || !(uri.getRawPath().isEmpty() || "/".equals(uri.getRawPath()))
                    || uri.getRawQuery() != null || uri.getRawUserInfo() != null) {
                return false;
            }
            String authority = uri.getRawAuthority();
            return authority != null && hostMatches(authority, localPort);
        } catch (URISyntaxException e) {
            return false;
        }
    }

    /** Checks an authority ("host", "host:port", "[ipv6]:port") against the allow-list and the real local port. */
    private boolean hostMatches(String authority, int localPort) {
        if (authority == null || authority.isBlank()) {
            return false;
        }
        String host;
        String portText = null;
        if (authority.startsWith("[")) {
            int close = authority.indexOf(']');
            if (close < 0) {
                return false;
            }
            host = authority.substring(0, close + 1);
            String rest = authority.substring(close + 1);
            if (!rest.isEmpty()) {
                if (!rest.startsWith(":")) {
                    return false;
                }
                portText = rest.substring(1);
            }
        } else {
            int colon = authority.indexOf(':');
            if (colon >= 0) {
                if (authority.indexOf(':', colon + 1) >= 0) {
                    return false;
                }
                host = authority.substring(0, colon);
                portText = authority.substring(colon + 1);
            } else {
                host = authority;
            }
        }
        int port = 80;
        if (portText != null) {
            if (portText.isEmpty() || portText.length() > 5 || !portText.chars().allMatch(c -> c >= '0' && c <= '9')) {
                return false;
            }
            port = Integer.parseInt(portText);
        }
        return port == localPort && allowedHosts.contains(host.toLowerCase(Locale.ROOT));
    }

    private void reject(HttpServletResponse response) throws IOException {
        ApiError body = new ApiError(HttpServletResponse.SC_BAD_REQUEST, "Bad Request", REJECTION_MESSAGE, List.of());
        byte[] json = objectMapper.writeValueAsBytes(body);
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentLength(json.length);
        response.getOutputStream().write(json);
    }
}
