package com.enterprise.common.annotation;

import java.lang.annotation.*;
import java.util.concurrent.TimeUnit;

/**
 * Rate limiting annotation. Applied at method level.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {
    /**
     * Max permitted requests in the time window.
     */
    int count() default 100;

    /**
     * Time window duration.
     */
    int period() default 1;

    /**
     * Time window unit.
     */
    TimeUnit timeUnit() default TimeUnit.MINUTES;

    /**
     * Rate limit key SpEL. Default uses client IP.
     */
    String key() default "#clientIp";

    String message() default "Rate limit exceeded, please try again later";
}
