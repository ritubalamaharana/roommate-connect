package com.roommateconnect.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record VisitRescheduleRequest(
        @NotNull(message = "Proposed date and time is required")
        LocalDateTime proposedDateTime
) {
}