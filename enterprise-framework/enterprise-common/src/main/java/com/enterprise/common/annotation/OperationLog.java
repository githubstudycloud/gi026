package com.enterprise.common.annotation;

import java.lang.annotation.*;

/**
 * Marks a method or class for operation log recording.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperationLog {
    String module() default "";
    String action() default "";
    String description() default "";
    boolean recordParams() default true;
    boolean recordResult() default false;
}
