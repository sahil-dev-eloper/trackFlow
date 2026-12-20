package com.trackflow.event;

import com.trackflow.model.DeliveryStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Immutable Kafka event published to {@code delivery.events} whenever an order status changes.
 */
public record StatusChangedEvent(
        UUID eventId,
        UUID orderId,
        DeliveryStatus previousStatus,
        DeliveryStatus newStatus,
        String locationNote,
        Instant changedAt
) {}
