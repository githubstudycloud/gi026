package com.enterprise.message.producer;

import com.enterprise.common.utils.IdUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Generic event publisher. Wraps KafkaTemplate with structured logging and error handling.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    /**
     * Publish an event asynchronously.
     * @param topic  Kafka topic
     * @param key    Partition key (e.g. entity ID as string)
     * @param event  Event payload (will be JSON-serialized)
     */
    public CompletableFuture<SendResult<String, Object>> publish(String topic, String key, Object event) {
        log.debug("Publishing event to topic={} key={} type={}", topic, key, event.getClass().getSimpleName());
        return kafkaTemplate.send(topic, key, event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish event to topic={} key={}: {}", topic, key, ex.getMessage(), ex);
                    } else {
                        log.debug("Event published topic={} partition={} offset={}",
                                topic,
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }

    /**
     * Publish with auto-generated key.
     */
    public CompletableFuture<SendResult<String, Object>> publish(String topic, Object event) {
        return publish(topic, IdUtils.uuid(), event);
    }

    /**
     * Fire-and-forget (logs errors but doesn't propagate them).
     */
    public void publishAsync(String topic, String key, Object event) {
        publish(topic, key, event)
                .exceptionally(ex -> {
                    log.error("Async publish failed, topic={} key={}", topic, key, ex);
                    return null;
                });
    }
}
