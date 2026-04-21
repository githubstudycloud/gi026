# 部署运维指南

## Docker 部署

### Dockerfile

```dockerfile
# enterprise-framework/enterprise-sample/Dockerfile
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

# 使用非 root 用户
RUN addgroup -S enterprise && adduser -S enterprise -G enterprise
USER enterprise

COPY --chown=enterprise:enterprise target/enterprise-sample-*.jar app.jar

# JVM 调优参数
ENV JAVA_OPTS="\
  -server \
  -Xms512m \
  -Xmx1024m \
  -XX:+UseG1GC \
  -XX:MaxGCPauseMillis=200 \
  -XX:+HeapDumpOnOutOfMemoryError \
  -XX:HeapDumpPath=/tmp/heap-dump.hprof \
  -Djava.security.egd=file:/dev/./urandom \
  --enable-preview"

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]

HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1
```

### Docker Compose（开发环境）

```yaml
# docker-compose.yml
version: '3.9'

services:
  app:
    build: ./enterprise-framework/enterprise-sample
    ports:
      - "8080:8080"
    environment:
      SPRING_PROFILES_ACTIVE: docker
      JWT_SECRET: ${JWT_SECRET}
      SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/enterprise?useSSL=false&serverTimezone=UTC
      SPRING_DATASOURCE_USERNAME: enterprise
      SPRING_DATASOURCE_PASSWORD: ${DB_PASSWORD}
      SPRING_DATA_REDIS_HOST: redis
      SPRING_KAFKA_BOOTSTRAP_SERVERS: kafka:9092
    depends_on:
      mysql:
        condition: service_healthy
      redis:
        condition: service_healthy
    restart: unless-stopped

  mysql:
    image: mysql:8.0
    environment:
      MYSQL_ROOT_PASSWORD: ${DB_ROOT_PASSWORD}
      MYSQL_DATABASE: enterprise
      MYSQL_USER: enterprise
      MYSQL_PASSWORD: ${DB_PASSWORD}
    volumes:
      - mysql_data:/var/lib/mysql
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
      interval: 10s
      timeout: 5s
      retries: 5

  redis:
    image: redis:7-alpine
    command: redis-server --requirepass ${REDIS_PASSWORD} --maxmemory 256mb --maxmemory-policy allkeys-lru
    volumes:
      - redis_data:/data
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 10s
      timeout: 5s

  kafka:
    image: confluentinc/cp-kafka:7.6.0
    environment:
      KAFKA_BROKER_ID: 1
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:9092
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: 'true'
    depends_on:
      - zookeeper

  zookeeper:
    image: confluentinc/cp-zookeeper:7.6.0
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181

  prometheus:
    image: prom/prometheus:latest
    volumes:
      - ./deploy/prometheus.yml:/etc/prometheus/prometheus.yml
    ports:
      - "9090:9090"

  grafana:
    image: grafana/grafana:latest
    ports:
      - "3000:3000"
    volumes:
      - grafana_data:/var/lib/grafana

volumes:
  mysql_data:
  redis_data:
  grafana_data:
```

## Kubernetes 部署

### Deployment

```yaml
# deploy/k8s/deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: enterprise-sample
  namespace: production
  labels:
    app: enterprise-sample
spec:
  replicas: 3
  selector:
    matchLabels:
      app: enterprise-sample
  strategy:
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0
  template:
    metadata:
      labels:
        app: enterprise-sample
      annotations:
        prometheus.io/scrape: "true"
        prometheus.io/path: "/actuator/prometheus"
        prometheus.io/port: "8080"
    spec:
      containers:
        - name: app
          image: registry.example.com/enterprise-sample:1.0.0
          ports:
            - containerPort: 8080
          env:
            - name: JWT_SECRET
              valueFrom:
                secretKeyRef:
                  name: enterprise-secrets
                  key: jwt-secret
            - name: SPRING_DATASOURCE_PASSWORD
              valueFrom:
                secretKeyRef:
                  name: enterprise-secrets
                  key: db-password
          resources:
            requests:
              cpu: "250m"
              memory: "512Mi"
            limits:
              cpu: "1000m"
              memory: "1Gi"
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8080
            initialDelaySeconds: 60
            periodSeconds: 30
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
            initialDelaySeconds: 30
            periodSeconds: 10
```

## Prometheus 配置

```yaml
# deploy/prometheus.yml
global:
  scrape_interval: 15s

scrape_configs:
  - job_name: 'enterprise-sample'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['app:8080']
```

## 日志收集（ELK/Loki）

### Logback 结构化日志配置

```xml
<!-- logback-spring.xml -->
<configuration>
  <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
    <encoder class="net.logstash.logback.encoder.LogstashEncoder">
      <customFields>{"application":"enterprise-sample"}</customFields>
    </encoder>
  </appender>

  <root level="INFO">
    <appender-ref ref="STDOUT"/>
  </root>
</configuration>
```

输出 JSON 日志格式，便于 ELK/Loki 索引：
```json
{
  "@timestamp": "2026-04-21T10:00:00.123Z",
  "level": "INFO",
  "logger": "c.e.sample.UserService",
  "message": "User created: id=1",
  "traceId": "a1b2c3d4",
  "userId": "1",
  "application": "enterprise-sample"
}
```

## 健康检查

| 端点 | 用途 |
|------|------|
| `/actuator/health` | 综合健康状态（含 DB、Redis 探针）|
| `/actuator/health/liveness` | K8s liveness probe |
| `/actuator/health/readiness` | K8s readiness probe |
| `/actuator/metrics` | Micrometer 指标 |
| `/actuator/prometheus` | Prometheus 格式指标 |

## 性能调优建议

### JVM

```bash
# G1GC（推荐）
-XX:+UseG1GC -XX:MaxGCPauseMillis=200

# 虚拟线程（Java 21+，IO 密集型服务推荐）
spring.threads.virtual.enabled=true

# GC 日志（生产环境开启）
-Xlog:gc*:file=/var/log/gc.log:time,uptime:filecount=5,filesize=20m
```

### 数据库连接池

```yaml
spring:
  datasource:
    hikari:
      minimum-idle: 5
      maximum-pool-size: 20          # CPU核数 * 2 + 有效磁盘数
      connection-timeout: 30000      # 30秒获取连接超时
      idle-timeout: 600000           # 10分钟空闲连接回收
      max-lifetime: 1800000          # 30分钟连接最大存活
```

### Redis

```yaml
spring:
  data:
    redis:
      lettuce:
        pool:
          max-active: 16             # 最大连接数
          max-idle: 8                # 最大空闲连接
          min-idle: 2                # 最小空闲连接
```
