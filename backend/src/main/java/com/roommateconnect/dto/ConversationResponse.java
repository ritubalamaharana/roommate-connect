package com.roommateconnect.dto;

import com.roommateconnect.entity.ConversationType;

import java.time.LocalDateTime;

public record ConversationResponse(
        Long id,
        ConversationType type,
        String title,
        Long groupId,
        Long otherUserId,
        MessageResponse lastMessage,
        LocalDateTime lastMessageAt,
        long unreadCount) {
}