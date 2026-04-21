package com.enterprise.sample;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enterprise Framework Sample Application.
 *
 * Demonstrates: JWT auth, RBAC, CRUD, cache, messaging, metrics.
 */
@SpringBootApplication(scanBasePackages = "com.enterprise")
@EnableAsync
@EnableScheduling
public class SampleApplication {

    public static void main(String[] args) {
        SpringApplication.run(SampleApplication.class, args);
    }
}
