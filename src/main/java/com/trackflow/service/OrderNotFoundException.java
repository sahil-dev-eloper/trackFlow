package com.trackflow.service;

import java.util.UUID;

/**
 * Thrown when an order with the requested ID does not exist.
 */
public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(UUID orderId) {
        super("Order not found: " + orderId);
    }
}
