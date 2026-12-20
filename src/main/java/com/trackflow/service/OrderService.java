package com.trackflow.service;

import com.trackflow.dto.CreateOrderRequest;
import com.trackflow.dto.OrderResponse;
import com.trackflow.dto.TimelineEntryResponse;
import com.trackflow.dto.UpdateStatusRequest;
import com.trackflow.event.StatusChangedEvent;
import com.trackflow.model.DeliveryStatus;
import com.trackflow.model.OrderEntity;
import com.trackflow.repository.DeliveryHistoryRepository;
import com.trackflow.repository.OrderRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

/**
 * Handles order creation, state-machine validation, timeline queries, and publishing
 * status events to Kafka keyed by {@code orderId}.
 */
@Service
public class OrderService {

    private static final long KAFKA_SEND_TIMEOUT_SECONDS = 5;

    private final OrderRepository orderRepository;
    private final DeliveryHistoryRepository deliveryHistoryRepository;
    private final KafkaTemplate<String, StatusChangedEvent> kafkaTemplate;
    private final String topic;

    public OrderService(
            OrderRepository orderRepository,
            DeliveryHistoryRepository deliveryHistoryRepository,
            KafkaTemplate<String, StatusChangedEvent> kafkaTemplate,
            @Value("${app.kafka.topic:delivery.events}") String topic) {
        this.orderRepository = orderRepository;
        this.deliveryHistoryRepository = deliveryHistoryRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    /**
     * Saves a new order as {@code PLACED} and emits the initial Kafka event so the
     * history timeline is also populated asynchronously via Kafka.
     */
    public OrderResponse createOrder(CreateOrderRequest request) {
        UUID orderId = UUID.randomUUID();
        Instant now = Instant.now();

        OrderEntity order = new OrderEntity(
                orderId,
                request.customerName().trim(),
                request.itemName().trim(),
                request.destination().trim(),
                DeliveryStatus.PLACED,
                now,
                now);

        OrderEntity saved = orderRepository.save(order);

        StatusChangedEvent initialEvent = new StatusChangedEvent(
                UUID.randomUUID(),
                orderId,
                null,
                DeliveryStatus.PLACED,
                "Order placed",
                now);
        publishEvent(initialEvent);

        return OrderResponse.from(saved);
    }

    public List<OrderResponse> listRecentOrders() {
        return orderRepository.findTop50ByOrderByCreatedAtDesc()
                .stream()
                .map(OrderResponse::from)
                .toList();
    }

    public OrderResponse getOrder(UUID orderId) {
        OrderEntity order = findOrderOrThrow(orderId);
        return OrderResponse.from(order);
    }

    /**
     * Validates the requested transition against the current DB state and queues a
     * {@link StatusChangedEvent} in Kafka. Consumers update the DB asynchronously.
     */
    public StatusQueuedResult requestStatusUpdate(UUID orderId, UpdateStatusRequest request) {
        OrderEntity order = findOrderOrThrow(orderId);
        DeliveryStatus current = order.getCurrentStatus();
        DeliveryStatus next = request.status();

        if (!current.canTransitionTo(next)) {
            throw new InvalidTransitionException(
                    "Invalid status transition from " + current + " to " + next);
        }

        String locationNote = normalizeNote(request.locationNote());
        StatusChangedEvent event = new StatusChangedEvent(
                UUID.randomUUID(),
                orderId,
                current,
                next,
                locationNote,
                Instant.now());

        publishEvent(event);

        return new StatusQueuedResult(
                orderId,
                next,
                event.eventId(),
                "Status event queued");
    }

    public OrderTimelineResult getOrderTimeline(UUID orderId) {
        OrderEntity order = findOrderOrThrow(orderId);
        List<TimelineEntryResponse> timeline = deliveryHistoryRepository
                .findByOrderIdOrderByChangedAtAsc(orderId)
                .stream()
                .map(TimelineEntryResponse::from)
                .toList();
        return new OrderTimelineResult(OrderResponse.from(order), timeline);
    }

    private OrderEntity findOrderOrThrow(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    private void publishEvent(StatusChangedEvent event) {
        String partitionKey = event.orderId().toString();
        try {
            kafkaTemplate.send(topic, partitionKey, event)
                    .get(KAFKA_SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EventPublishException("Interrupted while publishing status event to Kafka", ex);
        } catch (ExecutionException | TimeoutException ex) {
            throw new EventPublishException("Failed to publish status event to Kafka", ex);
        }
    }

    private String normalizeNote(String note) {
        if (note == null || note.isBlank()) {
            return null;
        }
        return note.trim();
    }

    public record StatusQueuedResult(
            UUID orderId,
            DeliveryStatus requestedStatus,
            UUID eventId,
            String message
    ) {}

    public record OrderTimelineResult(
            OrderResponse order,
            List<TimelineEntryResponse> timeline
    ) {}
}
