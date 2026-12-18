package com.roommateconnect.dto;

import com.roommateconnect.entity.Message;

import java.time.LocalDateTime;

public record MessageResponse(
        Long id,
        Long conversationId,
        Long senderId,
        String senderName,
        String content,
        LocalDateTime sentAt,
        LocalDateTime readAt,
        boolean mine) {

    public static MessageResponse from(Message m, Long viewerId) {
        return new MessageResponse(m.getId(), m.getConversation().getId(), m.getSender().getId(),
                m.getSender().getFullName(), m.getContent(), m.getSentAt(), m.getReadAt(),
                m.getSender().getId().equals(viewerId));
    }
}