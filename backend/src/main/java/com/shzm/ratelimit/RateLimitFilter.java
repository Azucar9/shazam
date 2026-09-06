package com.shzm.ratelimit;

import com.shzm.common.exception.RateLimitExceededException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

@Component
@Order(-50)
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiterService rateLimiterService;

    public RateLimitFilter(RateLimiterService rateLimiterService) {
        this.rateLimiterService = rateLimiterService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        String clientIp = extractClientIp(request);

        if (path.startsWith("/api/v1/recognitions") && "POST".equalsIgnoreCase(request.getMethod())) {
            // Limit: 15 recognition requests per minute per IP
            boolean allowed = rateLimiterService.tryConsume("recog:" + clientIp, 15, Duration.ofMinutes(1));
            if (!allowed) {
                response.setHeader("Retry-After", "60");
                throw new RateLimitExceededException("Too many recognition requests. Please wait a moment before trying again.");
            }
        } else if (path.equals("/api/v1/auth/login") && "POST".equalsIgnoreCase(request.getMethod())) {
            // Limit: 10 login requests per 10 minutes per IP
            boolean allowed = rateLimiterService.tryConsume("login:" + clientIp, 10, Duration.ofMinutes(10));
            if (!allowed) {
                response.setHeader("Retry-After", "600");
                throw new RateLimitExceededException("Too many login attempts. Please wait 10 minutes before retrying.");
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
