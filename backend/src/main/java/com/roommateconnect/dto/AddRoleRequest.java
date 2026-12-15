package com.roommateconnect.dto;

import com.roommateconnect.entity.Role;
import jakarta.validation.constraints.NotNull;

public record AddRoleRequest(
        @NotNull(message = "Role is required")
        Role role
) {
}