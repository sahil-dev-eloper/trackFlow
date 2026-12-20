package com.trackflow.dto;

import com.trackflow.model.DeliveryHistoryEntity;
import com.trackflow.model.DeliveryStatus;
import java.time.Instant;
import java.util.UUID;

public record TimelineEntryResponse(
        UUID id,
        UUID eventId,
        DeliveryStatus previousStatus,
        DeliveryStatus newStatus,
        String locationNote,
        Instant changedAt
) {
    public static TimelineEntryResponse from(DeliveryHistoryEntity entity) {
        return new TimelineEntryResponse(
                entity.getId(),
                entity.getEventId(),
                entity.getPreviousStatus(),
                entity.getNewStatus(),
                entity.getLocationNote(),
                entity.getChangedAt()
        );
    }
}
