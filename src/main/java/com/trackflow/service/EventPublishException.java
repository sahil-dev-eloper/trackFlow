package com.trackflow.service;

/**
 * Thrown when publishing an event to Kafka fails or times out.
 */
public class EventPublishException extends RuntimeException {

    public EventPublishException(String message, Throwable cause) {
        super(message, cause);
    }
}
