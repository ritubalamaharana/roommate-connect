package com.roommateconnect.dto;

import com.roommateconnect.entity.AvailabilityStatus;
import jakarta.validation.constraints.NotNull;

public record AvailabilityRequest(
        @NotNull(message = "Availability status is required")
        AvailabilityStatus availabilityStatus
) {
}