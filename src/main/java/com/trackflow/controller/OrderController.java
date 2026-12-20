package com.trackflow.controller;

import com.trackflow.dto.CreateOrderRequest;
import com.trackflow.dto.OrderResponse;
import com.trackflow.dto.UpdateStatusRequest;
import com.trackflow.service.OrderService;
import com.trackflow.service.OrderService.OrderTimelineResult;
import com.trackflow.service.OrderService.StatusQueuedResult;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for health checks, order creation, status transitions, and timelines.
 */
@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "trackflow");
    }

    @PostMapping("/orders")
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        OrderResponse created = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/orders")
    public List<OrderResponse> listOrders() {
        return orderService.listRecentOrders();
    }

    @GetMapping("/orders/{orderId}")
    public OrderResponse getOrder(@PathVariable UUID orderId) {
        return orderService.getOrder(orderId);
    }

    @PostMapping("/orders/{orderId}/status")
    public ResponseEntity<StatusQueuedResult> updateStatus(
            @PathVariable UUID orderId,
            @Valid @RequestBody UpdateStatusRequest request) {
        StatusQueuedResult queued = orderService.requestStatusUpdate(orderId, request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(queued);
    }

    @GetMapping("/orders/{orderId}/timeline")
    public OrderTimelineResult getTimeline(@PathVariable UUID orderId) {
        return orderService.getOrderTimeline(orderId);
    }
}
