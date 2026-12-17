package com.roommateconnect.dto;

import jakarta.validation.constraints.NotNull;

public record SendConnectionRequest(
        @NotNull(message = "Receiver id is required")
        Long receiverId
) {
}