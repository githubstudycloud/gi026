package com.enterprise.common.constant;

/**
 * Application-wide constants.
 */
public final class AppConstants {

    private AppConstants() {}

    // Headers
    public static final String HEADER_AUTHORIZATION  = "Authorization";
    public static final String HEADER_TRACE_ID       = "X-Trace-Id";
    public static final String HEADER_REQUEST_ID     = "X-Request-Id";
    public static final String BEARER_PREFIX         = "Bearer ";

    // MDC keys
    public static final String MDC_TRACE_ID          = "traceId";
    public static final String MDC_USER_ID           = "userId";
    public static final String MDC_CLIENT_IP         = "clientIp";

    // Cache names
    public static final String CACHE_USER            = "user";
    public static final String CACHE_PERMISSION      = "permission";
    public static final String CACHE_DICT            = "dict";

    // Pagination
    public static final int DEFAULT_PAGE             = 1;
    public static final int DEFAULT_SIZE             = 20;
    public static final int MAX_SIZE                 = 500;

    // Date formats
    public static final String DATE_FORMAT           = "yyyy-MM-dd";
    public static final String DATETIME_FORMAT       = "yyyy-MM-dd HH:mm:ss";
    public static final String DATETIME_MS_FORMAT    = "yyyy-MM-dd HH:mm:ss.SSS";
}
