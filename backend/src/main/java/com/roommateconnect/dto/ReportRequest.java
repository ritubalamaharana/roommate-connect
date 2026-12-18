package com.roommateconnect.dto;

import com.roommateconnect.entity.ReportReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportRequest(
        Long reportedUserId,
        Long propertyId,

        @NotNull(message = "Reason is required")
        ReportReason reason,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description
) {
}