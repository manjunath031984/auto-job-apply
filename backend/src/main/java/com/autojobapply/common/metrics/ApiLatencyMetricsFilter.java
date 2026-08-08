package com.autojobapply.common.metrics;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class ApiLatencyMetricsFilter extends OncePerRequestFilter {

    private final AppMetrics appMetrics;

    public ApiLatencyMetricsFilter(AppMetrics appMetrics) {
        this.appMetrics = appMetrics;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        long start = System.currentTimeMillis();
        try {
            filterChain.doFilter(request, response);
        } finally {
            if (request.getRequestURI() != null && request.getRequestURI().startsWith("/api/")) {
                appMetrics.recordApiMillis(System.currentTimeMillis() - start);
            }
        }
    }
}
