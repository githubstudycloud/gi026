package com.enterprise.relay.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Relay Server 启动类。
 *
 * <p>部署位置：集群中唯一可访问外网/第三方服务的机器。</p>
 */
@SpringBootApplication
public class RelayServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(RelayServerApplication.class, args);
    }
}
