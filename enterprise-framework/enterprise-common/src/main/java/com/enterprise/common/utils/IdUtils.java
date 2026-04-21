package com.enterprise.common.utils;

import lombok.experimental.UtilityClass;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * ID generation utilities. For production use Snowflake or ULIDgenerator.
 */
@UtilityClass
public class IdUtils {

    /**
     * Generate a random UUID without dashes.
     */
    public static String uuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * Simple snowflake-like ID (for demo; use distributed snowflake in production).
     */
    public static String traceId() {
        return Long.toHexString(System.currentTimeMillis())
                + Long.toHexString(ThreadLocalRandom.current().nextLong());
    }
}
