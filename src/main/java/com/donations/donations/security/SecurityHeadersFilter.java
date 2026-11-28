package com.donations.donations.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filtro de Security Headers (Item 18) e Forçar HTTPS (Item 19).
 */
@Component
public class SecurityHeadersFilter extends OncePerRequestFilter {

    @Value("${app.security.require-https:false}")
    private boolean requireHttps;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        // 1. Forçar HTTPS em produção quando ativado (Item 19)
        boolean isHttps = request.isSecure()
                || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto"))
                || "https".equalsIgnoreCase(request.getHeader("Front-End-Https"));

        String host = request.getServerName();
        boolean isLocalhost = "localhost".equalsIgnoreCase(host)
                || "127.0.0.1".equals(host)
                || host.startsWith("192.168.")
                || host.startsWith("10.");

        if (requireHttps && !isHttps && !isLocalhost) {
            if ("GET".equalsIgnoreCase(request.getMethod()) || "HEAD".equalsIgnoreCase(request.getMethod())) {
                String query = request.getQueryString();
                String httpsUrl = "https://" + request.getServerName() + request.getRequestURI()
                        + (query != null ? "?" + query : "");
                response.setStatus(HttpStatus.MOVED_PERMANENTLY.value());
                response.setHeader("Location", httpsUrl);
                return;
            } else {
                response.setStatus(HttpStatus.FORBIDDEN.value());
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"message\":\"Conexão segura HTTPS é obrigatória.\"}");
                return;
            }
        }

        // 2. Security Headers (Item 18)
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("X-XSS-Protection", "0");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=(), usb=()");
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin-allow-popups");
        response.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains; preload");
        response.setHeader(
                "Content-Security-Policy",
                "default-src 'self'; script-src 'self' https://accounts.google.com; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; img-src 'self' data: blob: https:; font-src 'self' https://fonts.gstatic.com data:; connect-src 'self' ws: wss: https://accounts.google.com; frame-ancestors 'none'; base-uri 'self'; form-action 'self'"
        );

        // 3. Evitar cache de respostas privadas/sensíveis (Item 15 e Item 18)
        String path = request.getRequestURI();
        if (path != null && (path.startsWith("/api/auth")
                || path.startsWith("/api/admin")
                || path.startsWith("/api/creators")
                || path.startsWith("/api/payouts")
                || path.startsWith("/api/wallet")
                || path.startsWith("/api/verifications")
                || path.startsWith("/api/donations/me")
                || path.startsWith("/api/stats/me"))) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
            response.setHeader("Pragma", "no-cache");
        }

        filterChain.doFilter(request, response);
    }
}
