package com.trackflow.model;

/**
 * Ordered lifecycle states for a delivery order.
 */
public enum DeliveryStatus {
    PLACED(1),
    PACKED(2),
    OUT_FOR_DELIVERY(3),
    DELIVERED(4);

    private final int step;

    DeliveryStatus(int step) {
        this.step = step;
    }

    public int getStep() {
        return step;
    }

    /**
     * Allows only strict forward single-step transitions (e.g., PLACED -> PACKED).
     */
    public boolean canTransitionTo(DeliveryStatus next) {
        return next != null && next.step == this.step + 1;
    }
}
