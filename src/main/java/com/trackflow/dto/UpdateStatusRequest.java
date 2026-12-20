package com.trackflow.dto;

import com.trackflow.model.DeliveryStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateStatusRequest(
        @NotNull(message = "status is required")
        DeliveryStatus status,

        @Size(max = 200, message = "locationNote must be at most 200 characters")
        String locationNote
) {}
