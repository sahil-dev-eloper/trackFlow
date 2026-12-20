package com.trackflow.kafka;

import com.trackflow.event.StatusChangedEvent;
import com.trackflow.model.DeliveryHistoryEntity;
import com.trackflow.repository.DeliveryHistoryRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumer group #2 ({@code delivery-history-group}): independently records every
 * status transition in {@code delivery_history}, deduplicating replays by {@code eventId}.
 */
@Component
public class DeliveryHistoryConsumer {

    private static final Logger log = LoggerFactory.getLogger(DeliveryHistoryConsumer.class);

    private final DeliveryHistoryRepository deliveryHistoryRepository;

    public DeliveryHistoryConsumer(DeliveryHistoryRepository deliveryHistoryRepository) {
        this.deliveryHistoryRepository = deliveryHistoryRepository;
    }

    @KafkaListener(
            topics = "${app.kafka.topic:delivery.events}",
            groupId = "delivery-history-group")
    public void onStatusChanged(StatusChangedEvent event) {
        if (deliveryHistoryRepository.existsByEventId(event.eventId())) {
            log.debug("Skipping duplicate delivery history event {}", event.eventId());
            return;
        }

        DeliveryHistoryEntity entry = new DeliveryHistoryEntity(
                UUID.randomUUID(),
                event.eventId(),
                event.orderId(),
                event.previousStatus(),
                event.newStatus(),
                event.locationNote(),
                event.changedAt());

        try {
            deliveryHistoryRepository.save(entry);
            log.info("Recorded delivery history {} -> {} for order {}",
                    event.previousStatus(), event.newStatus(), event.orderId());
        } catch (DataIntegrityViolationException ex) {
            // Protects against concurrent redelivery racing past existsByEventId
            log.debug("Duplicate delivery history event {} ignored by unique constraint", event.eventId());
        }
    }
}
