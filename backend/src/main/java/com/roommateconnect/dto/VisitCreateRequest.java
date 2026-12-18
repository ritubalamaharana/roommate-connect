package com.roommateconnect.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record VisitCreateRequest(

        @NotNull(message = "Property id is required")
        Long propertyId,

        @NotNull(message = "Proposed date and time is required")
        LocalDateTime proposedDateTime,

        @Size(max = 500, message = "Note must be at most 500 characters")
        String note
) {
}