package com.trackflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.trackflow.dto.CreateOrderRequest;
import com.trackflow.dto.OrderResponse;
import com.trackflow.dto.UpdateStatusRequest;
import com.trackflow.event.StatusChangedEvent;
import com.trackflow.model.DeliveryStatus;
import com.trackflow.model.OrderEntity;
import com.trackflow.repository.DeliveryHistoryRepository;
import com.trackflow.repository.OrderRepository;
import com.trackflow.service.InvalidTransitionException;
import com.trackflow.service.OrderNotFoundException;
import com.trackflow.service.OrderService;
import com.trackflow.service.OrderService.StatusQueuedResult;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final String TOPIC = "delivery.events";

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private DeliveryHistoryRepository deliveryHistoryRepository;

    @Mock
    private KafkaTemplate<String, StatusChangedEvent> kafkaTemplate;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, deliveryHistoryRepository, kafkaTemplate, TOPIC);
    }

    @Test
    void createOrderSavesPlacedAndPublishesKeyedEvent() {
        when(orderRepository.save(any(OrderEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(kafkaTemplate.send(anyString(), anyString(), any(StatusChangedEvent.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        OrderResponse response = orderService.createOrder(
                new CreateOrderRequest("Aarav Sharma", "Mechanical Keyboard", "Bengaluru, KA"));

        assertNotNull(response.id());
        assertEquals(DeliveryStatus.PLACED, response.currentStatus());

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<StatusChangedEvent> eventCaptor = ArgumentCaptor.forClass(StatusChangedEvent.class);
        verify(kafkaTemplate).send(eq(TOPIC), keyCaptor.capture(), eventCaptor.capture());

        assertEquals(response.id().toString(), keyCaptor.getValue());
        StatusChangedEvent event = eventCaptor.getValue();
        assertNull(event.previousStatus());
        assertEquals(DeliveryStatus.PLACED, event.newStatus());
        assertEquals(response.id(), event.orderId());
    }

    @Test
    void validTransitionPublishesToKafkaWithOrderIdKey() {
        UUID orderId = UUID.randomUUID();
        OrderEntity existing = sampleOrder(orderId, DeliveryStatus.PLACED);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(existing));
        when(kafkaTemplate.send(anyString(), anyString(), any(StatusChangedEvent.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        StatusQueuedResult result = orderService.requestStatusUpdate(
                orderId, new UpdateStatusRequest(DeliveryStatus.PACKED, "Sorted at Delhi Hub"));

        assertEquals(orderId, result.orderId());
        assertEquals(DeliveryStatus.PACKED, result.requestedStatus());
        assertEquals("Status event queued", result.message());

        ArgumentCaptor<StatusChangedEvent> eventCaptor = ArgumentCaptor.forClass(StatusChangedEvent.class);
        verify(kafkaTemplate).send(eq(TOPIC), eq(orderId.toString()), eventCaptor.capture());
        assertEquals(DeliveryStatus.PLACED, eventCaptor.getValue().previousStatus());
        assertEquals(DeliveryStatus.PACKED, eventCaptor.getValue().newStatus());
        assertEquals("Sorted at Delhi Hub", eventCaptor.getValue().locationNote());
    }

    @Test
    void invalidTransitionThrowsConflictAndDoesNotPublishToKafka() {
        UUID orderId = UUID.randomUUID();
        OrderEntity existing = sampleOrder(orderId, DeliveryStatus.PLACED);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(existing));

        assertThrows(
                InvalidTransitionException.class,
                () -> orderService.requestStatusUpdate(
                        orderId, new UpdateStatusRequest(DeliveryStatus.DELIVERED, "Skip steps")));

        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void missingOrderThrowsNotFoundException() {
        UUID missingId = UUID.randomUUID();
        when(orderRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> orderService.getOrder(missingId));
        assertThrows(
                OrderNotFoundException.class,
                () -> orderService.requestStatusUpdate(
                        missingId, new UpdateStatusRequest(DeliveryStatus.PACKED, null)));
        verifyNoInteractions(kafkaTemplate);
    }

    private OrderEntity sampleOrder(UUID orderId, DeliveryStatus status) {
        Instant now = Instant.now();
        return new OrderEntity(orderId, "Priya Nair", "USB-C Dock", "Pune, MH", status, now, now);
    }
}
