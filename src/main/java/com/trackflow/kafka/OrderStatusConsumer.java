package com.trackflow.kafka;

import com.trackflow.event.StatusChangedEvent;
import com.trackflow.model.OrderEntity;
import com.trackflow.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumer group #1 ({@code order-status-group}): keeps {@code orders.current_status}
 * up to date with a monotonic step guard so replayed or older events never regress state.
 */
@Component
public class OrderStatusConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderStatusConsumer.class);

    private final OrderRepository orderRepository;

    public OrderStatusConsumer(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Transactional
    @KafkaListener(
            topics = "${app.kafka.topic:delivery.events}",
            groupId = "order-status-group")
    public void onStatusChanged(StatusChangedEvent event) {
        OrderEntity order = orderRepository.findById(event.orderId()).orElse(null);
        if (order == null) {
            log.warn("Ignoring event {} because order {} was not found", event.eventId(), event.orderId());
            return;
        }

        if (event.newStatus().getStep() > order.getCurrentStatus().getStep()) {
            order.setCurrentStatus(event.newStatus());
            order.setUpdatedAt(event.changedAt());
            orderRepository.save(order);
            log.info("Order {} advanced to {}", event.orderId(), event.newStatus());
        } else {
            log.debug(
                    "Ignoring non-advancing event {} ({}) for order {} currently at {}",
                    event.eventId(),
                    event.newStatus(),
                    event.orderId(),
                    order.getCurrentStatus());
        }
    }
}
