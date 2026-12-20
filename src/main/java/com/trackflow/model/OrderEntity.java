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
 * JPA entity mapped to the {@code orders} table storing the current order state.
 */
@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    private UUID id;

    @Column(name = "customer_name", nullable = false, length = 100)
    private String customerName;

    @Column(name = "item_name", nullable = false, length = 150)
    private String itemName;

    @Column(name = "destination", nullable = false, length = 200)
    private String destination;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_status", nullable = false, length = 30)
    private DeliveryStatus currentStatus;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected OrderEntity() {
        // Required by JPA
    }

    public OrderEntity(
            UUID id,
            String customerName,
            String itemName,
            String destination,
            DeliveryStatus currentStatus,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.customerName = customerName;
        this.itemName = itemName;
        this.destination = destination;
        this.currentStatus = currentStatus;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getItemName() {
        return itemName;
    }

    public String getDestination() {
        return destination;
    }

    public DeliveryStatus getCurrentStatus() {
        return currentStatus;
    }

    public void setCurrentStatus(DeliveryStatus currentStatus) {
        this.currentStatus = currentStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
