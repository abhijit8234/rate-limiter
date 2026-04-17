package com.example.ratelimiter.filter;

import com.example.ratelimiter.service.SlidingWindowLogRateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(1) // Ensure this filter runs early in the chain
public class RateLimitingFilter extends OncePerRequestFilter {

    private final SlidingWindowLogRateLimiter rateLimiter;

    public RateLimitingFilter(SlidingWindowLogRateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        
        // Use client IP as the identifier. In production, this might need logic to extract
        // true IP from X-Forwarded-For headers if behind a load balancer or proxy.
        // For testing, remote address is sufficient, or we can use a hardcoded value if testing locally.
        String clientId = request.getRemoteAddr();

        // Alternatively, use an API key header such as API-Key
        // String clientId = request.getHeader("API-Key");
        // if (clientId == null) clientId = "anonymous";

        if (rateLimiter.isAllowed(clientId)) {
            filterChain.doFilter(request, response);
        } else {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.getWriter().write("Too Many Requests");
        }
    }
}
