package com.trackflow.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Kafka topic configuration.
 *
 * <p>Uses 2 partitions so multiple consumers can process orders concurrently while
 * guaranteeing strict ordering per {@code orderId} (since all events for an order
 * use {@code orderId.toString()} as the Kafka message key).
 */
@Configuration
public class KafkaConfig {

    /**
     * Auto-creates {@code delivery.events} on local Docker startup.
     * Set {@code APP_KAFKA_AUTO_CREATE_TOPIC=false} on managed Kafka brokers
     * (such as ntail) where topics are created via the dashboard.
     */
    @Bean
    @ConditionalOnProperty(
            name = "app.kafka.auto-create-topic",
            havingValue = "true",
            matchIfMissing = true)
    public NewTopic deliveryEventsTopic(
            @Value("${app.kafka.topic:delivery.events}") String topicName) {
        return TopicBuilder.name(topicName)
                .partitions(2)
                .replicas(1)
                .build();
    }
}
