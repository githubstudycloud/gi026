package com.enterprise.web.filter;

import com.enterprise.common.constant.AppConstants;
import com.enterprise.common.utils.IdUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.lang.NonNull;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Injects trace/request IDs into MDC for structured logging and propagates them in response headers.
 */
@Slf4j
public class TraceIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain chain) throws ServletException, IOException {

        String traceId = request.getHeader(AppConstants.HEADER_TRACE_ID);
        if (!StringUtils.hasText(traceId)) {
            traceId = IdUtils.traceId();
        }

        MDC.put(AppConstants.MDC_TRACE_ID, traceId);
        MDC.put(AppConstants.MDC_CLIENT_IP, getClientIp(request));
        response.setHeader(AppConstants.HEADER_TRACE_ID, traceId);

        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(AppConstants.MDC_TRACE_ID);
            MDC.remove(AppConstants.MDC_CLIENT_IP);
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return ip.split(",")[0].trim();
        }
        ip = request.getHeader("X-Real-IP");
        return StringUtils.hasText(ip) ? ip : request.getRemoteAddr();
    }
}
