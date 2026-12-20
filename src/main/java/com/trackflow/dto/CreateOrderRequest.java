package com.trackflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(
        @NotBlank(message = "customerName is required")
        @Size(max = 100, message = "customerName must be at most 100 characters")
        String customerName,

        @NotBlank(message = "itemName is required")
        @Size(max = 150, message = "itemName must be at most 150 characters")
        String itemName,

        @NotBlank(message = "destination is required")
        @Size(max = 200, message = "destination must be at most 200 characters")
        String destination
) {}
