package com.trackflow.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Append-only audit trail entry mapped to the {@code delivery_history} table.
 */
@Entity
@Table(name = "delivery_history")
public class DeliveryHistoryEntity {

    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private DeliveryStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 30)
    private DeliveryStatus newStatus;

    @Column(name = "location_note", length = 200)
    private String locationNote;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected DeliveryHistoryEntity() {
        // Required by JPA
    }

    public DeliveryHistoryEntity(
            UUID id,
            UUID eventId,
            UUID orderId,
            DeliveryStatus previousStatus,
            DeliveryStatus newStatus,
            String locationNote,
            Instant changedAt) {
        this.id = id;
        this.eventId = eventId;
        this.orderId = orderId;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.locationNote = locationNote;
        this.changedAt = changedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public DeliveryStatus getPreviousStatus() {
        return previousStatus;
    }

    public DeliveryStatus getNewStatus() {
        return newStatus;
    }

    public String getLocationNote() {
        return locationNote;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
