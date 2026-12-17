package com.roommateconnect.dto;

import com.roommateconnect.entity.ConnectionRequest;
import com.roommateconnect.entity.ConnectionStatus;
import com.roommateconnect.entity.User;

import java.time.LocalDateTime;

public record ConnectionResponse(
        Long id,
        ConnectionStatus status,
        UserBrief sender,
        UserBrief receiver,
        LocalDateTime createdAt,
        LocalDateTime respondedAt) {

    public record UserBrief(Long id, String fullName) {
        static UserBrief of(User user) {
            return new UserBrief(user.getId(), user.getFullName());
        }
    }

    public static ConnectionResponse from(ConnectionRequest c) {
        return new ConnectionResponse(c.getId(), c.getStatus(),
                UserBrief.of(c.getSender()), UserBrief.of(c.getReceiver()),
                c.getCreatedAt(), c.getRespondedAt());
    }
}