package com.enterprise.relay.demo;

import com.enterprise.relay.client.RelayHttp;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 示例：内网应用通过 RelayHttp 透明调用第三方服务。
 *
 * <p>无论 demo 服务部署在哪台内网机器，它都只会访问 relay-server，
 * 由 relay-server 代为出网调用真正的第三方服务。</p>
 */
@SpringBootApplication
@RestController
public class RelayDemoApplication {

    private final RelayHttp relayHttp;

    public RelayDemoApplication(RelayHttp relayHttp) {
        this.relayHttp = relayHttp;
    }

    public static void main(String[] args) {
        SpringApplication.run(RelayDemoApplication.class, args);
    }

    /** 调用 httpbin 的 GET 接口，验证端到端链路。 */
    @GetMapping("/demo/httpbin")
    public String httpbin(@RequestParam(defaultValue = "hello") String name) {
        return relayHttp.get("httpbin", "/get",
                java.util.Map.of("name", name),
                java.util.Map.of("Accept", "application/json"));
    }

    /** 调用 OpenAI 兼容接口示例（依赖 server 端 OPENAI_API_KEY 已注入）。 */
    @GetMapping("/demo/openai-models")
    public String openaiModels() {
        return relayHttp.get("openai", "/v1/models");
    }
}
