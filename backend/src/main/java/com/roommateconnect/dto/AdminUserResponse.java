package com.roommateconnect.dto;

import com.roommateconnect.entity.AccountStatus;
import com.roommateconnect.entity.User;

import java.time.LocalDateTime;
import java.util.List;

public record AdminUserResponse(
        Long id,
        String fullName,
        String email,
        List<String> roles,
        AccountStatus accountStatus,
        boolean emailVerified,
        LocalDateTime createdAt) {

    public static AdminUserResponse from(User u) {
        List<String> roles = u.getRoles().stream().map(r -> r.getRole().name()).sorted().toList();
        return new AdminUserResponse(u.getId(), u.getFullName(), u.getEmail(), roles,
                u.getAccountStatus(), u.isEmailVerified(), u.getCreatedAt());
    }
}