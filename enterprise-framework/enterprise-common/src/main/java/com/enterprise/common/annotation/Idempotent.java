package com.enterprise.common.annotation;

import java.lang.annotation.*;

/**
 * Marks an operation as idempotent. The web module's aspect will
 * enforce idempotency based on the request token.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {
    /**
     * Key SpEL expression evaluated against the method arguments.
     * Default uses X-Request-Id header.
     */
    String key() default "";

    /**
     * Expiry in seconds. Default 60 seconds.
     */
    int expireSeconds() default 60;

    String message() default "Repeated request, please wait";
}
