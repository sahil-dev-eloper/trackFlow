package com.trackflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.trackflow.event.StatusChangedEvent;
import com.trackflow.kafka.DeliveryHistoryConsumer;
import com.trackflow.kafka.OrderStatusConsumer;
import com.trackflow.model.DeliveryHistoryEntity;
import com.trackflow.model.DeliveryStatus;
import com.trackflow.model.OrderEntity;
import com.trackflow.repository.DeliveryHistoryRepository;
import com.trackflow.repository.OrderRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConsumersTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private DeliveryHistoryRepository deliveryHistoryRepository;

    private OrderStatusConsumer orderStatusConsumer;
    private DeliveryHistoryConsumer deliveryHistoryConsumer;

    @BeforeEach
    void setUp() {
        orderStatusConsumer = new OrderStatusConsumer(orderRepository);
        deliveryHistoryConsumer = new DeliveryHistoryConsumer(deliveryHistoryRepository);
    }

    @Test
    void orderStatusConsumerAdvancesWhenNewStatusIsHigher() {
        UUID orderId = UUID.randomUUID();
        Instant created = Instant.parse("2026-01-01T10:00:00Z");
        Instant updated = Instant.parse("2026-01-01T10:05:00Z");
        OrderEntity order = new OrderEntity(
                orderId, "Rohan Verma", "Laptop Stand", "Mumbai, MH", DeliveryStatus.PLACED, created, created);

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        StatusChangedEvent event = new StatusChangedEvent(
                UUID.randomUUID(), orderId, DeliveryStatus.PLACED, DeliveryStatus.PACKED, "Packed", updated);

        orderStatusConsumer.onStatusChanged(event);

        assertEquals(DeliveryStatus.PACKED, order.getCurrentStatus());
        assertEquals(updated, order.getUpdatedAt());
        verify(orderRepository).save(order);
    }

    @Test
    void orderStatusConsumerIgnoresStaleOrReplayedOlderStatus() {
        UUID orderId = UUID.randomUUID();
        Instant created = Instant.parse("2026-01-01T10:00:00Z");
        OrderEntity order = new OrderEntity(
                orderId, "Rohan Verma", "Laptop Stand", "Mumbai, MH", DeliveryStatus.OUT_FOR_DELIVERY, created, created);

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        StatusChangedEvent staleEvent = new StatusChangedEvent(
                UUID.randomUUID(), orderId, DeliveryStatus.PLACED, DeliveryStatus.PACKED, "Old replay", Instant.now());

        orderStatusConsumer.onStatusChanged(staleEvent);

        assertEquals(DeliveryStatus.OUT_FOR_DELIVERY, order.getCurrentStatus());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void deliveryHistoryConsumerSavesNewEvent() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        Instant changedAt = Instant.now();
        StatusChangedEvent event = new StatusChangedEvent(
                eventId, orderId, DeliveryStatus.PLACED, DeliveryStatus.PACKED, "Hub A", changedAt);

        when(deliveryHistoryRepository.existsByEventId(eventId)).thenReturn(false);

        deliveryHistoryConsumer.onStatusChanged(event);

        ArgumentCaptor<DeliveryHistoryEntity> captor = ArgumentCaptor.forClass(DeliveryHistoryEntity.class);
        verify(deliveryHistoryRepository).save(captor.capture());

        DeliveryHistoryEntity saved = captor.getValue();
        assertEquals(eventId, saved.getEventId());
        assertEquals(orderId, saved.getOrderId());
        assertEquals(DeliveryStatus.PLACED, saved.getPreviousStatus());
        assertEquals(DeliveryStatus.PACKED, saved.getNewStatus());
        assertEquals("Hub A", saved.getLocationNote());
        assertEquals(changedAt, saved.getChangedAt());
    }

    @Test
    void deliveryHistoryConsumerSkipsDuplicateEventId() {
        UUID eventId = UUID.randomUUID();
        StatusChangedEvent duplicate = new StatusChangedEvent(
                eventId, UUID.randomUUID(), DeliveryStatus.PLACED, DeliveryStatus.PACKED, "Hub A", Instant.now());

        when(deliveryHistoryRepository.existsByEventId(eventId)).thenReturn(true);

        deliveryHistoryConsumer.onStatusChanged(duplicate);

        verify(deliveryHistoryRepository, never()).save(any());
    }
}
