package com.roommateconnect.dto;

import com.roommateconnect.entity.Notification;
import com.roommateconnect.entity.NotificationType;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String title,
        String message,
        Long relatedId,
        boolean read,
        LocalDateTime createdAt) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getMessage(),
                n.getRelatedId(), n.isSeen(), n.getCreatedAt());
    }
}