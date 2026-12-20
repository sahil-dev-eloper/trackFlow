package com.trackflow.service;

/**
 * Thrown when a requested status change violates the delivery state machine.
 */
public class InvalidTransitionException extends RuntimeException {

    public InvalidTransitionException(String message) {
        super(message);
    }
}
