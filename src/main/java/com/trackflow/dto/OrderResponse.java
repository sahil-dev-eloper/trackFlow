package com.trackflow.dto;

import com.trackflow.model.DeliveryStatus;
import com.trackflow.model.OrderEntity;
import java.time.Instant;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String customerName,
        String itemName,
        String destination,
        DeliveryStatus currentStatus,
        Instant createdAt,
        Instant updatedAt
) {
    public static OrderResponse from(OrderEntity entity) {
        return new OrderResponse(
                entity.getId(),
                entity.getCustomerName(),
                entity.getItemName(),
                entity.getDestination(),
                entity.getCurrentStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
