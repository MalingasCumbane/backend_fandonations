package com.donations.donations.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Filtro de Rate Limiting (Item 11) e Bot Protection (Item 12).
 * - Aplica limites por IP e categoria de rota (Auth, Doações/Reports, Uploads, Geral).
 * - Bloqueia scanners automatizados maliciosos e verifica armadilhas Honeypot.
 */
@Component
public class RateLimitAndBotFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L; // Janela de 1 minuto

    private static final int LIMIT_AUTH = 15;
    private static final int LIMIT_PUBLIC_MUTATION = 20;
    private static final int LIMIT_UPLOAD = 12;
    private static final int LIMIT_GENERAL = 180;

    private static final List<String> BLOCKED_BOT_SIGNATURES = List.of(
            "sqlmap", "nikto", "nmap", "masscan", "nuclei",
            "dirbuster", "gobuster", "acunetix", "nessus", "zgrab", "havij"
    );

    private static final class WindowBucket {
        volatile long windowStartMs;
        final AtomicInteger count = new AtomicInteger(0);

        WindowBucket(long now) {
            this.windowStartMs = now;
        }
    }

    private final Map<String, WindowBucket> buckets = new ConcurrentHashMap<>();
    private volatile long lastCleanupMs = System.currentTimeMillis();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path == null || !path.startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        // 1. Bot Protection (Item 12): Bloquear scanners de vulnerabilidades conhecidos e Honeypot
        String userAgent = request.getHeader("User-Agent");
        if (userAgent != null) {
            String uaLower = userAgent.toLowerCase();
            for (String sig : BLOCKED_BOT_SIGNATURES) {
                if (uaLower.contains(sig)) {
                    writeJsonError(response, HttpStatus.FORBIDDEN.value(), "Acesso bloqueado pela proteção anti-bot.");
                    return;
                }
            }
        }

        String honeypotHeader = request.getHeader("X-Honeypot");
        if (honeypotHeader != null && !honeypotHeader.isBlank()) {
            writeJsonError(response, HttpStatus.BAD_REQUEST.value(), "Requisição inválida detectada.");
            return;
        }

        // 2. Rate Limiting (Item 11): Determinar categoria e limite
        String method = request.getMethod();
        String category = resolveCategory(method, path);
        int maxRequests = resolveLimit(category);
        String clientIp = extractClientIp(request);

        long now = System.currentTimeMillis();
        cleanupStaleBucketsIfNeeded(now);

        String bucketKey = clientIp + ":" + category;
        WindowBucket bucket = buckets.computeIfAbsent(bucketKey, k -> new WindowBucket(now));

        int currentCount;
        long resetInSeconds;
        synchronized (bucket) {
            if (now - bucket.windowStartMs >= WINDOW_MS) {
                bucket.windowStartMs = now;
                bucket.count.set(0);
            }
            currentCount = bucket.count.incrementAndGet();
            long elapsedMs = now - bucket.windowStartMs;
            resetInSeconds = Math.max(1L, (WINDOW_MS - elapsedMs) / 1000L);
        }

        int remaining = Math.max(0, maxRequests - currentCount);
        response.setHeader("X-RateLimit-Limit", String.valueOf(maxRequests));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));
        response.setHeader("X-RateLimit-Reset", String.valueOf(resetInSeconds));

        if (currentCount > maxRequests) {
            response.setHeader("Retry-After", String.valueOf(resetInSeconds));
            writeJsonError(
                    response,
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    "Muitas requisições em pouco tempo. Por favor aguarde " + resetInSeconds + " segundos e tente novamente."
            );
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String resolveCategory(String method, String path) {
        if ("POST".equalsIgnoreCase(method)) {
            if (path.startsWith("/api/auth/login")
                    || path.startsWith("/api/auth/register")
                    || path.startsWith("/api/auth/forgot-password")
                    || path.startsWith("/api/auth/reset-password")
                    || path.startsWith("/api/auth/google")
                    || path.startsWith("/api/creators/me/phone/")
                    || path.startsWith("/api/payouts/me/send-otp")) {
                return "AUTH";
            }
            if (path.startsWith("/api/public/donations") || path.startsWith("/api/public/reports")) {
                return "PUBLIC_MUTATION";
            }
            if (path.startsWith("/api/creators/me/avatar") || path.startsWith("/api/verifications/me")) {
                return "UPLOAD";
            }
        }
        return "GENERAL";
    }

    private int resolveLimit(String category) {
        return switch (category) {
            case "AUTH" -> LIMIT_AUTH;
            case "PUBLIC_MUTATION" -> LIMIT_PUBLIC_MUTATION;
            case "UPLOAD" -> LIMIT_UPLOAD;
            default -> LIMIT_GENERAL;
        };
    }

    private String extractClientIp(HttpServletRequest request) {
        String cfIp = request.getHeader("CF-Connecting-IP");
        if (cfIp != null && !cfIp.isBlank()) {
            return cfIp.trim();
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            return (comma > 0 ? xff.substring(0, comma) : xff).trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }

    private void cleanupStaleBucketsIfNeeded(long now) {
        if (now - lastCleanupMs > WINDOW_MS * 2 && buckets.size() > 500) {
            lastCleanupMs = now;
            buckets.entrySet().removeIf(entry -> now - entry.getValue().windowStartMs >= WINDOW_MS * 2);
        }
    }

    private void writeJsonError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String json = "{\"message\":\"" + message.replace("\"", "\\\"") + "\"}";
        response.getWriter().write(json);
    }
}
